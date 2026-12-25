import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import UnsubscribePage from './UnsubscribePage';
import { CRM_API } from '../services/api';
vi.mock('../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn() },
  getUser: () => null,
  apiError: (error) => error.message,
}));
beforeEach(() => vi.clearAllMocks());
describe('Campaign opt-out', () => {
  it('requires an explicit choice and reports pending organization-wide registration accurately', async () => {
    CRM_API.get.mockResolvedValue({
      data: { campaignName: 'Workspace updates', status: 'ACTIVE', canUnsubscribe: true },
    });
    CRM_API.post.mockResolvedValue({
      data: {
        campaignName: 'Workspace updates',
        status: 'UNSUBSCRIBED',
        globalSuppressionStatus: 'PENDING',
      },
    });
    const user = userEvent.setup();
    render(
      <MemoryRouter
        initialEntries={['/unsubscribe?token=fixture-token']}
        future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
      >
        <UnsubscribePage />
      </MemoryRouter>,
    );
    const button = await screen.findByRole('button', { name: 'Unsubscribe' });
    expect(CRM_API.post).not.toHaveBeenCalled();
    await user.click(button);
    expect(CRM_API.post).toHaveBeenCalledWith('/public/campaigns/unsubscribe', {
      token: 'fixture-token',
    });
    expect(await screen.findByText(/still being registered/)).toBeTruthy();
  });
  it('does not offer an opt-out action for an invalid link', async () => {
    CRM_API.get.mockRejectedValue(new Error('This link is invalid or has expired.'));
    render(
      <MemoryRouter
        initialEntries={['/unsubscribe?token=expired']}
        future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
      >
        <UnsubscribePage />
      </MemoryRouter>,
    );
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('expired'),
    );
    expect(screen.queryByRole('button', { name: 'Unsubscribe' })).toBeNull();
  });
});
