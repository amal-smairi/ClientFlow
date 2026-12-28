import { useMemo, useState } from 'react';
import { NavLink } from 'react-router-dom';
import {
  Home,
  ListTodo,
  BarChart3,
  FileText,
  Bot,
  Sparkles,
  Plug,
  ChevronDown,
  ChevronRight,
  Search,
  Settings,
  Users,
  X,
  HelpCircle,
  Workflow,
  Bell,
  LayoutGrid,
  Code2,
  PanelLeftClose,
} from 'lucide-react';
import { Dialog, DialogPanel, DialogTitle } from '@headlessui/react';
import { useWorkspace } from '../context/WorkspaceContext';
import { canManage } from '../lib/crm';

const groups = [
  {
    label: 'Communication',
    modules: [
      ['emails', 'Email'],
      ['templates', 'Email Templates'],
    ],
  },
  {
    label: 'Sales',
    modules: [
      ['leads', 'Leads'],
      ['contacts', 'Contacts'],
      ['accounts', 'Accounts'],
      ['deals', 'Deals'],
      ['forecasts', 'Forecasts'],
      ['documents', 'Documents'],
      ['campaigns', 'Campaigns'],
    ],
  },
  {
    label: 'Activities',
    modules: [
      ['tasks', 'Tasks'],
      ['meetings', 'Meetings'],
      ['calls', 'Calls'],
      ['calendar', 'Calendar'],
    ],
  },
  {
    label: 'Inventory',
    modules: [
      ['products', 'Products'],
      ['price-books', 'Price Books'],
      ['quotes', 'Quotes'],
      ['sales-orders', 'Sales Orders'],
      ['purchase-orders', 'Purchase Orders'],
      ['invoices', 'Invoices'],
      ['vendors', 'Vendors'],
    ],
  },
  {
    label: 'Support',
    modules: [
      ['cases', 'Cases'],
      ['solutions', 'Solutions'],
      ['services', 'Services'],
      ['appointments', 'Appointments'],
    ],
  },
];
const primary = [
  ['', 'Home', Home],
  ['workqueue', 'Workqueue', ListTodo],
  ['reports', 'Reports', FileText],
  ['analytics', 'Analytics', BarChart3],
  ['intelligence', 'Intelligence', Sparkles],
  ['agents', 'Agents', Bot],
  ['vibe', 'Vibe', Sparkles],
  ['mcp', 'MCP', Code2],
];
function SidebarContent({ onNavigate, onCollapse, closed, setClosed }) {
  const { user, modules, organization } = useWorkspace();
  const [query, setQuery] = useState('');
  const search = query.toLowerCase().trim();
  const extras = useMemo(
    () =>
      modules.filter(
        (module) => !groups.some((group) => group.modules.some(([key]) => key === module.key)),
      ),
    [modules],
  );
  const linkClass = ({ isActive }) => 'crm-nav-link' + (isActive ? ' crm-nav-active' : '');
  const available = (key) =>
    canManage(user) ||
    modules.some((module) => module.key === key) ||
    (key === 'forecasts' && modules.some((module) => module.key === 'deals')) ||
    (key === 'calendar' &&
      modules.some((module) => ['tasks', 'meetings', 'calls'].includes(module.key)));
  return (
    <>
      <div className="crm-sidebar-brand">
        <NavLink
          to="/dashboard"
          onClick={onNavigate}
          className="font-medium tracking-tight text-inherit"
        >
          <span className="crm-brand-mark" aria-hidden="true">
            <Sparkles size={20} strokeWidth={2.6} />
          </span>
          <span>CRM</span>
        </NavLink>
        <span className="crm-badge ml-auto text-[10px]">Workspace</span>
        {onCollapse && (
          <button
            type="button"
            className="crm-icon-button hidden lg:inline-flex"
            aria-label="Hide menu"
            onClick={onCollapse}
          >
            <PanelLeftClose size={16} />
          </button>
        )}
      </div>
      <nav aria-label="Main navigation" className="crm-nav-scroll">
        <div className="crm-primary-nav">
          {primary.map(([key, label, Icon]) => (
            <NavLink
              key={key}
              to={'/dashboard' + (key ? '/' + key : '')}
              end={!key}
              className={linkClass}
              onClick={onNavigate}
            >
              <Icon size={17} />
              <span>{label}</span>
              {['agents', 'vibe'].includes(key) && (
                <span className="crm-muted ml-auto text-[10px]">Planned</span>
              )}
            </NavLink>
          ))}
        </div>
        <div className="crm-teamspace">
          <span className="truncate">
            {organization?.name || user?.companyName || 'CRM Teamspace'}
          </span>
        </div>
        <div className="crm-nav-search">
          <Search size={15} />
          <input
            aria-label="Search modules"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search modules"
          />
          {query && (
            <button type="button" onClick={() => setQuery('')} aria-label="Clear module search">
              <X size={14} />
            </button>
          )}
        </div>
        {[
          ...groups,
          ...(extras.length
            ? [
                {
                  label: 'More modules',
                  modules: extras.map((module) => [module.key, module.label]),
                },
              ]
            : []),
        ].map((group) => {
          const visible = group.modules.filter(
            ([key, label]) => label.toLowerCase().includes(search) && available(key),
          );
          if (!visible.length) return null;
          const expanded = Boolean(search) || !closed[group.label];
          return (
            <div key={group.label} className="crm-nav-group">
              <button
                type="button"
                className="crm-nav-group-title"
                aria-expanded={expanded}
                onClick={() =>
                  setClosed((previous) => ({ ...previous, [group.label]: !previous[group.label] }))
                }
              >
                {expanded ? <ChevronDown size={14} /> : <ChevronRight size={14} />}
                <span>{group.label}</span>
              </button>
              {expanded && (
                <div>
                  {visible.map(([key, label]) => (
                    <NavLink
                      key={key}
                      to={'/dashboard/' + key}
                      className={linkClass}
                      onClick={onNavigate}
                    >
                      <span className="crm-nav-dot" />
                      <span>{label}</span>
                    </NavLink>
                  ))}
                </div>
              )}
            </div>
          );
        })}
        {search &&
          ![
            ...groups.flatMap((group) =>
              group.modules.filter(([key]) => available(key)).map(([, label]) => label),
            ),
            ...extras.map((module) => module.label),
          ].some((label) => label.toLowerCase().includes(search)) && (
            <p className="crm-muted px-4 py-5 text-sm">No matching modules</p>
          )}
        <div className="crm-primary-nav crm-system-nav">
          <NavLink to="/dashboard/workflows" className={linkClass} onClick={onNavigate}>
            <Workflow size={17} />
            Automation
          </NavLink>
          <NavLink to="/dashboard/processes" className={linkClass} onClick={onNavigate}>
            <Workflow size={17} />
            Processes & approvals
          </NavLink>
          <NavLink to="/dashboard/integrations" className={linkClass} onClick={onNavigate}>
            <Plug size={17} />
            Integrations
          </NavLink>
          <NavLink to="/dashboard/notifications" className={linkClass} onClick={onNavigate}>
            <Bell size={17} />
            Notifications
          </NavLink>
          <NavLink to="/dashboard/imports" className={linkClass} onClick={onNavigate}>
            <FileText size={17} />
            Imports
          </NavLink>
          <NavLink to="/dashboard/developer" className={linkClass} onClick={onNavigate}>
            <Code2 size={17} />
            Developer Hub
          </NavLink>
          {canManage(user) && (
            <NavLink to="/dashboard/team" className={linkClass} onClick={onNavigate}>
              <Users size={17} />
              Users & roles
            </NavLink>
          )}
          {canManage(user) && (
            <NavLink to="/dashboard/recycle-bin" className={linkClass} onClick={onNavigate}>
              <LayoutGrid size={17} />
              Recycle bin
            </NavLink>
          )}
          <NavLink to="/dashboard/settings" className={linkClass} onClick={onNavigate}>
            <Settings size={17} />
            Setup
          </NavLink>
          <NavLink to="/dashboard/help" className={linkClass} onClick={onNavigate}>
            <HelpCircle size={17} />
            Help
          </NavLink>
        </div>
      </nav>
      <div className="crm-sidebar-footer">
        <span className="crm-muted text-xs">One workspace. Every relationship.</span>
      </div>
    </>
  );
}
export default function Sidebar({ open, onClose, hidden = false, onCollapse }) {
  const { user } = useWorkspace();
  const preferencesKey = 'crm.navigation-groups:' + user?.companyId + ':' + user?.id;
  const [closed, setClosedState] = useState(() => {
    try {
      const stored = JSON.parse(window.localStorage.getItem(preferencesKey) || '{}');
      return stored && typeof stored === 'object' && !Array.isArray(stored) ? stored : {};
    } catch {
      return {};
    }
  });
  const setClosed = (update) => {
    setClosedState((previous) => {
      const next = typeof update === 'function' ? update(previous) : update;
      try {
        window.localStorage.setItem(preferencesKey, JSON.stringify(next));
      } catch {
        /* Navigation remains usable without preference storage. */
      }
      return next;
    });
  };
  return (
    <>
      {!hidden && (
        <aside className="crm-sidebar hidden lg:flex">
          <SidebarContent onCollapse={onCollapse} closed={closed} setClosed={setClosed} />
        </aside>
      )}
      <Dialog open={open} onClose={onClose} className="fixed inset-0 z-[90] lg:hidden">
        <div className="fixed inset-0 bg-black/40" />
        <DialogPanel className="crm-sidebar crm-sidebar-mobile">
          <DialogTitle className="sr-only">CRM navigation</DialogTitle>
          <button
            type="button"
            className="crm-mobile-close crm-icon-button"
            aria-label="Close navigation"
            onClick={onClose}
          >
            <X size={20} />
          </button>
          <SidebarContent onNavigate={onClose} closed={closed} setClosed={setClosed} />
        </DialogPanel>
      </Dialog>
    </>
  );
}
