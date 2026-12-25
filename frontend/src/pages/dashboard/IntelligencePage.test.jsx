import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import IntelligencePage from './IntelligencePage';
import { CRM_API } from '../../services/api';
const { workspace } = vi.hoisted(() => ({
  workspace: {
    organization: { currency: 'INR', timeZone: 'Asia/Kolkata' },
    modules: [
      { key: 'leads', label: 'Leads', apiPath: '/api/v1/leads' },
      { key: 'deals', label: 'Deals', apiPath: '/api/v1/deals' },
    ],
  },
}));
vi.mock('../../context/WorkspaceContext', () => ({ useWorkspace: () => workspace }));
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn() },
  apiError: (error) => error.message,
}));
beforeEach(() => {
  vi.clearAllMocks();
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.endsWith('/capabilities')
      ? {
          builtIn: ['record-summary'],
          provider: {
            state: 'SANDBOX_READY',
            mode: 'SANDBOX',
            liveConfigured: false,
            tasks: ['SUMMARIZE'],
          },
          unavailable: ['vision', 'transcription', 'autonomous-agent'],
        }
      : { content: [{ id: 1, title: 'New opportunity' }], totalElements: 1, totalPages: 1 },
  }));
  CRM_API.post.mockResolvedValue({
    data: { status: 'SANDBOX_VALIDATED', mode: 'SANDBOX', text: null, id: 'receipt-1' },
  });
});
function mount() {
  render(
    <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <IntelligencePage />
    </MemoryRouter>,
  );
}
describe('Evidence-based CRM assistance', () => {
  it('presents sandbox validation without invented generated content and reuses unchanged request keys', async () => {
    const user = userEvent.setup();
    mount();
    await user.selectOptions(await screen.findByLabelText('Capability'), 'assist');
    await user.type(
      screen.getByLabelText('Text to submit *'),
      'Please summarize this account note.',
    );
    await user.click(screen.getByRole('button', { name: 'Validate sandbox request' }));
    expect(
      await screen.findByText(
        'Sandbox request validated. No model output was generated and no external provider request was sent.',
      ),
    ).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Validate sandbox request' }));
    await waitFor(() => expect(CRM_API.post).toHaveBeenCalledTimes(2));
    expect(CRM_API.post.mock.calls[0][2].headers['Idempotency-Key']).toBe(
      CRM_API.post.mock.calls[1][2].headers['Idempotency-Key'],
    );
    expect(screen.getByRole('region', { name: 'Assistance result' }).textContent).not.toContain(
      'Please summarize',
    );
  });
  it('shows insufficient data rather than a made-up prediction', async () => {
    CRM_API.post.mockResolvedValue({
      data: {
        status: 'INSUFFICIENT_DATA',
        engine: 'historical-standard-stage-rate-v1',
        sampleCount: 1,
        minimumSampleCount: 20,
        won: 1,
        lost: 0,
      },
    });
    const user = userEvent.setup();
    mount();
    await user.selectOptions(await screen.findByLabelText('Capability'), 'win-rate');
    await screen.findByRole('option', { name: 'New opportunity · #1' });
    await user.selectOptions(screen.getByLabelText('Source record *'), '1');
    await user.click(screen.getByRole('button', { name: 'Run assistance' }));
    expect(await screen.findByText(/There is not enough permitted data/)).toBeTruthy();
    expect(screen.queryByText(/% historical win rate/)).toBeNull();
    expect(CRM_API.post).toHaveBeenCalledWith(
      '/platform/intelligence/win-rate',
      { recordId: 1 },
      undefined,
    );
  });
});
