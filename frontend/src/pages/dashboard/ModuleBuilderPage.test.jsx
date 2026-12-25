import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import ModuleBuilderPage from './ModuleBuilderPage';
import { CRM_API } from '../../services/api';
const { refreshMetadata } = vi.hoisted(() => ({ refreshMetadata: vi.fn() }));
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
  apiError: (error) => error.response?.data?.message || error.message,
}));
vi.mock('../../context/WorkspaceContext', () => ({
  useWorkspace: () => ({
    modules: [{ key: 'leads', label: 'Leads', group: 'Sales', permission: 'CUSTOMERS' }],
    refreshMetadata,
  }),
}));
const definition = {
  key: 'x-projects',
  label: 'Projects',
  group: 'Custom',
  permission: 'CUSTOMERS',
  fields: [{ key: 'name', label: 'Name', type: 'text', required: true }],
};
beforeEach(() => {
  vi.clearAllMocks();
  CRM_API.get.mockResolvedValue({ data: { content: [], totalElements: 0, totalPages: 1 } });
  CRM_API.post.mockResolvedValue({ data: {} });
  CRM_API.put.mockResolvedValue({ data: {} });
});
function openPage() {
  return render(
    <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <ModuleBuilderPage />
    </MemoryRouter>,
  );
}
describe('Versioned module definitions', () => {
  it('saves valid multiline options and publishes the returned draft version', async () => {
    const user = userEvent.setup();
    openPage();
    await screen.findByText('Give your work its own space.');
    await user.click(screen.getByRole('button', { name: 'Create module definition' }));
    const dialog = await screen.findByRole('dialog', { name: 'Create module definition' });
    await user.clear(within(dialog).getByLabelText('Module key *'));
    await user.type(within(dialog).getByLabelText('Module key *'), 'x-projects');
    await user.click(within(dialog).getByRole('button', { name: 'Add field' }));
    await user.selectOptions(within(dialog).getByLabelText('Field 2 type'), 'select');
    await user.type(within(dialog).getByLabelText('Options for New field'), 'Open\nClosed');
    CRM_API.get.mockResolvedValue({
      data: {
        content: [
          {
            key: 'x-projects',
            label: 'Projects',
            definition,
            version: 4,
            status: 'DRAFT',
            runtimeStatus: 'INACTIVE',
          },
        ],
        totalElements: 1,
        totalPages: 1,
      },
    });
    await user.click(within(dialog).getByRole('button', { name: 'Save draft' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/platform/metadata/modules', {
        definition: expect.objectContaining({
          key: 'x-projects',
          fields: [
            expect.objectContaining({ key: 'name', required: true }),
            expect.objectContaining({ key: 'field2', type: 'select', options: ['Open', 'Closed'] }),
          ],
        }),
      }),
    );
    await user.click(await screen.findByRole('button', { name: 'Publish' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/platform/metadata/modules/x-projects/publish', {
        version: 4,
      }),
    );
    await waitFor(() => expect(refreshMetadata).toHaveBeenCalledOnce());
  });
  it('keeps the draft open on a stale-version failure without pretending it saved', async () => {
    CRM_API.get.mockResolvedValue({
      data: {
        content: [
          {
            key: 'x-projects',
            label: 'Projects',
            definition,
            publishedDefinition: definition,
            version: 3,
            status: 'PUBLISHED',
            runtimeStatus: 'IMPLEMENTED',
          },
        ],
        totalElements: 1,
        totalPages: 1,
      },
    });
    CRM_API.put.mockRejectedValue({
      response: { data: { message: 'The draft changed. Reload before saving.' } },
    });
    const user = userEvent.setup();
    openPage();
    await user.click(await screen.findByRole('button', { name: 'Edit draft' }));
    const dialog = await screen.findByRole('dialog', { name: 'Edit module draft' });
    expect(within(dialog).getByLabelText('Field 1 key').readOnly).toBe(true);
    expect(within(dialog).getByLabelText('Field 1 type').disabled).toBe(true);
    await user.click(within(dialog).getByRole('button', { name: 'Save draft' }));
    expect(await within(dialog).findByRole('alert')).toHaveProperty(
      'textContent',
      'The draft changed. Reload before saving.',
    );
    expect(CRM_API.put).toHaveBeenCalledWith(
      '/platform/metadata/modules/x-projects',
      expect.objectContaining({ version: 3 }),
    );
    expect(refreshMetadata).not.toHaveBeenCalled();
  });
});
