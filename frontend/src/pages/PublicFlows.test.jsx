import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { ThemeProvider } from '../context/ThemeContext';
import SignupPage from './SignupPage';
import Contact from './Contact';
import DemoPage from './DemoPage';
import { getBootstrap, register, submitInquiry } from '../services/api';
vi.mock('../services/api', () => ({
  getBootstrap: vi.fn(),
  register: vi.fn(),
  submitInquiry: vi.fn(),
  getUser: () => null,
  apiError: (error) => error.message || 'Request failed.',
}));
function mount(component, path = '/') {
  return render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <ThemeProvider>{component}</ThemeProvider>
    </MemoryRouter>,
  );
}
beforeEach(() => vi.clearAllMocks());
describe('Public website journeys', () => {
  it('closes public registration after the first company administrator exists', async () => {
    getBootstrap.mockResolvedValue({ registrationOpen: false });
    mount(<SignupPage />);
    expect(await screen.findByText(/already has an administrator/)).toBeTruthy();
    expect(screen.queryByLabelText(/Password/)).toBeNull();
    expect(register).not.toHaveBeenCalled();
  });
  it('submits a consented inquiry and displays the actual receipt', async () => {
    const user = userEvent.setup();
    submitInquiry.mockResolvedValue({ id: 42, message: 'Your inquiry has been saved.' });
    mount(<Contact />, '/contact?subject=Partnership');
    await user.type(screen.getByLabelText(/First name/), 'Asha');
    await user.type(screen.getByLabelText(/Last name/), 'Rao');
    await user.type(screen.getByLabelText('Email *'), 'asha@example.test');
    await user.type(
      screen.getByLabelText(/Your message/),
      'I would like to discuss a partnership.',
    );
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Send message' }));
    await waitFor(() =>
      expect(submitInquiry).toHaveBeenCalledWith(
        expect.objectContaining({
          subject: 'Partnership',
          consent: true,
          email: 'asha@example.test',
        }),
      ),
    );
    expect(await screen.findByText('Reference #42')).toBeTruthy();
  });
  it('keeps a failed inquiry editable and displays a useful error', async () => {
    const user = userEvent.setup();
    submitInquiry.mockRejectedValue(new Error('The inquiry service is unavailable.'));
    mount(<Contact />);
    await user.type(screen.getByLabelText(/First name/), 'A');
    await user.type(screen.getByLabelText(/Last name/), 'R');
    await user.type(screen.getByLabelText('Email *'), 'asha@example.test');
    await user.type(screen.getByLabelText(/Your message/), 'Please contact me about the CRM.');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Send message' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('service is unavailable'),
    );
    expect(screen.getByLabelText(/Your message/).value).toBe('Please contact me about the CRM.');
  });
  it('filters isolated demo records without offering record writes', async () => {
    const user = userEvent.setup();
    mount(<DemoPage />, '/demo');
    await user.type(screen.getByRole('textbox', { name: 'Search sample records' }), 'Asha');
    expect(screen.getByRole('button', { name: 'Asha Rao (Sample)' })).toBeTruthy();
    expect(screen.queryByText('Sam Williams (Sample)')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Save record' })).toBeNull();
  });
});
