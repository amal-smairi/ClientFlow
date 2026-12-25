import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import ReportSchedulesPage from './ReportSchedulesPage';
import { CRM_API } from '../../services/api';
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  apiError: (error) => error.message,
}));
vi.mock('../../context/WorkspaceContext', () => ({
  useWorkspace: () => ({ organization: { timeZone: 'Asia/Kolkata' } }),
}));
let schedules;
let run;
beforeEach(() => {
  vi.clearAllMocks();
  schedules = [];
  run = { id: 'run-1', status: 'PENDING', attempts: 0, downloadAvailable: false };
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.endsWith('/reports')
      ? { content: [{ id: 2, name: 'Open pipeline' }], totalPages: 1 }
      : path.endsWith('/runs')
        ? { content: [run], totalElements: 1, totalPages: 1 }
        : { content: schedules, totalElements: schedules.length, totalPages: 1 },
  }));
  CRM_API.post.mockResolvedValue({ data: run });
});
function mount() {
  render(
    <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <ReportSchedulesPage />
    </MemoryRouter>,
  );
}
describe('Durable scheduled report exports', () => {
  it('creates a weekly schedule using saved report IDs and an explicit time zone', async () => {
    const user = userEvent.setup();
    mount();
    await user.click(screen.getByRole('button', { name: 'Create schedule' }));
    const dialog = await screen.findByRole('dialog', { name: 'Create report schedule' });
    await within(dialog).findByRole('option', { name: 'Open pipeline' });
    await user.type(within(dialog).getByLabelText('Schedule name *'), 'Monday pipeline');
    await user.selectOptions(within(dialog).getByLabelText('Saved report *'), '2');
    await user.selectOptions(within(dialog).getByLabelText('Frequency'), 'WEEKLY');
    await user.selectOptions(within(dialog).getByLabelText('Day of week'), '1');
    await user.click(within(dialog).getByRole('button', { name: 'Save schedule' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/analytics/report-schedules', {
        name: 'Monday pipeline',
        reportId: 2,
        frequency: 'WEEKLY',
        time: '09:00',
        timezone: 'Asia/Kolkata',
        dayOfWeek: 1,
        enabled: true,
      }),
    );
    expect(
      await screen.findByText(
        'Report schedule saved. CSV files are generated here; no email is sent.',
      ),
    ).toBeTruthy();
  });
  it('reuses a failed manual queue key and cancels the persisted run through its receipt', async () => {
    schedules = [
      {
        id: 'schedule-1',
        name: 'Daily pipeline',
        reportId: 2,
        frequency: 'DAILY',
        time: '09:00',
        timezone: 'Asia/Kolkata',
        enabled: true,
        rowVersion: 3,
      },
    ];
    CRM_API.post
      .mockRejectedValueOnce(new Error('Queue response interrupted.'))
      .mockResolvedValueOnce({ data: run })
      .mockImplementationOnce(async () => {
        run = { ...run, status: 'CANCELLED' };
        return { data: run };
      });
    const user = userEvent.setup();
    mount();
    await user.click(await screen.findByRole('button', { name: 'Run now' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('Queue response interrupted.'),
    );
    await user.click(screen.getByRole('button', { name: 'Run now' }));
    const dialog = await screen.findByRole('dialog', { name: 'Export run receipt' });
    expect(CRM_API.post.mock.calls[0][2].headers['Idempotency-Key']).toBe(
      CRM_API.post.mock.calls[1][2].headers['Idempotency-Key'],
    );
    await user.click(within(dialog).getByRole('button', { name: 'Cancel export' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/analytics/scheduled-report-runs/run-1/cancel'),
    );
    expect(await within(dialog).findByText('CANCELLED')).toBeTruthy();
    expect(within(dialog).queryByRole('button', { name: 'Download CSV' })).toBeNull();
  });
});
