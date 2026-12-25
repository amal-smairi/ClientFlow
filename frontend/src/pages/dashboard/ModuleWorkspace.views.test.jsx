import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Link, MemoryRouter, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import ModuleWorkspace from './ModuleWorkspace';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API } from '../../services/api';

vi.mock('../../context/WorkspaceContext', () => ({ useWorkspace: vi.fn() }));
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  convertLead: vi.fn(),
  getAllUsers: vi.fn().mockResolvedValue([]),
  apiError: (error) => error.message || 'Request failed.',
}));

const fields = [
  { key: 'firstName', label: 'First name', type: 'text', required: true },
  { key: 'lastName', label: 'Last name', type: 'text', required: true },
  { key: 'email', label: 'Email', type: 'email' },
  { key: 'company', label: 'Company', type: 'text' },
  {
    key: 'status',
    label: 'Status',
    type: 'select',
    required: true,
    options: ['NEW', 'QUALIFIED', 'CONVERTED'],
  },
  { key: 'score', label: 'Score', type: 'number' },
];
const module = {
  key: 'leads',
  label: 'Leads',
  apiPath: '/api/v1/leads',
  permission: 'CUSTOMERS',
  fields,
  capabilities: { create: true, update: true, delete: true },
};
const records = [
  {
    id: 1,
    firstName: 'Asha',
    lastName: 'Rao',
    email: 'asha@example.test',
    company: 'Studio',
    status: 'QUALIFIED',
    score: 85,
  },
  {
    id: 2,
    firstName: 'Maya',
    lastName: 'Shah',
    email: 'maya@example.test',
    company: 'Studio',
    status: 'NEW',
    score: 60,
  },
];
let views;
let failRecordTwo;
const workspace = () => ({
  modules: [module],
  user: { id: 1, companyId: 'org-a', roles: ['ROLE_ADMIN'], permissions: [] },
  organization: { currency: 'INR', timeZone: 'Asia/Kolkata' },
  loading: false,
  loadWorkspace: vi.fn(),
});

function BrowserControls() {
  const location = useLocation();
  const navigate = useNavigate();
  return (
    <nav aria-label="Browser test controls">
      <output data-testid="location">{location.pathname + location.search}</output>
      <button onClick={() => navigate(-1)}>Browser back</button>
      <button onClick={() => navigate(1)}>Browser forward</button>
      <Link to="/dashboard/leads/2">Open record two</Link>
    </nav>
  );
}
function App({ path }) {
  return (
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <BrowserControls />
      <Routes>
        <Route path="/dashboard/:module" element={<ModuleWorkspace />} />
        <Route path="/dashboard/:module/:recordId" element={<ModuleWorkspace />} />
        <Route path="/dashboard/:module/:recordId/:action" element={<ModuleWorkspace />} />
      </Routes>
    </MemoryRouter>
  );
}
const mount = (path = '/dashboard/leads') => render(<App path={path} />);
const location = () => screen.getByTestId('location').textContent;
const listCalls = () => CRM_API.get.mock.calls.filter(([path]) => path === '/leads');
const lastList = () => listCalls().at(-1)?.[1].params;

beforeEach(() => {
  vi.clearAllMocks();
  views = [];
  failRecordTwo = false;
  useWorkspace.mockReturnValue(workspace());
  CRM_API.get.mockImplementation(async (path, options = {}) => {
    if (path === '/platform/views/leads') return { data: [...views] };
    if (path.endsWith('/access')) return { data: { canWrite: true, canDelete: true } };
    if (path.endsWith('/conversion')) return { data: {} };
    if (path === '/leads')
      return {
        data: {
          content: records,
          number: options.params?.page || 0,
          size: options.params?.size || 30,
          totalElements: 2,
          totalPages: 1,
        },
      };
    if (/^\/leads\/\d+$/.test(path)) {
      const id = Number(path.split('/').at(-1));
      if (id === 2 && failRecordTwo) throw new Error('This record is unavailable.');
      return { data: records.find((record) => record.id === id) || { ...records[0], id } };
    }
    return { data: [] };
  });
  CRM_API.post.mockImplementation(async (path, body) => {
    if (path === '/platform/views/leads') {
      const saved = { id: views.length + 7, ...body };
      views.push(saved);
      return { data: saved };
    }
    return { data: { id: 12, ...body } };
  });
  CRM_API.put.mockResolvedValue({ data: records[0] });
  CRM_API.delete.mockResolvedValue({ status: 204 });
});

