import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import {
  Menu as HeadlessMenu,
  MenuButton,
  MenuItems,
  MenuItem,
  Popover,
  PopoverButton,
  PopoverPanel,
} from '@headlessui/react';
import {
  Bell,
  Search,
  Menu,
  Plus,
  User,
  Settings,
  LogOut,
  Moon,
  Sun,
  ChevronDown,
  Command,
  CheckCheck,
  Loader2,
} from 'lucide-react';
import {
  getUnreadCount,
  getNotifications,
  markAsRead,
  markAllAsRead,
  logout,
  CRM_API,
  apiError,
} from '../services/api';
import { useWorkspace } from '../context/WorkspaceContext';
import { useTheme } from '../context/ThemeContext';
import {
  canManage,
  canWriteModule,
  modulePath,
  normalizePage,
  recordName,
  titleCase,
} from '../lib/crm';

const menuClass = 'crm-menu-item';
export default function TopBar({ toggleSidebar, sidebarHidden = false, showSidebar }) {
  const { user, modules, organization } = useWorkspace();
  const location = useLocation();
  const navigate = useNavigate();
  const { theme, toggleTheme } = useTheme();
  const [query, setQuery] = useState('');
  const [results, setResults] = useState([]);
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState('');
  const [notifications, setNotifications] = useState([]);
  const [count, setCount] = useState(0);
  const [notificationError, setNotificationError] = useState('');
  const [notificationsLoading, setNotificationsLoading] = useState(true);
  const searchRef = useRef(null);
  const currentKey = location.pathname.split('/')[2] || 'Home';
  const currentLabel =
    modules.find((module) => module.key === currentKey)?.label || titleCase(currentKey);
  useEffect(() => {
    const shortcut = (event) => {
      if ((event.metaKey || event.ctrlKey) && event.key === 'k') {
        event.preventDefault();
        searchRef.current?.focus();
      }
      if (event.key === 'Escape') setQuery('');
    };
    window.addEventListener('keydown', shortcut);
    return () => window.removeEventListener('keydown', shortcut);
  }, []);
  useEffect(() => {
    let active = true;
    if (query.trim().length < 2) {
      setResults([]);
      setSearchError('');
      setSearching(false);
      return;
    }
    setSearching(true);
    setResults([]);
    setSearchError('');
    const timer = setTimeout(async () => {
      const providers = modules.filter((module) => module.capabilities?.read !== false);
      const requests = await Promise.allSettled(
        providers.map((module) =>
          CRM_API.get(modulePath(module), { params: { page: 0, size: 5, search: query.trim() } }),
        ),
      );
      if (!active) return;
      setResults(
        requests.flatMap((result, index) =>
          result.status === 'fulfilled'
            ? normalizePage(result.value.data)
                .content.slice(0, 5)
                .map((record) => ({ ...record, module: providers[index].key }))
            : [],
        ),
      );
      if (requests.some((result) => result.status === 'rejected'))
        setSearchError('Some modules could not be searched. Results may be incomplete.');
      setSearching(false);
    }, 300);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [query, modules]);
  useEffect(() => {
    let active = true;
    const load = async () => {
      if (!user?.id) return;
      try {
        const [totals, records] = await Promise.all([
          getUnreadCount(user.id),
          getNotifications(user.id),
        ]);
        if (active) {
          setCount(totals.unreadCount || 0);
          setNotifications(records.slice(0, 8));
          setNotificationError('');
        }
      } catch (error) {
        if (active) setNotificationError(apiError(error));
      } finally {
        if (active) setNotificationsLoading(false);
      }
    };
    load();
    const interval = setInterval(load, 30000);
    return () => {
      active = false;
      clearInterval(interval);
    };
  }, [user?.id]);
  const notificationClick = async (notification) => {
    try {
      if (!notification.readAt) {
        await markAsRead(notification.id);
        setCount((value) => Math.max(0, value - 1));
        setNotifications((previous) =>
          previous.map((item) =>
            item.id === notification.id ? { ...item, readAt: new Date().toISOString() } : item,
          ),
        );
      }
      const module = {
        LEAD: 'leads',
        CUSTOMER: 'contacts',
        CONTACT: 'contacts',
        DEAL: 'deals',
        TICKET: 'cases',
      }[notification.referenceType];
      if (module && notification.referenceId)
        navigate('/dashboard/' + module + '/' + notification.referenceId);
    } catch (error) {
      setNotificationError(apiError(error));
    }
  };
  const markAll = async () => {
    try {
      await markAllAsRead(user.id);
      setCount(0);
      setNotifications((previous) =>
        previous.map((item) => ({ ...item, readAt: item.readAt || new Date().toISOString() })),
      );
    } catch (error) {
      setNotificationError(apiError(error));
    }
  };
  const quickModules = modules.filter(
    (module) =>
      canWriteModule(user, module) &&
      ['leads', 'contacts', 'accounts', 'deals', 'tasks', 'meetings', 'calls'].includes(module.key),
  );
  const quickLinks = [
    { label: 'Overview', to: '/dashboard', show: true },
    {
      label: 'Leads',
      to: '/dashboard/leads',
      show: canManage(user) || modules.some((module) => module.key === 'leads'),
    },
    {
      label: 'Pipeline',
      to: '/dashboard/pipelines',
      show: canManage(user) || modules.some((module) => module.key === 'deals'),
    },
    {
      label: 'Forecast',
      to: '/dashboard/forecasts',
      show: canManage(user) || modules.some((module) => module.key === 'deals'),
    },
    { label: 'Insights', to: '/dashboard/analytics', show: true },
  ].filter((item) => item.show);
  const isQuickLinkActive = (to) =>
    to === '/dashboard'
      ? location.pathname === '/dashboard' || location.pathname === '/dashboard/'
      : location.pathname === to || location.pathname.startsWith(to + '/');
  const signOut = () => {
    logout();
    navigate('/login');
  };
  return (
    <header className="crm-topbar">
      <div className="flex items-center gap-2 min-w-0">
        <button
          type="button"
          className="crm-icon-button lg:hidden"
          aria-label="Open navigation"
          onClick={toggleSidebar}
        >
          <Menu size={20} />
        </button>
        {sidebarHidden && (
          <button
            type="button"
            className="crm-icon-button hidden lg:inline-flex"
            aria-label="Show menu"
            onClick={showSidebar}
          >
            <Menu size={20} />
          </button>
        )}
        <span className="font-medium truncate">{currentLabel}</span>
      </div>
      <nav className="crm-topbar-nav" aria-label="Workspace shortcuts">
        {quickLinks.map((item) => (
          <Link
            key={item.to}
            to={item.to}
            className={'crm-topbar-link' + (isQuickLinkActive(item.to) ? ' is-active' : '')}
            aria-current={isQuickLinkActive(item.to) ? 'page' : undefined}
          >
            {item.label}
          </Link>
        ))}
      </nav>
      <div className="flex items-center gap-1 sm:gap-2">
        <div className="crm-global-search">
          <Search size={15} />
          <input
            ref={searchRef}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            aria-label="Search CRM records"
            placeholder="Search records"
            autoComplete="off"
            aria-expanded={query.length >= 2}
          />
          <span className="hidden xl:flex text-[10px] crm-muted">
            <Command size={10} />K
          </span>
          {query.trim().length >= 2 && (
            <div className="crm-search-panel" role="region" aria-label="Search results">
              {searching ? (
                <div className="flex items-center gap-2 p-4 crm-muted">
                  <Loader2 size={16} className="animate-spin" />
                  Searching…
                </div>
              ) : (
                <>
                  {searchError && (
                    <p className="p-3 text-xs crm-muted" role="status">
                      {searchError}
                    </p>
                  )}
                  {results.length ? (
                    results.map((result) => (
                      <Link
                        key={result.module + '-' + result.id}
                        to={'/dashboard/' + result.module + '/' + result.id}
                        onClick={() => setQuery('')}
                        className="crm-search-result"
                      >
                        <span>{recordName(result)}</span>
                        <span className="crm-muted text-xs">
                          {titleCase(result.module)} ·{' '}
                          {result.email || result.company || result.status || result.stage}
                        </span>
                      </Link>
                    ))
                  ) : (
                    <p className="p-5 crm-muted">No matching records.</p>
                  )}
                </>
              )}
            </div>
          )}
        </div>
        <HeadlessMenu>
          <MenuButton className="crm-icon-button" aria-label="Quick create" title="Quick create">
            <Plus size={19} />
          </MenuButton>
          <MenuItems anchor="bottom end" className="crm-dropdown z-[70]">
            <p className="crm-dropdown-label">Quick create</p>
            {quickModules.map((module) => (
              <MenuItem key={module.key}>
                <Link className={menuClass} to={'/dashboard/' + module.key + '/create'}>
                  <Plus size={15} /> {module.singularLabel || module.label}
                </Link>
              </MenuItem>
            ))}
            {!quickModules.length && (
              <p className="crm-dropdown-label">Module setup is unavailable.</p>
            )}
          </MenuItems>
        </HeadlessMenu>
        <Popover>
          <PopoverButton
            className="crm-icon-button relative"
            aria-label={'Notifications' + (count ? ' (' + count + ' unread)' : '')}
          >
            <Bell size={18} />
            {count > 0 && (
              <span className="crm-notification-count">{count > 99 ? '99+' : count}</span>
            )}
          </PopoverButton>
          <PopoverPanel anchor="bottom end" className="crm-dropdown crm-notification-panel z-[70]">
            <div
              className="flex justify-between items-center p-3 border-b"
              style={{ borderColor: 'var(--crm-border)' }}
            >
              <strong className="font-medium">Notifications</strong>
              <button
                type="button"
                className="crm-icon-button"
                aria-label="Mark all notifications read"
                onClick={markAll}
              >
                <CheckCheck size={17} />
              </button>
            </div>
            {notificationError && (
              <p className="px-4 py-3 text-sm" role="alert">
                {notificationError}
              </p>
            )}
            {notificationsLoading ? (
              <p className="p-6 crm-muted" role="status">
                Loading notifications…
              </p>
            ) : notifications.length ? (
              notifications.map((notification) => (
                <button
                  type="button"
                  className={
                    'crm-notification-row' +
                    (!notification.readAt ? ' crm-notification-unread' : '')
                  }
                  key={notification.id}
                  onClick={() => notificationClick(notification)}
                >
                  <span className="font-medium">{notification.title}</span>
                  <span className="crm-muted text-xs">{notification.message}</span>
                </button>
              ))
            ) : (
              !notificationError && <p className="p-6 crm-muted">You’re all caught up.</p>
            )}
            <Link className={menuClass} to="/dashboard/notifications">
              View all notifications
            </Link>
          </PopoverPanel>
        </Popover>
        <Link
          to="/dashboard/settings"
          className="crm-icon-button hidden sm:inline-flex"
          aria-label="CRM setup"
          title="CRM setup"
        >
          <Settings size={18} />
        </Link>
        <HeadlessMenu>
          <MenuButton className="crm-profile-button" aria-label="Your account">
            <span className="crm-avatar">
              {(user?.fullName || user?.username || 'U').slice(0, 2).toUpperCase()}
            </span>
            <ChevronDown size={13} className="hidden sm:block" />
          </MenuButton>
          <MenuItems anchor="bottom end" className="crm-dropdown z-[70]">
            <div className="px-4 py-3">
              <p className="font-medium mb-0">{user?.fullName || user?.username}</p>
              <p className="crm-muted text-xs mb-0">
                {organization?.name || user?.companyName || 'CRM workspace'}
              </p>
            </div>
            <MenuItem>
              <Link className={menuClass} to="/dashboard/settings">
                <User size={16} />
                Profile & settings
              </Link>
            </MenuItem>
            <MenuItem>
              <button
                type="button"
                className={menuClass}
                onClick={() => toggleTheme(theme === 'dark' ? 'light' : 'dark')}
              >
                {theme === 'dark' ? <Sun size={16} /> : <Moon size={16} />}Use{' '}
                {theme === 'dark' ? 'light' : 'dark'} theme
              </button>
            </MenuItem>
            <MenuItem>
              <button type="button" className={menuClass} onClick={signOut}>
                <LogOut size={16} />
                Sign out
              </button>
            </MenuItem>
          </MenuItems>
        </HeadlessMenu>
      </div>
    </header>
  );
}
