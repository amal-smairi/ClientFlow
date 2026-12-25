import { beforeEach, describe, expect, it, vi } from 'vitest';
import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, useLocation } from 'react-router-dom';
import WorkqueuePage from './WorkqueuePage';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API } from '../../services/api';

vi.mock('../../context/WorkspaceContext', () => ({ useWorkspace: vi.fn() }));
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  apiError: (error) => error.message || 'Request failed.',
}));
const activities = ['tasks', 'meetings', 'calls'].map((key) => ({
  key,
  label: key[0].toUpperCase() + key.slice(1),
  apiPath: '/api/v1/' + key,
  permission: 'CUSTOMERS',
  fields: [
    { key: 'subject', label: 'Subject', type: 'text' },
    { key: 'assignedTo', label: 'Owner', type: 'user' },
    {
      key: 'status',
      label: 'Status',
      type: 'select',
      options: ['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'],
    },
    { key: 'priority', label: 'Priority', type: 'select', options: ['LOW', 'NORMAL', 'HIGH'] },
    { key: 'dueDate', label: 'Due', type: 'date' },
    { key: 'startTime', label: 'Start', type: 'datetime' },
    { key: 'customerId', label: 'Contact', type: 'contact' },
  ],
}));
const leads = {
  key: 'leads',
  label: 'Leads',
  apiPath: '/api/v1/leads',
  permission: 'CUSTOMERS',
  fields: [
    { key: 'firstName', label: 'First name', type: 'text' },
    { key: 'lastName', label: 'Last name', type: 'text' },
    { key: 'assignedTo', label: 'Owner', type: 'user' },
    { key: 'status', label: 'Status', type: 'select', options: ['NEW', 'QUALIFIED', 'CONVERTED'] },
    { key: 'email', label: 'Email', type: 'email' },
  ],
};
const task = {
  id: 1,
  subject: 'Call Asha',
  assignedTo: 7,
  status: 'NOT_STARTED',
  priority: 'HIGH',
  dueDate: '2026-11-24',
  customerId: 9,
  rowVersion: 3,
};
const page = (content = [], total = content.length) => ({
  data: { content, totalElements: total, totalPages: Math.ceil(total / 30), number: 0, size: 30 },
});
let storedViews;
let workspace;
function Location() {
  return <output data-testid="location">{useLocation().search}</output>;
}
function mount(query = '?queue=activity&type=tasks&period=all') {
  return render(
    <MemoryRouter
      initialEntries={['/dashboard/workqueue' + query]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <WorkqueuePage />
      <Location />
    </MemoryRouter>,
  );
}
function baseGet(path, config) {
  if (path.startsWith('/platform/views/'))
    return Promise.resolve({ data: storedViews[path.split('/').pop()] || [] });
  if (path.endsWith('/access')) return Promise.resolve({ data: { canWrite: true } });
  if (path === '/workflows/instances') return Promise.resolve(page());
  if (config?.params?.size === 1) return Promise.resolve(page([], 2));
  if (path === '/tasks') return Promise.resolve(page([task]));
  if (path === '/calls') return Promise.resolve(page([{ ...task, id: 2, subject: 'New call' }]));
  if (path === '/leads')
    return Promise.resolve(
      page([{ id: 11, firstName: 'Asha', lastName: 'Rao', assignedTo: 7, status: 'NEW' }]),
    );
  return Promise.resolve(page());
}
beforeEach(() => {
  vi.clearAllMocks();
  storedViews = {};
  workspace = {
    modules: [
      ...activities,
      leads,
      {
        key: 'contacts',
        label: 'Contacts',
        apiPath: '/api/v1/contacts',
        permission: 'CUSTOMERS',
        fields: leads.fields,
      },
    ],
    user: {
      id: 7,
      companyId: 'a',
      fullName: 'Sales owner',
      roles: ['ROLE_SALES'],
      permissions: ['READ_CUSTOMERS', 'WRITE_CUSTOMERS'],
    },
    organization: { timeZone: 'Asia/Kolkata', currency: 'INR' },
    loading: false,
  };
  useWorkspace.mockReturnValue(workspace);
  CRM_API.get.mockImplementation(baseGet);
  CRM_API.post.mockImplementation(async (path, body) => {
    const module = path.split('/').pop();
    const row = { ...body, id: 40 };
    storedViews[module] = [...(storedViews[module] || []), row];
    return { data: row };
  });
  CRM_API.put.mockImplementation(async (path, body) => {
    if (path.startsWith('/platform/views/')) {
      const module = path.split('/')[3];
      const row = { ...body, id: 40 };
      storedViews[module] = [row];
      return { data: row };
    }
    return { data: { ...task, ...body } };
  });
  CRM_API.delete.mockImplementation(async (path) => {
    storedViews[path.split('/')[3]] = [];
    return { data: null };
  });
});
describe('Workqueue click paths', () => {
  it('queries owner and open statuses for both counts and list, and checks row access', async () => {
    mount();
    expect(await screen.findByRole('link', { name: 'Call Asha' })).toBeTruthy();
    expect(await screen.findByRole('button', { name: 'Complete', exact: true })).toBeTruthy();
    const requests = CRM_API.get.mock.calls.filter(([path]) => path === '/tasks');
    expect(requests.some(([, config]) => config.params.size === 1)).toBe(true);
    for (const [, config] of requests) {
      const text = config.params.filter;
      expect(text).toContain('assignedTo');
      expect(text).toContain('NOT_STARTED');
      expect(text).toContain('IN_PROGRESS');
      expect(text).not.toContain('COMPLETED');
      expect(text).not.toContain('CANCELLED');
    }
    expect(CRM_API.get).toHaveBeenCalledWith('/tasks/1/access', expect.any(Object));
    expect(screen.getByLabelText('Tasks count').textContent).toBe('2');
  });
  it('ignores older results after a tab change and aborts their requests', async () => {
    let resolveOld;
    let oldSignal;
    const pending = new Promise((resolve) => {
      resolveOld = resolve;
    });
    CRM_API.get.mockImplementation((path, config) => {
      if (path === '/tasks' && config.params.size !== 1) {
        oldSignal = config.signal;
        return pending;
      }
      return baseGet(path, config);
    });
    mount();
    await waitFor(() => expect(oldSignal).toBeTruthy());
    await userEvent.click(screen.getByRole('button', { name: /^Calls/ }));
    expect(await screen.findByRole('link', { name: 'New call' })).toBeTruthy();
    await act(async () => {
      resolveOld(page([{ ...task, subject: 'Old task result' }]));
    });
    expect(screen.queryByText('Old task result')).toBeNull();
    expect(oldSignal.aborted).toBe(true);
    expect(screen.getByTestId('location').textContent).toContain('type=calls');
  });
  it('keeps failed module counts unavailable and does not display an empty success', async () => {
    CRM_API.get.mockImplementation((path, config) =>
      path === '/tasks'
        ? Promise.reject(new Error('Task service unavailable.'))
        : baseGet(path, config),
    );
    mount();
    expect(await screen.findByText('Task service unavailable.', { exact: true })).toBeTruthy();
    expect(screen.getByLabelText('Tasks count').textContent).toBe('Unavailable');
    expect(screen.getByLabelText('Calls count').textContent).toBe('2');
    expect(screen.queryByText('Nothing waiting here')).toBeNull();
    expect(screen.getByText('Count unavailable')).toBeTruthy();
  });
  it('restores saved queue filters from its deep link and keeps owner mandatory', async () => {
    storedViews.leads = [
      {
        id: 40,
        name: 'Workqueue · Qualified leads',
        configuration: {
          columns: ['status'],
          size: 30,
          filter: { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
        },
      },
    ];
    mount('?queue=40&type=leads&period=today');
    expect(await screen.findByRole('link', { name: 'Asha Rao' })).toBeTruthy();
    const request = CRM_API.get.mock.calls.find(([path]) => path === '/leads');
    expect(JSON.parse(request[1].params.filter)).toEqual({
      operator: 'AND',
      conditions: [
        { field: 'assignedTo', operator: 'EQ', value: 7 },
        { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
      ],
    });
    expect(screen.getByRole('heading', { name: 'Qualified leads' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Refresh', exact: true }));
    await waitFor(() =>
      expect(CRM_API.get.mock.calls.filter(([path]) => path === '/leads').length).toBeGreaterThan(
        1,
      ),
    );
    expect(screen.getByTestId('location').textContent).toContain('queue=40');
  });
  it('persists Add and Customize queue through real saved-view APIs', async () => {
    mount('?queue=records&type=leads');
    expect(await screen.findByRole('link', { name: 'Asha Rao' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Add queue', exact: true }));
    const dialog = screen.getByRole('dialog', { name: 'Add a queue' });
    const name = within(dialog).getByLabelText('Queue name');
    await userEvent.clear(name);
    await userEvent.type(name, 'My focus');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Save queue' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith(
        '/platform/views/leads',
        expect.objectContaining({ name: 'Workqueue · My focus' }),
      ),
    );
    expect(await screen.findByRole('heading', { name: 'My focus' })).toBeTruthy();
    expect(screen.getByTestId('location').textContent).toContain('queue=40');
    await userEvent.click(screen.getByRole('button', { name: 'Customize queue', exact: true }));
    const edit = screen.getByRole('dialog', { name: 'Customize saved queue' });
    await userEvent.clear(within(edit).getByLabelText('Queue name'));
    await userEvent.type(within(edit).getByLabelText('Queue name'), 'Renamed focus');
    await userEvent.click(within(edit).getByRole('button', { name: 'Save queue' }));
    await waitFor(() =>
      expect(CRM_API.put).toHaveBeenCalledWith(
        '/platform/views/leads/40',
        expect.objectContaining({ name: 'Workqueue · Renamed focus' }),
      ),
    );
    expect(await screen.findByRole('heading', { name: 'Renamed focus' })).toBeTruthy();
  });
  it('retains rows when changing presentation settings and uses typed filter controls', async () => {
    mount();
    expect(await screen.findByRole('link', { name: 'Call Asha' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'View settings' }));
    const dialog = screen.getByRole('dialog', { name: 'View settings' });
    await userEvent.click(within(dialog).getByLabelText('Compact rows'));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Apply settings' }));
    expect(await screen.findByRole('link', { name: 'Call Asha' })).toBeTruthy();
    expect(screen.getByRole('table').className).toContain('crm-table-compact');
    await userEvent.click(screen.getByRole('button', { name: 'Filter', exact: true }));
    const filter = screen.getByRole('dialog', { name: 'Filter this queue' });
    await userEvent.click(within(filter).getByRole('button', { name: 'Add condition' }));
    await userEvent.selectOptions(within(filter).getByLabelText('Filter field'), 'priority');
    await userEvent.selectOptions(within(filter).getByLabelText('Filter value'), 'HIGH');
    await userEvent.click(within(filter).getByRole('button', { name: 'Apply filters' }));
    await waitFor(() =>
      expect(
        CRM_API.get.mock.calls.some(
          ([path, config]) => path === '/tasks' && config?.params?.filter?.includes('HIGH'),
        ),
      ).toBe(true),
    );
  });
  it('checks current access again and sends only status and version when completing', async () => {
    mount();
    await userEvent.click(await screen.findByRole('button', { name: 'Complete', exact: true }));
    await waitFor(() =>
      expect(CRM_API.put).toHaveBeenCalledWith('/tasks/1', { status: 'COMPLETED', rowVersion: 3 }),
    );
    expect(
      CRM_API.get.mock.calls.filter(([path]) => path === '/tasks/1/access').length,
    ).toBeGreaterThanOrEqual(2);
    expect(await screen.findByText('1 activity completed.')).toBeTruthy();
  });
  it('never exposes completion for a read-only status field', async () => {
    workspace.modules = workspace.modules.map((module) =>
      module.key === 'tasks'
        ? {
            ...module,
            fields: module.fields.map((field) =>
              field.key === 'status' ? { ...field, readOnly: true } : field,
            ),
          }
        : module,
    );
    mount();
    expect(await screen.findByRole('link', { name: 'Call Asha' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Complete', exact: true })).toBeNull();
    expect(CRM_API.get.mock.calls.some(([path]) => path === '/tasks/1/access')).toBe(false);
  });
  it('rechecks revoked row access before a write and preserves the denial after reload', async () => {
    let checks = 0;
    CRM_API.get.mockImplementation((path, config) =>
      path === '/tasks/1/access'
        ? Promise.resolve({ data: { canWrite: ++checks === 1 } })
        : baseGet(path, config),
    );
    mount();
    await userEvent.click(await screen.findByRole('button', { name: 'Complete', exact: true }));
    expect(
      await screen.findByText(
        '1 could not be completed. Your current permissions do not allow completing this activity.',
      ),
    ).toBeTruthy();
    expect(CRM_API.put).not.toHaveBeenCalled();
    expect(await screen.findByText('Read only')).toBeTruthy();
  });
  it('removes a saved queue only after confirmation and retains the underlying record route', async () => {
    storedViews.leads = [
      { id: 40, name: 'Workqueue · Focus', configuration: { columns: ['status'] } },
    ];
    mount('?queue=40&type=leads');
    expect(await screen.findByRole('link', { name: 'Asha Rao' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Customize queues' }));
    await userEvent.click(screen.getByRole('button', { name: 'Remove Focus' }));
    expect(CRM_API.delete).not.toHaveBeenCalled();
    const dialog = screen.getByRole('dialog', { name: 'Remove saved queue' });
    await userEvent.click(
      within(dialog).getByRole('button', { name: 'Remove queue', exact: true }),
    );
    await waitFor(() => expect(CRM_API.delete).toHaveBeenCalledWith('/platform/views/leads/40'));
    expect(await screen.findByRole('link', { name: 'Asha Rao' })).toBeTruthy();
    expect(screen.getByTestId('location').textContent).toContain('queue=records');
  });
  it('saves current filters and view settings when customizing an existing queue', async () => {
    storedViews.leads = [
      {
        id: 40,
        name: 'Workqueue · Focus',
        configuration: {
          columns: ['status'],
          filter: { field: 'status', operator: 'EQ', value: 'NEW' },
        },
      },
    ];
    const filter = encodeURIComponent(
      JSON.stringify({ field: 'status', operator: 'EQ', value: 'QUALIFIED' }),
    );
    mount('?queue=40&type=leads&compact=1&filter=' + filter);
    expect(await screen.findByRole('link', { name: 'Asha Rao' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Customize queue', exact: true }));
    const dialog = screen.getByRole('dialog', { name: 'Customize saved queue' });
    expect(within(dialog).getByLabelText('Filter value').value).toBe('QUALIFIED');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Save queue' }));
    await waitFor(() => expect(CRM_API.put).toHaveBeenCalled());
    const body = CRM_API.put.mock.calls.find(([path]) => path === '/platform/views/leads/40')[1];
    expect(body.configuration.compact).toBe(true);
    expect(JSON.stringify(body.configuration.filter)).toContain('QUALIFIED');
    expect(JSON.stringify(body.configuration.filter)).not.toContain('NEW');
  });
  it('does not fall back to a broader record list for an unavailable saved queue', async () => {
    mount('?queue=999&type=leads');
    expect(
      await screen.findByText(
        'This saved queue is unavailable. It may have been removed or belongs to another user.',
      ),
    ).toBeTruthy();
    expect(CRM_API.get.mock.calls.some(([path]) => path === '/leads')).toBe(false);
    expect(screen.queryByText('Nothing waiting here')).toBeNull();
  });
  it('keeps completion failure visible after automatic reload', async () => {
    CRM_API.put.mockRejectedValue(new Error('Activity changed. Refresh and retry.'));
    mount();
    await userEvent.click(await screen.findByRole('button', { name: 'Complete', exact: true }));
    expect(
      await screen.findByText('1 could not be completed. Activity changed. Refresh and retry.'),
    ).toBeTruthy();
    await waitFor(() =>
      expect(
        CRM_API.get.mock.calls.filter(
          ([path, config]) => path === '/tasks' && config.params.size !== 1,
        ).length,
      ).toBeGreaterThan(1),
    );
    expect(
      screen.getByText('1 could not be completed. Activity changed. Refresh and retry.'),
    ).toBeTruthy();
  });
  it('requests paginated current-user active Blueprint jobs and opens actual job details', async () => {
    CRM_API.get.mockImplementation((path, config) =>
      path === '/workflows/instances/5'
        ? Promise.resolve({
            data: {
              id: 5,
              module: 'leads',
              recordId: 11,
              state: 'Qualify',
              status: 'ACTIVE',
              updatedAt: '2026-11-24T09:00:00',
            },
          })
        : path === '/workflows/instances' && config.params.size !== 1
          ? Promise.resolve(
              page([{ id: 5, module: 'leads', recordId: 11, state: 'Qualify', status: 'ACTIVE' }]),
            )
          : baseGet(path, config),
    );
    mount('?queue=blueprint&type=tasks');
    await userEvent.click(await screen.findByRole('button', { name: 'View job' }));
    expect(await screen.findByRole('link', { name: 'Leads record #11' })).toBeTruthy();
    expect(CRM_API.get).toHaveBeenCalledWith(
      '/workflows/instances',
      expect.objectContaining({
        params: expect.objectContaining({ mine: true, active: true, kind: 'BLUEPRINT' }),
      }),
    );
  });
  it('shows all observed periods and restores a specific date from the URL', async () => {
    mount('?queue=activity&type=tasks&period=specific&date=2028-02-29');
    expect(await screen.findByRole('link', { name: 'Call Asha' })).toBeTruthy();
    const periods = screen.getByLabelText('Workqueue period');
    expect(Array.from(periods.options).map((option) => option.textContent)).toEqual(
      expect.arrayContaining([
        'Today & Overdue',
        'Today',
        'Tomorrow',
        'Overdue',
        'This Week',
        'Next Week',
        'This Month',
        'Next Month',
        'On a Specific Date',
      ]),
    );
    expect(screen.getByLabelText('Workqueue specific date').value).toBe('2028-02-29');
    const source = CRM_API.get.mock.calls.find(
      ([path, config]) => path === '/tasks' && config.params.size !== 1,
    );
    expect(source[1].params.filter).toContain('2028-02-29');
    expect(source[1].params.filter).toContain('2028-03-01');
    await userEvent.selectOptions(periods, 'nextWeek');
    expect(await screen.findByText('Weeks run Monday–Sunday.')).toBeTruthy();
    expect(screen.getByTestId('location').textContent).toContain('period=nextWeek');
  });
  it('persists the supported My Tasks suggestion and leaves history-dependent suggestions pending', async () => {
    mount();
    await screen.findByRole('link', { name: 'Call Asha' });
    await userEvent.click(screen.getByRole('button', { name: 'Suggested queues' }));
    const catalog = screen.getByRole('dialog', { name: 'Suggested queues' });
    expect(within(catalog).getByText('Leads missed last week')).toBeTruthy();
    expect(
      within(catalog).queryByRole('button', { name: 'Add Leads missed last week' }),
    ).toBeNull();
    await userEvent.click(within(catalog).getByRole('button', { name: 'Add My Tasks' }));
    const editor = screen.getByRole('dialog', { name: 'Add a queue' });
    expect(within(editor).getByLabelText('Queue name').value).toBe('My Tasks');
    await userEvent.click(within(editor).getByRole('button', { name: 'Save queue' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith(
        '/platform/views/tasks',
        expect.objectContaining({ name: 'Workqueue · My Tasks' }),
      ),
    );
    expect(await screen.findByRole('heading', { name: 'My Tasks' })).toBeTruthy();
    expect(screen.getByTestId('location').textContent).toContain('type=tasks');
    expect(screen.getByTestId('location').textContent).toContain('queue=40');
    const persisted = CRM_API.post.mock.calls[0][1].configuration.filter;
    expect(JSON.stringify(persisted)).toContain('assignedTo');
    expect(JSON.stringify(persisted)).toContain('NOT_STARTED');
    expect(JSON.stringify(persisted)).not.toContain('COMPLETED');
  });
});
