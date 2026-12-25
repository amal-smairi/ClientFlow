import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import ProcessWorkspace from './ProcessWorkspace';
import { CRM_API } from '../../services/api';
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn() },
  apiError: (error) => error.response?.data?.message || error.message,
}));
vi.mock('../../context/WorkspaceContext', () => ({
  useWorkspace: () => ({
    user: { id: 2, roles: ['ROLE_SALES'], permissions: ['WRITE_CUSTOMERS'] },
    modules: [{ key: 'leads', label: 'Leads', apiPath: '/api/v1/leads' }],
    organization: { timeZone: 'Asia/Kolkata' },
  }),
}));
let instance;
beforeEach(() => {
  vi.clearAllMocks();
  instance = {
    id: 7,
    definitionId: 1,
    kind: 'BLUEPRINT',
    module: 'leads',
    recordId: 10,
    createdBy: 2,
    status: 'ACTIVE',
    state: 'New',
    version: 3,
    availableTransitions: [{ key: 'qualify', label: 'Qualify' }],
    jobs: [],
    events: [],
    decisions: [],
  };
  CRM_API.get.mockImplementation(async (path) => ({
    data:
      path === '/workflows/processes'
        ? {
            content: [
              {
                id: 1,
                name: 'Lead qualification',
                kind: 'BLUEPRINT',
                module: 'leads',
                status: 'PUBLISHED',
                publishedVersion: 1,
              },
            ],
            totalElements: 1,
            totalPages: 1,
          }
        : path === '/workflows/instances/7'
          ? instance
          : path === '/leads'
            ? {
                content: [{ id: 10, firstName: 'Asha', lastName: 'Rao' }],
                totalElements: 1,
                totalPages: 1,
              }
            : { content: [], totalElements: 0, totalPages: 1 },
  }));
  CRM_API.post.mockImplementation(async (path) => {
    if (path.endsWith('/transition'))
      instance = {
        ...instance,
        state: 'Qualified',
        status: 'COMPLETED',
        version: 4,
        availableTransitions: [],
      };
    return { data: instance };
  });
});
describe('Published process journeys', () => {
  it('starts the published version on a real source selection and performs an allowed transition', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <ProcessWorkspace />
      </MemoryRouter>,
    );
    await user.click(screen.getByRole('button', { name: 'Process catalog' }));
    await user.click(await screen.findByRole('button', { name: 'Start for a record' }));
    const start = await screen.findByRole('dialog', { name: 'Start Lead qualification' });
    await within(start).findByRole('option', { name: 'Asha Rao · #10' });
    await user.selectOptions(within(start).getByRole('combobox'), '10');
    await user.click(within(start).getByRole('button', { name: 'Start process' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/workflows/processes/1/execute', {
        recordId: 10,
        idempotencyKey: expect.any(String),
      }),
    );
    const detail = await screen.findByRole('dialog', { name: 'Process instance #7' });
    await user.click(within(detail).getByRole('button', { name: 'Qualify' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/workflows/instances/7/transition', {
        key: 'qualify',
        expectedVersion: 3,
      }),
    );
    expect(await within(detail).findByText('Qualified')).toBeTruthy();
  });
  it('shows the actual execution error and preserves the same operation key for an unchanged retry', async () => {
    CRM_API.post
      .mockRejectedValueOnce(new Error('Source record access has changed.'))
      .mockResolvedValueOnce({ data: instance });
    const user = userEvent.setup();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <ProcessWorkspace />
      </MemoryRouter>,
    );
    await user.click(screen.getByRole('button', { name: 'Process catalog' }));
    await user.click(await screen.findByRole('button', { name: 'Start for a record' }));
    const dialog = await screen.findByRole('dialog', { name: 'Start Lead qualification' });
    await within(dialog).findByRole('option', { name: 'Asha Rao · #10' });
    await user.selectOptions(within(dialog).getByRole('combobox'), '10');
    await user.click(within(dialog).getByRole('button', { name: 'Start process' }));
    expect(await within(dialog).findByRole('alert')).toHaveProperty(
      'textContent',
      'Source record access has changed.',
    );
    await user.click(within(dialog).getByRole('button', { name: 'Start process' }));
    await waitFor(() => expect(CRM_API.post).toHaveBeenCalledTimes(2));
    expect(CRM_API.post.mock.calls[0][1].idempotencyKey).toBe(
      CRM_API.post.mock.calls[1][1].idempotencyKey,
    );
  });
});
