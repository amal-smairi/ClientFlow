import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import Topbar from './Topbar';
import { CRM_API, getNotifications, getUnreadCount } from '../services/api';
const { workspace } = vi.hoisted(() => ({
  workspace: {
    user: { id: 1, fullName: 'Asha Rao', roles: ['ROLE_SALES'], permissions: ['READ_CUSTOMERS'] },
    modules: [
      { key: 'accounts', label: 'Accounts', apiPath: '/api/v1/accounts', permission: 'CUSTOMERS' },
      {
        key: 'x-projects',
        label: 'Projects',
        apiPath: '/api/v1/platform/records/x-projects',
        permission: 'CUSTOMERS',
      },
    ],
  },
}));
vi.mock('../context/WorkspaceContext', () => ({ useWorkspace: () => workspace }));
vi.mock('../context/ThemeContext', () => ({
  useTheme: () => ({ theme: 'light', toggleTheme: vi.fn() }),
}));
vi.mock('../services/api', () => ({
  CRM_API: { get: vi.fn() },
  getUnreadCount: vi.fn(),
  getNotifications: vi.fn(),
  markAsRead: vi.fn(),
  markAllAsRead: vi.fn(),
  logout: vi.fn(),
  apiError: (error) => error.message,
}));
beforeEach(() => {
  vi.clearAllMocks();
  getUnreadCount.mockResolvedValue({ unreadCount: 0 });
  getNotifications.mockResolvedValue([]);
  CRM_API.get.mockImplementation(async (path) => ({
    data: {
      content: [
        {
          id: path === '/accounts' ? 1 : 2,
          name: path === '/accounts' ? 'Studio account' : 'Studio project',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    },
  }));
});
function mount() {
  render(
    <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <Topbar toggleSidebar={vi.fn()} />
    </MemoryRouter>,
  );
}
describe('Workspace header actions', () => {
  it('searches every visible canonical module and links to the correct record', async () => {
    const user = userEvent.setup();
    mount();
    await user.type(screen.getByLabelText('Search CRM records'), 'Studio');
    const results = await screen.findByRole('region', { name: 'Search results' });
    const project = await within(results).findByRole('link', { name: /Studio project/ });
    expect(project.getAttribute('href')).toBe('/dashboard/x-projects/2');
    expect(CRM_API.get).toHaveBeenCalledWith(
      '/accounts',
      expect.objectContaining({ params: { page: 0, size: 5, search: 'Studio' } }),
    );
    expect(CRM_API.get).toHaveBeenCalledWith(
      '/platform/records/x-projects',
      expect.objectContaining({ params: { page: 0, size: 5, search: 'Studio' } }),
    );
    await user.click(project);
    await waitFor(() =>
      expect(screen.queryByRole('region', { name: 'Search results' })).toBeNull(),
    );
  });
  it('shows failed notifications honestly and hides unauthorized quick creation', async () => {
    getNotifications.mockRejectedValue(new Error('Notification service unavailable.'));
    const user = userEvent.setup();
    mount();
    await user.click(screen.getByRole('button', { name: 'Notifications' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      'Notification service unavailable.',
    );
    expect(screen.queryByText('You’re all caught up.')).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Quick create' }));
    expect(await screen.findByText('Module setup is unavailable.')).toBeTruthy();
    expect(screen.queryByRole('menuitem', { name: 'Accounts' })).toBeNull();
  });
});
