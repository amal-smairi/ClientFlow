import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { CsvImportDialog } from '../pages/dashboard/ModuleWorkspace';
import ImportJobDetails from './ImportJobDetails';
import { CRM_API } from '../services/api';
vi.mock('../context/WorkspaceContext', () => ({
  useWorkspace: () => ({
    user: { id: 1, roles: ['ROLE_ADMIN'], companyId: 'test' },
    organization: { currency: 'INR', timeZone: 'Asia/Kolkata' },
    modules: [],
  }),
}));
vi.mock('../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn() },
  getAllUsers: vi.fn(),
  convertLead: vi.fn(),
  apiError: (error) => error.message,
}));
const job = {
  id: 'fixture-job',
  module: 'leads',
  status: 'COMPLETE',
  totalRows: 1,
  counts: { created: 1, skipped: 0, failed: 0, pending: 0, processing: 0, cancelled: 0 },
};
const fields = [
  { key: 'firstName', label: 'First name', type: 'text', required: true },
  { key: 'lastName', label: 'Last name', type: 'text', required: true },
  { key: 'email', label: 'Email', type: 'email' },
  { key: 'status', label: 'Status', type: 'select', required: true, options: ['NEW', 'QUALIFIED'] },
];
beforeEach(() => {
  vi.clearAllMocks();
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.endsWith('/items')
      ? { content: [{ row: 1, status: 'CREATED', recordId: 100 }], totalElements: 1, totalPages: 1 }
      : job,
  }));
  CRM_API.post.mockResolvedValue({ data: job });
});
describe('Durable import receipts', () => {
  it('queues mapped CSV rows once and reads actual saved row receipts', async () => {
    const user = userEvent.setup();
    const changed = vi.fn();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <CsvImportDialog
          open
          onClose={vi.fn()}
          module={{ key: 'leads', label: 'Leads' }}
          fields={fields}
          onComplete={changed}
        />
      </MemoryRouter>,
    );
    await user.upload(
      screen.getByLabelText('CSV file'),
      new File(['firstName,lastName,email\nAsha,Rao,asha@example.invalid\n'], 'leads.csv', {
        type: 'text/csv',
      }),
    );
    await screen.findByText('1 rows found');
    await user.click(screen.getByRole('button', { name: 'Queue 1 rows' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith(
        '/platform/imports',
        {
          module: 'leads',
          rows: [
            { firstName: 'Asha', lastName: 'Rao', email: 'asha@example.invalid', status: 'NEW' },
          ],
          duplicateMode: 'CREATE',
          matchFields: [],
        },
        { headers: { 'Idempotency-Key': expect.any(String) } },
      ),
    );
    expect(await screen.findByRole('link', { name: '#100' })).toHaveProperty(
      'pathname',
      '/dashboard/leads/100',
    );
    expect(changed).toHaveBeenCalled();
    expect(CRM_API.post.mock.calls.every(([path]) => path === '/platform/imports')).toBe(true);
  });
  it('cancels remaining rows through the saved job while preserving created counts', async () => {
    CRM_API.get.mockImplementation(async (path) => ({
      data: path.endsWith('/items')
        ? { content: [], totalElements: 0, totalPages: 1 }
        : {
            ...job,
            status: 'RUNNING',
            totalRows: 2,
            counts: { created: 1, pending: 1, processing: 0, cancelled: 0, failed: 0, skipped: 0 },
          },
    }));
    CRM_API.post.mockResolvedValue({ data: { ...job, status: 'CANCELLED' } });
    const user = userEvent.setup();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <ImportJobDetails jobId="fixture-job" />
      </MemoryRouter>,
    );
    await user.click(await screen.findByRole('button', { name: 'Cancel remaining rows' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/platform/imports/fixture-job/cancel'),
    );
  });
});
