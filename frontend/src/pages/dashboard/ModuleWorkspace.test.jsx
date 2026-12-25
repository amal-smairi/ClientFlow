import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import ModuleWorkspace from './ModuleWorkspace';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API, convertLead, getAllUsers } from '../../services/api';

vi.mock('../../context/WorkspaceContext', () => ({ useWorkspace: vi.fn() }));
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  convertLead: vi.fn(),
  getAllUsers: vi.fn().mockResolvedValue([]),
  apiError: (error) =>
    error.response?.status === 403
      ? 'You do not have permission to perform this action.'
      : error.message || 'Request failed.',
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
];
const modules = [
  {
    key: 'leads',
    label: 'Leads',
    apiPath: '/api/v1/leads',
    permission: 'CUSTOMERS',
    fields,
    capabilities: { create: true, update: true, delete: true },
  },
  {
    key: 'contacts',
    label: 'Contacts',
    apiPath: '/api/v1/contacts',
    fields,
    permission: 'CUSTOMERS',
  },
  {
    key: 'accounts',
    label: 'Accounts',
    apiPath: '/api/v1/accounts',
    fields: [{ key: 'name', label: 'Name', type: 'text' }],
  },
];
const lead = {
  id: 1,
  firstName: 'Asha',
  lastName: 'Rao',
  email: 'asha@example.test',
  company: 'Studio',
  status: 'QUALIFIED',
};
function mount(path) {
  return render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <Routes>
        <Route path="/dashboard/:module" element={<ModuleWorkspace />} />
        <Route path="/dashboard/:module/:recordId" element={<ModuleWorkspace />} />
      </Routes>
    </MemoryRouter>,
  );
}
beforeEach(() => {
  vi.clearAllMocks();
  getAllUsers.mockResolvedValue([]);
  useWorkspace.mockReturnValue({
    modules,
    user: { id: 1, companyId: '1', roles: ['ROLE_ADMIN'], permissions: [] },
    organization: { currency: 'INR' },
    loading: false,
    loadWorkspace: vi.fn(),
  });
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.endsWith('/shares')
      ? []
      : path.endsWith('/access')
        ? { canWrite: true, canDelete: true }
        : path === '/leads/1'
          ? lead
          : path === '/contacts/9'
            ? { ...lead, id: 9 }
            : path.startsWith('/platform/')
              ? []
              : { content: [lead], totalElements: 1, totalPages: 1, number: 0, size: 30 },
  }));
  CRM_API.post.mockResolvedValue({ data: { ...lead, id: 9 } });
  CRM_API.put.mockResolvedValue({ data: lead });
});
describe('Shared record workspace', () => {
  it('opens canonical record links and searches through the paginated API', async () => {
    const user = userEvent.setup();
    mount('/dashboard/leads');
    const record = await screen.findByRole('link', { name: 'Asha' });
    expect(record.getAttribute('href')).toBe('/dashboard/leads/1');
    await user.type(screen.getByRole('textbox', { name: 'Search leads' }), 'Asha');
    await waitFor(() =>
      expect(CRM_API.get).toHaveBeenCalledWith(
        '/leads',
        expect.objectContaining({
          params: expect.objectContaining({ search: 'Asha', page: 0, size: 30 }),
        }),
      ),
    );
  });
  it('saves a complete record and opens the saved canonical record', async () => {
    const user = userEvent.setup();
    mount('/dashboard/contacts/create');
    await user.type(await screen.findByLabelText(/First name/), 'Maya');
    await user.type(screen.getByLabelText(/Last name/), 'Shah');
    await user.selectOptions(screen.getByLabelText(/Status/), 'NEW');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith(
        '/contacts',
        expect.objectContaining({ firstName: 'Maya', lastName: 'Shah', status: 'NEW' }),
      ),
    );
    await waitFor(() => expect(CRM_API.get).toHaveBeenCalledWith('/contacts/9'));
  });
  it('keeps the conversion operation key when retrying a failed conversion', async () => {
    convertLead
      .mockResolvedValueOnce({ status: 'FAILED', error: 'The deal service is unavailable.' })
      .mockResolvedValueOnce({ status: 'COMPLETE', accountId: 10, contactId: 11 });
    const user = userEvent.setup();
    mount('/dashboard/leads/1');
    await user.click(await screen.findByRole('button', { name: 'Convert', exact: true }));
    const dialog = await screen.findByRole('dialog', { name: 'Convert lead' });
    await user.click(within(dialog).getByRole('button', { name: 'Convert lead' }));
    expect(await within(dialog).findByRole('alert')).toHaveProperty(
      'textContent',
      'The deal service is unavailable.',
    );
    await user.click(within(dialog).getByRole('button', { name: 'Convert lead' }));
    await waitFor(() => expect(convertLead).toHaveBeenCalledTimes(2));
    expect(convertLead.mock.calls[0][2]).toBe(convertLead.mock.calls[1][2]);
    expect(convertLead.mock.calls[1][1]).toEqual({
      accountId: null,
      contactId: null,
      createDeal: false,
      deal: null,
    });
    expect(await screen.findByText(/Lead converted successfully/)).toBeTruthy();
  });
  it('shows an authorization failure as an error rather than an empty list', async () => {
    CRM_API.get.mockRejectedValue({ response: { status: 403 } });
    mount('/dashboard/leads');
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      expect.stringContaining('You do not have permission'),
    );
    expect(screen.queryByText('No leads found')).toBeNull();
  });
  it('resolves published account and user field types without requiring duplicate reference metadata', async () => {
    const user = userEvent.setup();
    const custom = {
      key: 'x-projects',
      label: 'Projects',
      apiPath: '/api/v1/platform/records/x-projects',
      permission: 'CUSTOMERS',
      fields: [
        { key: 'name', label: 'Name', type: 'text', required: true },
        { key: 'client', label: 'Client account', type: 'account', required: true },
        { key: 'coordinator', label: 'Coordinator', type: 'user', required: true },
      ],
    };
    useWorkspace.mockReturnValue({
      modules: [...modules, custom],
      user: { id: 1, companyId: '1', roles: ['ROLE_SALES'], permissions: ['WRITE_CUSTOMERS'] },
      organization: { currency: 'INR' },
      loading: false,
    });
    getAllUsers.mockResolvedValue([{ id: 3, fullName: 'Maya Shah' }]);
    mount('/dashboard/x-projects/create');
    await user.type(await screen.findByLabelText(/Name/), 'Studio project');
    await screen.findByRole('option', { name: 'Asha Rao' });
    await user.selectOptions(screen.getByRole('combobox', { name: /Client account/ }), '1');
    await screen.findByRole('option', { name: 'Maya Shah' });
    expect(screen.getByLabelText(/Coordinator/).disabled).toBe(false);
    await user.selectOptions(screen.getByLabelText(/Coordinator/), '3');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/platform/records/x-projects', {
        name: 'Studio project',
        client: 1,
        coordinator: 3,
      }),
    );
  });
  it('submits exact price and quantity strings from a product-backed quote form', async () => {
    const user = userEvent.setup();
    const quote = {
      key: 'quotes',
      label: 'Quotes',
      apiPath: '/api/v1/platform/records/quotes',
      permission: 'QUOTES',
      fields: [
        { key: 'title', label: 'Title', type: 'text', required: true },
        { key: 'currency', label: 'Currency', type: 'select', options: ['INR'], required: true },
        { key: 'lineItems', label: 'Lines', type: 'json', required: true },
      ],
    };
    const product = {
      key: 'products',
      label: 'Products',
      apiPath: '/api/v1/platform/records/products',
      fields: [],
    };
    useWorkspace.mockReturnValue({
      modules: [quote, product],
      user: { id: 1, roles: ['ROLE_ADMIN'] },
      organization: { currency: 'INR' },
      loading: false,
    });
    CRM_API.get.mockImplementation(async (path) => ({
      data: path.endsWith('/products')
        ? {
            content: [
              { id: 6, name: 'Studio product', unitPrice: '9007199254740993.12', taxPercent: '0' },
            ],
          }
        : path.endsWith('/quotes/9')
          ? { id: 9, title: 'Precision quote', lineItems: [], currency: 'INR' }
          : path.endsWith('/access')
            ? { canWrite: true, canDelete: true }
            : [],
    }));
    mount('/dashboard/quotes/create');
    await user.type(await screen.findByLabelText(/Title/), 'Precision quote');
    await user.click(screen.getByRole('button', { name: 'Add line item' }));
    await screen.findByRole('option', { name: 'Studio product' });
    await user.selectOptions(screen.getByLabelText('Product row 1'), '6');
    await user.clear(screen.getByLabelText('Quantity row 1'));
    await user.type(screen.getByLabelText('Quantity row 1'), '1.0001');
    expect(screen.getByLabelText('List price row 1').value).toBe('9007199254740993.12');
    await user.click(screen.getByRole('button', { name: 'Save record' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith(
        '/platform/records/quotes',
        expect.objectContaining({
          title: 'Precision quote',
          currency: 'INR',
          lineItems: [
            {
              productId: 6,
              description: 'Studio product',
              quantity: '1.0001',
              listPrice: '9007199254740993.12',
              discountPercent: '0',
              taxPercent: '0',
            },
          ],
        }),
      ),
    );
  });
});
