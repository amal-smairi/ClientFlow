import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import DeveloperHubPage from './DeveloperHubPage';
import { CRM_API } from '../../services/api';
vi.mock('../../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  apiError: (error) => error.message,
}));
vi.mock('../../context/WorkspaceContext', () => ({
  useWorkspace: () => ({ organization: { timeZone: 'Asia/Kolkata' }, modules: [{ key: 'leads' }] }),
}));
let admin;
beforeEach(() => {
  vi.clearAllMocks();
  admin = true;
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.endsWith('/variables')
      ? [
          {
            id: 4,
            name: 'DELIVERY_KEY',
            description: 'Delivery credential',
            secret: true,
            configured: true,
            rowVersion: 7,
          },
        ]
      : path.endsWith('/queries')
        ? []
        : {
            canManage: admin,
            mcp: {
              enabled: false,
              mutationsEnabled: false,
              protocolVersion: '2026-07-28',
              supportedVersions: ['2026-07-28'],
              transport: 'STREAMABLE_HTTP_JSON',
              auth: 'CRM_BEARER',
              endpoint: '/api/v1/platform/developer/mcp',
              rowVersion: 2,
            },
            capabilities: { secretStorageConfigured: true },
            tools: [],
            modules: ['leads'],
          },
  }));
  CRM_API.put.mockResolvedValue({ data: {} });
  CRM_API.post.mockResolvedValue({
    data: {
      content: [{ id: 9, firstName: 'Asha', lastName: 'Rao', status: 'NEW' }],
      number: 0,
      size: 25,
      totalElements: 1,
      totalPages: 1,
    },
  });
});
function openPage() {
  render(
    <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <DeveloperHubPage />
    </MemoryRouter>,
  );
}
describe('Scoped developer administration', () => {
  it('preserves a configured secret without requesting or submitting its existing value', async () => {
    const user = userEvent.setup();
    openPage();
    await user.click(await screen.findByRole('tab', { name: 'Variables' }));
    expect(await screen.findByText('Configured · value hidden')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Edit' }));
    const dialog = await screen.findByRole('dialog', { name: 'Edit variable' });
    expect(within(dialog).getByLabelText('Replacement value (optional)').value).toBe('');
    await user.click(within(dialog).getByRole('button', { name: 'Save configuration' }));
    await waitFor(() =>
      expect(CRM_API.put).toHaveBeenCalledWith('/platform/developer/variables/4', {
        name: 'DELIVERY_KEY',
        description: 'Delivery credential',
        secret: true,
        rowVersion: 7,
      }),
    );
  });
  it('allows a nonadministrator query while excluding administration-only calls', async () => {
    admin = false;
    const user = userEvent.setup();
    openPage();
    await user.click(await screen.findByRole('tab', { name: 'Queries' }));
    await user.click(await screen.findByRole('button', { name: 'Run query' }));
    expect(await screen.findByRole('cell', { name: 'Asha' })).toBeTruthy();
    expect(CRM_API.post).toHaveBeenCalledWith(
      '/platform/developer/query',
      expect.objectContaining({
        module: 'leads',
        fields: ['id', 'firstName', 'lastName', 'status'],
        size: 25,
      }),
    );
    expect(CRM_API.get.mock.calls.some(([path]) => /\/(variables|queries|usage)$/.test(path))).toBe(
      false,
    );
    expect(screen.queryByRole('tab', { name: 'Variables' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Save connection settings' })).toBeNull();
  });
});