describe('Module list click paths', () => {
  it('applies nested AND/OR typed filters and rejects incomplete conditions without fetching', async () => {
    const user = userEvent.setup();
    mount();
    await screen.findByRole('link', { name: 'Asha' });
    await user.click(screen.getByRole('button', { name: /^Filters/ }));
    const panel = screen.getByRole('region', { name: 'Advanced filters' });
    await user.click(within(panel).getByRole('button', { name: 'Apply filters' }));
    expect(await within(panel).findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('Enter a value'),
    );
    expect(listCalls()).toHaveLength(1);
    await user.selectOptions(within(panel).getByLabelText('Filter field 1'), 'status');
    await user.selectOptions(within(panel).getByLabelText('Filter value 1'), 'QUALIFIED');
    await user.click(within(panel).getByRole('button', { name: 'Add condition', exact: true }));
    await user.selectOptions(within(panel).getByLabelText('Filter field 2'), 'score');
    await user.selectOptions(within(panel).getByLabelText('Filter operator 2'), 'GTE');
    await user.type(within(panel).getByLabelText('Filter value 2'), '80');
    await user.click(within(panel).getByRole('button', { name: 'Add group', exact: true }));
    const group = within(panel).getByRole('group', { name: 'Condition group 3' });
    await user.selectOptions(within(group).getByLabelText('Filter operator 3.1'), 'CONTAINS');
    await user.type(within(group).getByLabelText('Filter value 3.1'), 'Asha');
    await user.click(within(group).getByRole('button', { name: 'Add condition' }));
    await user.selectOptions(within(group).getByLabelText('Filter field 3.2'), 'email');
    await user.selectOptions(within(group).getByLabelText('Filter operator 3.2'), 'CONTAINS');
    await user.type(within(group).getByLabelText('Filter value 3.2'), '@example.test');
    await user.click(within(panel).getByRole('button', { name: 'Apply filters' }));
    await waitFor(() =>
      expect(JSON.parse(lastList().filter)).toEqual({
        operator: 'AND',
        conditions: [
          { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
          { field: 'score', operator: 'GTE', value: '80' },
          {
            operator: 'OR',
            conditions: [
              { field: 'firstName', operator: 'CONTAINS', value: 'Asha' },
              { field: 'email', operator: 'CONTAINS', value: '@example.test' },
            ],
          },
        ],
      }),
    );
    expect(lastList().page).toBe(0);
  });

  it('hydrates a view-only link once, then restores its full state after refresh and browser navigation', async () => {
    views = [
      {
        id: 7,
        name: 'Qualified leads',
        configuration: {
          search: 'Asha',
          sort: 'score,desc',
          columns: ['status', 'firstName'],
          compact: true,
          wrap: true,
          size: 20,
          filter: { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
        },
      },
    ];
    const user = userEvent.setup();
    const app = mount('/dashboard/leads?view=7');
    await waitFor(() =>
      expect(lastList()).toEqual(
        expect.objectContaining({
          search: 'Asha',
          sort: 'score,desc',
          size: 20,
          filter: JSON.stringify({ field: 'status', operator: 'EQ', value: 'QUALIFIED' }),
        }),
      ),
    );
    expect(listCalls().every(([, request]) => request.params.size === 20)).toBe(true);
    expect(screen.getByRole('combobox', { name: 'Saved views' }).value).toBe('7');
    expect(
      screen
        .getAllByRole('columnheader')
        .slice(1, 3)
        .map((header) => header.textContent),
    ).toEqual([expect.stringContaining('Status'), expect.stringContaining('First name')]);
    expect(screen.getByRole('table').className).toContain('crm-table-compact');
    const snapshot = location();
    app.unmount();
    mount(snapshot);
    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: 'Records per page' }).value).toBe('20'),
    );
    await user.click(screen.getByRole('button', { name: 'Sort', exact: true }));
    const sort = await screen.findByRole('dialog', { name: 'Sort records' });
    await user.selectOptions(within(sort).getByLabelText('Sort field'), 'firstName');
    await user.selectOptions(within(sort).getByLabelText('Sort direction'), 'asc');
    await user.click(within(sort).getByRole('button', { name: 'Apply sort' }));
    await waitFor(() => expect(lastList().sort).toBe('firstName,asc'));
    expect(screen.getByRole('combobox', { name: 'Saved views' }).value).toBe('__custom__');
    await user.click(screen.getByRole('button', { name: 'Browser back' }));
    await waitFor(() => expect(lastList().sort).toBe('score,desc'));
    expect(screen.getByRole('combobox', { name: 'Saved views' }).value).toBe('7');
    await user.click(screen.getByRole('button', { name: 'Browser forward' }));
    await waitFor(() => expect(lastList().sort).toBe('firstName,asc'));
  });

  it('saves filter, column order, row display and page size to the real saved-view API', async () => {
    const user = userEvent.setup();
    mount();
    await screen.findByRole('link', { name: 'Asha' });
    await user.selectOptions(
      screen.getByRole('combobox', { name: 'Filter by Status' }),
      'QUALIFIED',
    );
    await user.selectOptions(screen.getByRole('combobox', { name: 'Records per page' }), '20');
    await user.click(screen.getByRole('button', { name: 'View settings' }));
    for (const label of ['Last name', 'Company', 'Status', 'Score'])
      await user.click(screen.getByRole('checkbox', { name: label, exact: true }));
    await user.click(screen.getByRole('checkbox', { name: 'Compact rows' }));
    await user.click(screen.getByRole('checkbox', { name: 'Wrap text' }));
    await user.click(screen.getByRole('button', { name: 'Move Email column left' }));
    await user.click(screen.getByRole('button', { name: 'View settings' }));
    await user.click(screen.getByRole('button', { name: 'Save view', exact: true }));
    const dialog = await screen.findByRole('dialog', { name: 'Save current view' });
    await user.type(within(dialog).getByLabelText('View name'), 'Priority');
    await user.click(within(dialog).getByRole('button', { name: 'Save view' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/platform/views/leads', {
        name: 'Priority',
        configuration: {
          search: '',
          sort: 'createdAt,desc',
          size: 20,
          columns: ['email', 'firstName'],
          compact: true,
          wrap: true,
          filter: { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
        },
      }),
    );
    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: 'Saved views' }).value).toBe('7'),
    );
    expect(new URL('http://test' + location()).searchParams.get('columns')).toBe('email,firstName');
  });

  it('keeps the current table configuration after deleting its saved view', async () => {
    views = [
      {
        id: 7,
        name: 'Qualified leads',
        configuration: {
          size: 20,
          columns: ['email', 'firstName'],
          filter: { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
        },
      },
    ];
    const user = userEvent.setup();
    mount('/dashboard/leads?view=7');
    await screen.findByRole('table');
    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: 'Saved views' }).value).toBe('7'),
    );
    await user.click(screen.getByRole('button', { name: 'Delete saved view' }));
    const dialog = await screen.findByRole('dialog', { name: 'Delete saved view' });
    await user.click(within(dialog).getByRole('button', { name: 'Delete view' }));
    await waitFor(() => expect(CRM_API.delete).toHaveBeenCalledWith('/platform/views/leads/7'));
    expect(screen.getByRole('combobox', { name: 'Saved views' }).value).toBe('__custom__');
    expect(screen.getByRole('combobox', { name: 'Records per page' }).value).toBe('20');
    expect(new URL('http://test' + location()).searchParams.has('view')).toBe(false);
    expect(JSON.parse(lastList().filter)).toEqual({
      field: 'status',
      operator: 'EQ',
      value: 'QUALIFIED',
    });
  });

  it('does not expose saved-view actions between hydration and completion of its list request', async () => {
    views = [
      { id: 7, name: 'Qualified leads', configuration: { columns: ['firstName'], size: 20 } },
    ];
    let finishList;
    const existingGet = CRM_API.get.getMockImplementation();
    CRM_API.get.mockImplementation((path, options) =>
      path === '/leads'
        ? new Promise((resolve) => {
            finishList = resolve;
          })
        : existingGet(path, options),
    );
    const user = userEvent.setup();
    mount('/dashboard/leads?view=7');
    await waitFor(() => expect(finishList).toBeTypeOf('function'));
    expect(screen.queryByRole('button', { name: 'Delete saved view' })).toBeNull();
    expect(new URL('http://test' + location()).searchParams.get('listState')).toBe('1');
    finishList({
      data: { content: records, number: 0, size: 20, totalElements: 2, totalPages: 1 },
    });
    await user.click(await screen.findByRole('button', { name: 'Delete saved view' }));
    expect(await screen.findByRole('dialog', { name: 'Delete saved view' })).toBeTruthy();
  });

  it('reports unavailable saved views and applies no unfiltered fallback request', async () => {
    const user = userEvent.setup();
    mount('/dashboard/leads?view=unknown');
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('saved view is unavailable'),
    );
    expect(listCalls()).toHaveLength(0);
    await user.selectOptions(screen.getByRole('combobox', { name: 'Saved views' }), '');
    await screen.findByRole('link', { name: 'Asha' });
    expect(listCalls()).toHaveLength(1);
  });

  it('cancels sort changes without changing the active list query', async () => {
    const user = userEvent.setup();
    mount();
    await screen.findByRole('link', { name: 'Asha' });
    await user.click(screen.getByRole('button', { name: 'Sort', exact: true }));
    const dialog = await screen.findByRole('dialog', { name: 'Sort records' });
    await user.selectOptions(within(dialog).getByLabelText('Sort field'), 'firstName');
    await user.selectOptions(within(dialog).getByLabelText('Sort direction'), 'asc');
    await user.click(within(dialog).getByRole('button', { name: 'Cancel' }));
    expect(lastList().sort).toBe('createdAt,desc');
    expect(listCalls()).toHaveLength(1);
    await user.click(screen.getByRole('button', { name: 'Sort', exact: true }));
    expect(
      within(screen.getByRole('dialog', { name: 'Sort records' })).getByLabelText('Sort field')
        .value,
    ).toBe('createdAt');
  });

  it('bulk-deletes the checked list row after returning from another record detail', async () => {
    const user = userEvent.setup();
    mount();
    await user.click(await screen.findByRole('link', { name: 'Asha' }));
    await screen.findByText('Record information');
    await user.click(screen.getByRole('link', { name: 'All Leads' }));
    await user.click(await screen.findByRole('checkbox', { name: 'Select Maya Shah' }));
    await user.click(screen.getByRole('button', { name: 'Delete selected' }));
    await user.click(
      within(await screen.findByRole('dialog', { name: 'Delete records' })).getByRole('button', {
        name: 'Delete 1 record(s)',
      }),
    );
    await waitFor(() => expect(CRM_API.delete).toHaveBeenCalledWith('/leads/2'));
    expect(CRM_API.delete).not.toHaveBeenCalledWith('/leads/1');
  });

  it('keeps a pending search when opening a record before the search debounce fires', async () => {
    const user = userEvent.setup();
    mount();
    await screen.findByRole('link', { name: 'Asha' });
    await user.type(screen.getByRole('textbox', { name: 'Search leads' }), 'Studio');
    await user.click(screen.getByRole('link', { name: 'Asha' }));
    await screen.findByText('Record information');
    expect(new URL('http://test' + location()).searchParams.get('search')).toBe('Studio');
    await user.click(screen.getByRole('link', { name: 'All Leads' }));
    await waitFor(() => expect(lastList().search).toBe('Studio'));
    expect(screen.getByRole('textbox', { name: 'Search leads' }).value).toBe('Studio');
  });

  it('preserves unsaved form input and chosen columns across equivalent metadata refreshes', async () => {
    const user = userEvent.setup();
    const app = mount('/dashboard/leads/create?columns=email,firstName&size=20');
    await user.type(await screen.findByLabelText(/First name/), 'Unsaved');
    await user.type(screen.getByLabelText(/Last name/), 'Draft');
    const next = workspace();
    next.modules = [{ ...module, fields: fields.map((field) => ({ ...field })) }];
    useWorkspace.mockReturnValue(next);
    app.rerender(<App path="/dashboard/leads/create?columns=email,firstName&size=20" />);
    await waitFor(() => expect(screen.getByLabelText(/First name/).value).toBe('Unsaved'));
    expect(screen.getByLabelText(/Last name/).value).toBe('Draft');
    await user.click(screen.getByRole('link', { name: 'Cancel', exact: true }));
    await user.click(
      within(await screen.findByRole('dialog', { name: 'Discard unsaved changes?' })).getByRole(
        'button',
        { name: 'Discard changes' },
      ),
    );
    await screen.findByRole('table');
    expect(
      screen
        .getAllByRole('columnheader')
        .slice(1, 3)
        .map((header) => header.textContent),
    ).toEqual([expect.stringContaining('Email'), expect.stringContaining('First name')]);
    expect(screen.getByRole('combobox', { name: 'Records per page' }).value).toBe('20');
  });

  it('blocks invalid URL filters and removes old record actions after a failed navigation', async () => {
    const user = userEvent.setup();
    const app = mount(
      '/dashboard/leads?filter=' +
        encodeURIComponent(
          JSON.stringify({ field: 'companyId', operator: 'EQ', value: 'other-org' }),
        ),
    );
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('unavailable'),
    );
    expect(listCalls()).toHaveLength(0);
    await user.click(screen.getByRole('button', { name: 'Reset list settings' }));
    await user.click(await screen.findByRole('link', { name: 'Asha' }));
    await screen.findByText('Record information');
    failRecordTwo = true;
    await user.click(screen.getByRole('link', { name: 'Open record two' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('unavailable'),
    );
    expect(screen.queryByRole('button', { name: 'Delete record' })).toBeNull();
    expect(screen.queryByRole('link', { name: 'Edit', exact: true })).toBeNull();
    expect(screen.queryByText('Record information')).toBeNull();
    app.unmount();
  });

  it('uses the submitted Save and New intent once and resets defaults for a second normal create', async () => {
    const user = userEvent.setup();
    mount('/dashboard/leads/create');
    await user.type(await screen.findByLabelText(/First name/), 'First');
    await user.type(screen.getByLabelText(/Last name/), 'Record');
    await user.click(screen.getByRole('button', { name: 'Save and New' }));
    await waitFor(() => expect(CRM_API.post).toHaveBeenCalledTimes(1));
    await waitFor(() => expect(screen.getByLabelText(/First name/).value).toBe(''));
    expect(location().split('?')[0]).toBe('/dashboard/leads/create');
    expect(screen.getByLabelText(/Status/).value).toBe('NEW');
    expect(screen.queryByRole('dialog', { name: 'Discard unsaved changes?' })).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Save and New' }));
    expect(CRM_API.post).toHaveBeenCalledTimes(1);
    await user.type(screen.getByLabelText(/First name/), 'Second');
    await user.type(screen.getByLabelText(/Last name/), 'Record');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    await waitFor(() => expect(CRM_API.post).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(location().split('?')[0]).toBe('/dashboard/leads/12'));
    expect(CRM_API.post.mock.calls.map(([, payload]) => payload.firstName)).toEqual([
      'First',
      'Second',
    ]);
    expect(screen.queryByRole('dialog', { name: 'Discard unsaved changes?' })).toBeNull();
  });

  it('does not warn for a pristine create form or when changed values are reverted', async () => {
    const user = userEvent.setup();
    mount('/dashboard/leads/create?size=20');
    const firstName = await screen.findByLabelText(/First name/);
    await user.type(firstName, 'Temporary');
    await user.clear(firstName);
    await user.click(screen.getByRole('link', { name: 'Cancel', exact: true }));
    await screen.findByRole('table');
    expect(screen.queryByRole('dialog', { name: 'Discard unsaved changes?' })).toBeNull();
    expect(new URL('http://test' + location()).searchParams.get('size')).toBe('20');
  });

  it('retains a validation-failed draft on Keep editing and follows All records only after Discard', async () => {
    const user = userEvent.setup();
    mount('/dashboard/leads/create?size=20&search=Studio');
    await user.type(await screen.findByLabelText(/First name/), 'Unsaved');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    expect(CRM_API.post).not.toHaveBeenCalled();
    await user.click(screen.getByRole('link', { name: 'Cancel', exact: true }));
    let dialog = await screen.findByRole('dialog', { name: 'Discard unsaved changes?' });
    expect(location().split('?')[0]).toBe('/dashboard/leads/create');
    await user.click(within(dialog).getByRole('button', { name: 'Keep editing' }));
    expect(screen.getByLabelText(/First name/).value).toBe('Unsaved');
    await user.click(screen.getByRole('link', { name: 'All Leads' }));
    dialog = await screen.findByRole('dialog', { name: 'Discard unsaved changes?' });
    await user.click(within(dialog).getByRole('button', { name: 'Discard changes' }));
    await screen.findByRole('table');
    expect(location().split('?')[0]).toBe('/dashboard/leads');
    expect(lastList()).toEqual(expect.objectContaining({ size: 20, search: 'Studio' }));
    expect(CRM_API.post).not.toHaveBeenCalled();
  });

  it('protects dirty edit forms from CRM links outside the form and follows the exact confirmed destination', async () => {
    const user = userEvent.setup();
    mount('/dashboard/leads/1/edit?size=20');
    const input = await screen.findByLabelText(/First name/);
    await user.clear(input);
    await user.type(input, 'Edited Asha');
    await user.click(screen.getByRole('link', { name: 'Open record two' }));
    let dialog = await screen.findByRole('dialog', { name: 'Discard unsaved changes?' });
    await user.click(within(dialog).getByRole('button', { name: 'Keep editing' }));
    expect(screen.getByLabelText(/First name/).value).toBe('Edited Asha');
    expect(location().split('?')[0]).toBe('/dashboard/leads/1/edit');
    await user.click(screen.getByRole('link', { name: 'Open record two' }));
    dialog = await screen.findByRole('dialog', { name: 'Discard unsaved changes?' });
    await user.click(within(dialog).getByRole('button', { name: 'Discard changes' }));
    await screen.findByText('Record information');
    expect(location()).toBe('/dashboard/leads/2');
    expect(CRM_API.put).not.toHaveBeenCalled();
  });

  it('retains the warning after a failed save and clears it after a successful save', async () => {
    CRM_API.post.mockRejectedValueOnce(new Error('The record could not be saved.'));
    const user = userEvent.setup();
    mount('/dashboard/leads/create');
    await user.type(await screen.findByLabelText(/First name/), 'Retry');
    await user.type(screen.getByLabelText(/Last name/), 'Record');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('could not be saved'),
    );
    await user.click(screen.getByRole('link', { name: 'Cancel', exact: true }));
    await user.click(
      within(await screen.findByRole('dialog', { name: 'Discard unsaved changes?' })).getByRole(
        'button',
        { name: 'Keep editing' },
      ),
    );
    expect(screen.getByLabelText(/First name/).value).toBe('Retry');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    await waitFor(() => expect(location().split('?')[0]).toBe('/dashboard/leads/12'));
    expect(screen.queryByRole('dialog', { name: 'Discard unsaved changes?' })).toBeNull();
  });
});
