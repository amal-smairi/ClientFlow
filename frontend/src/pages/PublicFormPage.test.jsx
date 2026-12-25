import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import PublicFormPage from './PublicFormPage';
import { CRM_API } from '../services/api';
vi.mock('../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn() },
  apiError: (error) => error.message,
}));
const form = {
  name: 'Talk with our team',
  description: 'Send your request.',
  inputs: [
    { key: 'firstName', label: 'First name', type: 'text', required: true },
    { key: 'email', label: 'Email', type: 'email', required: true },
  ],
  consentText: 'I consent to a response about this request.',
  submitLabel: 'Send request',
  successMessage: 'Your request is with our team.',
};
beforeEach(() => {
  vi.clearAllMocks();
  sessionStorage.clear();
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.includes('/submissions/') ? { receipt: 'opaque-receipt', status: 'COMPLETE' } : form,
  }));
});
describe('Published public form submissions', () => {
  it('requires consent, safely retries an unchanged request, and checks its opaque receipt', async () => {
    CRM_API.post
      .mockRejectedValueOnce(new Error('Network interrupted.'))
      .mockResolvedValueOnce({ data: { receipt: 'opaque-receipt', status: 'PENDING' } });
    const user = userEvent.setup();
    render(
      <MemoryRouter
        initialEntries={['/forms/public-token']}
        future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
      >
        <Routes>
          <Route path="/forms/:token" element={<PublicFormPage />} />
        </Routes>
      </MemoryRouter>,
    );
    await user.type(await screen.findByLabelText('First name *'), 'Maya');
    await user.type(screen.getByLabelText('Email *'), 'fixture@example.test');
    expect(screen.getByRole('button', { name: 'Send request' }).disabled).toBe(true);
    await user.click(screen.getByLabelText('I consent to a response about this request.'));
    await user.click(screen.getByRole('button', { name: 'Send request' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('Network interrupted.'),
    );
    await user.click(screen.getByRole('button', { name: 'Send request' }));
    await screen.findByText('Receipt: opaque-receipt');
    expect(CRM_API.post.mock.calls[0][2].headers['Idempotency-Key']).toBe(
      CRM_API.post.mock.calls[1][2].headers['Idempotency-Key'],
    );
    expect(CRM_API.post).toHaveBeenCalledWith(
      '/public/forms/public-token',
      { values: { firstName: 'Maya', email: 'fixture@example.test' }, consent: true, honeyPot: '' },
      expect.objectContaining({ headers: { 'Idempotency-Key': expect.any(String) } }),
    );
    await user.click(screen.getByRole('button', { name: 'Check status' }));
    expect(await screen.findByText('Your request is with our team.')).toBeTruthy();
    await waitFor(() =>
      expect(JSON.parse(sessionStorage.getItem('crm-form-receipt:public-token'))).toEqual({
        receipt: 'opaque-receipt',
        status: 'COMPLETE',
      }),
    );
    expect(screen.queryByText(/sourceRecordId/)).toBeNull();
  });
});
