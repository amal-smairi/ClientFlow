import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import OnboardingPage from './OnboardingPage';
import { useWorkspace } from '../../context/WorkspaceContext';
import { updateOrganization } from '../../services/api';
vi.mock('../../context/WorkspaceContext', () => ({ useWorkspace: vi.fn() }));
vi.mock('../../services/api', () => ({
  updateOrganization: vi.fn(),
  apiError: (error) => error.message,
}));
beforeEach(() => vi.clearAllMocks());
describe('Business onboarding', () => {
  it('preserves saved settings and only loads sample data after an explicit choice', async () => {
    const setOrganization = vi.fn();
    const organization = {
      name: 'Existing Company',
      phone: '+91 9999999999',
      currency: 'INR',
      timeZone: 'Asia/Kolkata',
      language: 'en-IN',
      setupSteps: { team: true },
    };
    useWorkspace.mockReturnValue({ organization, user: { username: 'asha' }, setOrganization });
    updateOrganization.mockResolvedValue({ ...organization, onboardingCompleted: true });
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <OnboardingPage />
      </MemoryRouter>,
    );
    const user = userEvent.setup();
    expect(screen.getByLabelText(/Company name/).value).toBe('Existing Company');
    expect(screen.getByRole('checkbox', { name: /Load sample data/ }).checked).toBe(false);
    await user.click(screen.getByRole('button', { name: 'Get started' }));
    await waitFor(() =>
      expect(updateOrganization).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Existing Company',
          loadSampleData: false,
          onboardingCompleted: true,
          setupSteps: { team: true, business: true },
        }),
      ),
    );
    expect(setOrganization).toHaveBeenCalled();
  });
});
