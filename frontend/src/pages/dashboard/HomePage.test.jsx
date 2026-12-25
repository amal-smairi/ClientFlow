import { beforeEach, describe, expect, it, vi } from 'vitest';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, useLocation } from 'react-router-dom';
import HomePage from './HomePage';
import { CRM_API, getDashboardAnalytics } from '../../services/api';

const { workspace } = vi.hoisted(() => ({
  workspace: { user: {}, organization: {}, modules: [], setOrganization: vi.fn() },
}));
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), put: vi.fn() },
  getDashboardAnalytics: vi.fn(),
  updateOrganization: vi.fn(),
  apiError: (error) => error.response?.data?.message || error.message,
}));
vi.mock('../../context/WorkspaceContext', () => ({
  useWorkspace: () => workspace,
}));

const defaults = () => ({
  view: 'CLASSIC',
  components: ['overview', 'tasks', 'meetings', 'calls', 'deals'],
  setupCollapsed: false,
  activeSetupStep: 'team',
  version: 0,
});
const clone = (value) => JSON.parse(JSON.stringify(value));
const page = (content = [], total = content.length, number = 0, size = 5) => ({
  content,
  totalElements: total,
  number,
  size,
  totalPages: Math.max(1, Math.ceil(total / size)),
});
const deferred = () => {
  let resolve, reject;
  const promise = new Promise((success, failure) => {
    resolve = success;
    reject = failure;
  });
  return { promise, resolve, reject };
};
let saved;
const moduleDefinitions = () =>
  ['tasks', 'meetings', 'calls', 'deals'].map((key) => ({
    key,
    label: key[0].toUpperCase() + key.slice(1),
    permission: key === 'deals' ? 'DEALS' : 'CUSTOMERS',
    apiPath: '/api/v1/' + key,
    fields: [
      'subject',
      'title',
      'status',
      'stage',
      'dueDate',
      'startTime',
      'expectedCloseDate',
      'value',
      'assignedTo',
    ].map((field) => ({ key: field })),
  }));
