import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import Sidebar from './Sidebar';
const { workspace } = vi.hoisted(() => ({
  workspace: {
    user: { id: 1, companyId: 'test', companyName: 'Sample Company', roles: ['ROLE_ADMIN'] },
    modules: [],
  },
}));
vi.mock('../context/WorkspaceContext', () => ({ useWorkspace: () => workspace }));
beforeEach(() => {
  const values = new Map();
  Object.defineProperty(window, 'localStorage', {
    configurable: true,
    value: {
      getItem: (key) => values.get(key) ?? null,
      setItem: (key, value) => values.set(key, String(value)),
    },
  });
  workspace.user.roles = ['ROLE_ADMIN'];
  workspace.modules = [];
});
describe('Mobile navigation', () => {
  it('filters the modules and closes the drawer after navigation', async () => {
    const onClose = vi.fn();
    const user = userEvent.setup();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <Sidebar open onClose={onClose} />
      </MemoryRouter>,
    );
    const dialog = await screen.findByRole('dialog', { name: 'CRM navigation' });
    await user.type(within(dialog).getByRole('textbox', { name: 'Search modules' }), 'Cases');
    expect(within(dialog).queryByRole('link', { name: 'Leads', exact: true })).toBeNull();
    await user.click(within(dialog).getByRole('link', { name: 'Cases', exact: true }));
    expect(onClose).toHaveBeenCalledOnce();
  });
  it('shares collapsed groups across the desktop and mobile navigation and remembers them', async () => {
    const user = userEvent.setup();
    const mount = () =>
      render(
        <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
          <Sidebar open onClose={vi.fn()} />
        </MemoryRouter>,
      );
    const first = mount();
    const dialog = await screen.findByRole('dialog', { name: 'CRM navigation' });
    await user.click(within(dialog).getByRole('button', { name: 'Sales', exact: true }));
    expect(within(dialog).queryByRole('link', { name: 'Leads', exact: true })).toBeNull();
    first.unmount();
    mount();
    const reopened = await screen.findByRole('dialog', { name: 'CRM navigation' });
    expect(within(reopened).queryByRole('link', { name: 'Leads', exact: true })).toBeNull();
    await user.type(within(reopened).getByRole('textbox', { name: 'Search modules' }), 'Leads');
    expect(within(reopened).getByRole('link', { name: 'Leads', exact: true })).toBeTruthy();
  });
  it('shows only permitted modules to an ordinary user and links MCP to its real workspace', async () => {
    workspace.user.roles = ['ROLE_SUPPORT'];
    workspace.modules = [{ key: 'cases', label: 'Cases' }];
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <Sidebar open onClose={vi.fn()} />
      </MemoryRouter>,
    );
    const dialog = await screen.findByRole('dialog', { name: 'CRM navigation' });
    expect(within(dialog).queryByRole('link', { name: 'Leads', exact: true })).toBeNull();
    expect(within(dialog).getByRole('link', { name: 'Cases', exact: true })).toBeTruthy();
    expect(
      within(dialog).getByRole('link', { name: 'MCP', exact: true }).getAttribute('href'),
    ).toBe('/dashboard/mcp');
  });
});