function Location() {
  return <output aria-label="Current route">{useLocation().pathname}</output>;
}
function renderHome() {
  return render(
    <MemoryRouter
      initialEntries={['/dashboard']}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <HomePage />
      <Location />
    </MemoryRouter>,
  );
}
async function ready() {
  await waitFor(() => expect(screen.getByLabelText('Home view').disabled).toBe(false));
}
beforeEach(() => {
  vi.clearAllMocks();
  saved = defaults();
  workspace.user = {
    id: 7,
    companyId: 'company-a',
    roles: ['ROLE_SALES'],
    fullName: 'Asha Rao',
    permissions: ['READ_CUSTOMERS', 'WRITE_CUSTOMERS', 'READ_DEALS', 'WRITE_DEALS'],
  };
  workspace.organization = {
    companyId: 'company-a',
    name: 'Fixture CRM',
    currency: 'INR',
    timeZone: 'Asia/Kolkata',
    setupSteps: {},
  };
  workspace.modules = moduleDefinitions();
  workspace.setOrganization.mockImplementation((organization) => {
    workspace.organization = organization;
  });
  getDashboardAnalytics.mockResolvedValue({
    totalLeads: 1,
    totalContacts: 1,
    totalDeals: 1,
    totalRevenue: '100.00',
  });
  CRM_API.get.mockImplementation(async (path) => {
    if (path === '/platform/home-preferences') return { data: clone(saved) };
    if (path === '/platform/organization') return { data: clone(workspace.organization) };
    if (path === '/pipelines')
      return {
        data: [
          {
            id: 3,
            stages: [
              { code: 'NEW', closed: false },
              { code: 'CUSTOM_WON', closed: true },
            ],
          },
        ],
      };
    return { data: page() };
  });
  CRM_API.put.mockImplementation(async (path, input) => {
    if (path === '/platform/home-preferences') {
      if (input.version !== saved.version)
        throw { response: { status: 409, data: { message: 'Home changed in another session.' } } };
      saved = { ...clone(input), version: saved.version + 1 };
      return { data: clone(saved) };
    }
    if (path.startsWith('/platform/organization/steps/')) {
      return {
        data: {
          ...workspace.organization,
          setupSteps: {
            ...workspace.organization.setupSteps,
            [path.split('/').at(-1)]: input.complete,
          },
        },
      };
    }
    throw new Error('Unexpected write: ' + path);
  });
});
describe('Home click paths', () => {
  it('requests owner-scoped unfinished activities and pipeline-aware upcoming deals', async () => {
    renderHome();
    await screen.findByText('No upcoming deals assigned to you');
    expect(screen.getByText('View deals')).toBeTruthy();
    expect(screen.queryByText('Open deals')).toBeNull();
    for (const type of ['tasks', 'meetings', 'calls']) {
      const [, options] = CRM_API.get.mock.calls.find(([path]) => path === '/' + type);
      const conditions = JSON.parse(options.params.filter).conditions;
      expect(conditions.slice(0, 3)).toEqual([
        { field: 'assignedTo', operator: 'EQ', value: 7 },
        { field: 'status', operator: 'NE', value: 'COMPLETED' },
        { field: 'status', operator: 'NE', value: 'CANCELLED' },
      ]);
      if (type !== 'tasks')
        expect(conditions[3]).toEqual({
          field: 'startTime',
          operator: 'GTE',
          value: expect.stringMatching(/Z$/),
        });
    }
    const [, options] = CRM_API.get.mock.calls.find(([path]) => path === '/deals');
    const filter = JSON.parse(options.params.filter);
    expect(filter.conditions[0]).toEqual({ field: 'assignedTo', operator: 'EQ', value: 7 });
    expect(filter.conditions[2].conditions[0].conditions).toEqual([
      { field: 'pipelineId', operator: 'EQ', value: 3 },
      { field: 'stage', operator: 'NE', value: 'CUSTOM_WON' },
    ]);
    expect(screen.getByRole('link', { name: 'Create task' }).getAttribute('href')).toBe(
      '/dashboard/tasks/create',
    );
  });

  it('shows failures separately from zero metrics and successful empty lists', async () => {
    getDashboardAnalytics.mockRejectedValue(new Error('Analytics is unavailable.'));
    CRM_API.get.mockImplementation(async (path) => {
      if (path === '/platform/home-preferences') return { data: clone(saved) };
      if (path === '/pipelines') return { data: [] };
      throw new Error('Records are unavailable.');
    });
    renderHome();
    expect(await screen.findByText('Analytics is unavailable.')).toBeTruthy();
    await waitFor(() => expect(screen.getAllByText('Records are unavailable.')).toHaveLength(4));
    expect(screen.getAllByText('—')).toHaveLength(4);
    expect(screen.queryByText('No open tasks assigned to you')).toBeNull();
    expect(screen.queryByText('No upcoming calls assigned to you')).toBeNull();
  });

  it('adds, reorders, removes, and reloads an exact personal component order', async () => {
    const user = userEvent.setup();
    saved = { ...defaults(), view: 'PERSONAL', components: ['overview', 'tasks'], version: 4 };
    const first = renderHome();
    await ready();
    await user.click(screen.getByRole('button', { name: 'Add or organize components' }));
    const editor = screen.getByRole('dialog', { name: 'Customize My Home' });
    await user.click(within(editor).getByRole('button', { name: 'Add My upcoming meetings' }));
    expect(within(editor).queryByRole('button', { name: 'Add My upcoming meetings' })).toBeNull();
    await user.click(within(editor).getByRole('button', { name: 'Move meetings up' }));
    await user.click(within(editor).getByRole('button', { name: 'Remove overview component' }));
    await user.click(within(editor).getByRole('button', { name: 'Save personal layout' }));
    await waitFor(() => expect(saved.components).toEqual(['meetings', 'tasks']));
    expect(saved.view).toBe('PERSONAL');
    expect(saved.version).toBe(5);
    expect(CRM_API.put.mock.calls[0][1].version).toBe(4);
    first.unmount();
    renderHome();
    await ready();
    const home = screen.getByLabelText('Home components');
    expect(
      within(home)
        .getAllByRole('region')
        .map((region) => region.getAttribute('aria-label')),
    ).toEqual(['My upcoming meetings component', 'My open tasks component']);
    expect(within(home).queryByLabelText('Company overview component')).toBeNull();
  });

  it('cancels an editor draft without changing stored components or records', async () => {
    const user = userEvent.setup();
    renderHome();
    await ready();
    await user.click(screen.getByRole('button', { name: 'Customize My Home' }));
    const editor = screen.getByRole('dialog', { name: 'Customize My Home' });
    await user.click(within(editor).getByRole('button', { name: 'Remove overview component' }));
    await user.click(within(editor).getByRole('button', { name: 'Cancel' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(saved).toEqual(defaults());
    expect(CRM_API.put).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Company overview component')).toBeTruthy();
  });

  it('keeps the newest component refresh when an older request finishes last', async () => {
    saved = { ...defaults(), view: 'PERSONAL', components: ['overview'] };
    const oldRequest = deferred(),
      newRequest = deferred();
    getDashboardAnalytics.mockReset();
    getDashboardAnalytics
      .mockReturnValueOnce(oldRequest.promise)
      .mockReturnValueOnce(newRequest.promise);
    renderHome();
    await ready();
    await waitFor(() => expect(getDashboardAnalytics).toHaveBeenCalledTimes(1));
    fireEvent.click(screen.getByRole('button', { name: 'Refresh Company overview' }));
    await waitFor(() => expect(getDashboardAnalytics).toHaveBeenCalledTimes(2));
    await act(async () => newRequest.resolve({ totalLeads: 22 }));
    expect(await screen.findByText('22')).toBeTruthy();
    await act(async () => oldRequest.resolve({ totalLeads: 11 }));
    expect(screen.queryByText('11')).toBeNull();
    expect(screen.getByText('22')).toBeTruthy();
  });

  it('expands with server pagination, links to records, and resets page after closing', async () => {
    const user = userEvent.setup();
    saved = { ...defaults(), view: 'PERSONAL', components: ['tasks'] };
    const baseGet = CRM_API.get.getMockImplementation();
    CRM_API.get.mockImplementation(async (path, options) => {
      if (path === '/tasks') {
        const number = options.params.page;
        return {
          data: page(
            [
              {
                id: 90 + number,
                subject: 'Follow up page ' + (number + 1),
                status: 'PENDING',
                dueDate: '2030-01-01',
              },
            ],
            25,
            number,
            options.params.size,
          ),
        };
      }
      return baseGet(path, options);
    });
    renderHome();
    await screen.findByText('Follow up page 1');
    expect(screen.getByRole('link', { name: /Follow up page 1/ }).getAttribute('href')).toBe(
      '/dashboard/tasks/90',
    );
    await user.click(screen.getByRole('button', { name: 'Expand My open tasks' }));
    const dialog = screen.getByRole('dialog', { name: 'My open tasks' });
    await within(dialog).findByText('25 matching records · Page 1 of 2');
    await user.click(within(dialog).getByRole('button', { name: 'Next' }));
    expect(await within(dialog).findByText('Follow up page 2')).toBeTruthy();
    await user.click(within(dialog).getByRole('button', { name: 'Close dialog' }));
    await waitFor(() => {
      const last = CRM_API.get.mock.calls.filter(([path]) => path === '/tasks').at(-1);
      expect(last[1].params).toMatchObject({ page: 0, size: 5 });
    });
  });

  it('resumes the setup pane, skips without completing work, and follows the real users route', async () => {
    const user = userEvent.setup();
    saved = { ...defaults(), view: 'BEGIN' };
    workspace.user.roles = ['ROLE_ADMIN'];
    renderHome();
    await ready();
    const steps = screen.getByRole('navigation', { name: 'Business setup steps' });
    await user.click(within(steps).getByRole('button', { name: /Configure your sales pipeline/ }));
    expect(await screen.findByRole('button', { name: 'Create pipeline' })).toBeTruthy();
    await waitFor(() => expect(saved.activeSetupStep).toBe('pipeline'));
    await user.click(screen.getByRole('button', { name: 'Skip for now' }));
    await waitFor(() => expect(saved.activeSetupStep).toBe('email'));
    expect(screen.getByRole('button', { name: 'Configure email' })).toBeTruthy();
    expect(CRM_API.put.mock.calls.every(([path]) => path === '/platform/home-preferences')).toBe(
      true,
    );
    await user.click(within(steps).getByRole('button', { name: /Invite your team/ }));
    await waitFor(() => expect(saved.activeSetupStep).toBe('team'));
    await user.click(screen.getByRole('button', { name: 'Invite users' }));
    expect(screen.getByLabelText('Current route').textContent).toBe('/dashboard/team');
  });

  it('saves only the selected setup step and ignores a stale organization reload', async () => {
    saved = { ...defaults(), view: 'BEGIN', activeSetupStep: 'pipeline' };
    workspace.user.roles = ['ROLE_ADMIN'];
    workspace.organization.setupSteps = { team: true };
    const oldOrganization = deferred(),
      stepSave = deferred();
    const baseGet = CRM_API.get.getMockImplementation();
    CRM_API.get.mockImplementation((path, options) =>
      path === '/platform/organization' ? oldOrganization.promise : baseGet(path, options),
    );
    CRM_API.put.mockImplementation(() => stepSave.promise);
    renderHome();
    await ready();
    fireEvent.click(screen.getByRole('button', { name: 'Mark this step complete' }));
    expect(CRM_API.put).toHaveBeenCalledWith('/platform/organization/steps/pipeline', {
      complete: true,
    });
    expect(screen.getByRole('button', { name: 'Refresh Home' }).disabled).toBe(true);
    const updated = { ...workspace.organization, setupSteps: { team: true, pipeline: true } };
    await act(async () => stepSave.resolve({ data: updated }));
    await waitFor(() => expect(workspace.setOrganization).toHaveBeenLastCalledWith(updated));
    await act(async () => oldOrganization.resolve({ data: { ...updated, setupSteps: {} } }));
    expect(workspace.setOrganization).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('button', { name: 'Refresh Home' }).disabled).toBe(false);
  });

  it('retains a conflicted layout draft and requires reloading the saved version before reapplying', async () => {
    const user = userEvent.setup();
    saved = { ...defaults(), view: 'PERSONAL', components: ['overview'], version: 1 };
    renderHome();
    await ready();
    await user.click(screen.getByRole('button', { name: 'Add or organize components' }));
    const editor = screen.getByRole('dialog', { name: 'Customize My Home' });
    await user.click(within(editor).getByRole('button', { name: 'Add My open tasks' }));
    saved = { ...saved, components: ['calls'], version: 2 };
    await user.click(within(editor).getByRole('button', { name: 'Save personal layout' }));
    expect(await within(editor).findByText('Home changed in another session.')).toBeTruthy();
    expect(within(editor).getByRole('button', { name: 'Save personal layout' }).disabled).toBe(
      true,
    );
    await user.click(within(editor).getByRole('button', { name: 'Reload saved layout' }));
    await waitFor(() =>
      expect(within(editor).getByRole('button', { name: 'Save personal layout' }).disabled).toBe(
        false,
      ),
    );
    expect(within(editor).getByText('2. My open tasks')).toBeTruthy();
    await user.click(within(editor).getByRole('button', { name: 'Save personal layout' }));
    await waitFor(() => expect(saved.components).toEqual(['overview', 'tasks']));
    expect(CRM_API.put.mock.calls.at(-1)[1].version).toBe(2);
    expect(saved.version).toBe(3);
  });
});
