import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, Check, RefreshCw } from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { apiError, getNotifications, markAllAsRead, markAsRead } from '../../services/api';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  PageHeader,
} from '../../components/ui/Primitives';
const destination = (notification) => {
  const module = {
    LEAD: 'leads',
    CUSTOMER: 'contacts',
    CONTACT: 'contacts',
    ACCOUNT: 'accounts',
    DEAL: 'deals',
    TICKET: 'cases',
    TASK: 'tasks',
    MEETING: 'meetings',
    CALL: 'calls',
  }[notification.referenceType];
  return module && notification.referenceId
    ? '/dashboard/' + module + '/' + notification.referenceId
    : null;
};
export default function NotificationsPage() {
  const { user } = useWorkspace();
  const [notifications, setNotifications] = useState([]);
  const [filter, setFilter] = useState('all');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getNotifications(user.id);
      setNotifications(Array.isArray(data) ? data : data.content || []);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [user.id]);
  useEffect(() => {
    load();
  }, [load]);
  const read = async (notification) => {
    setBusy(notification.id);
    setError('');
    try {
      await markAsRead(notification.id);
      setNotifications((previous) =>
        previous.map((item) =>
          item.id === notification.id ? { ...item, readAt: new Date().toISOString() } : item,
        ),
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy('');
    }
  };
  const readAll = async () => {
    setBusy('all');
    setError('');
    try {
      await markAllAsRead(user.id);
      setNotifications((previous) =>
        previous.map((item) => ({ ...item, readAt: item.readAt || new Date().toISOString() })),
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy('');
    }
  };
  const visible = notifications.filter(
    (notification) => filter !== 'unread' || !notification.readAt,
  );
  return (
    <div className="crm-page">
      <PageHeader
        title="Notifications"
        description="Updates and reminders delivered to your account."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button
          onClick={readAll}
          disabled={Boolean(busy) || !notifications.some((notification) => !notification.readAt)}
        >
          <Check size={15} />
          Mark all read
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      <div className="crm-toolbar mb-5">
        <label>
          <span className="sr-only">Notification filter</span>
          <select
            className="crm-select"
            value={filter}
            onChange={(event) => setFilter(event.target.value)}
          >
            <option value="all">All notifications</option>
            <option value="unread">Unread only</option>
          </select>
        </label>
        <Badge>{notifications.filter((notification) => !notification.readAt).length} unread</Badge>
      </div>
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading label="Loading notifications…" />
        ) : !visible.length && !error ? (
          <EmptyState
            title="You’re all caught up."
            description="New updates and reminders will appear here."
          />
        ) : (
          <div>
            {visible.map((notification) => (
              <article
                className="crm-panel border-b last:border-0 flex items-start gap-4"
                style={{ borderColor: 'var(--crm-border)' }}
                key={notification.id}
              >
                <Bell size={18} className="mt-1" />
                <div className="flex-1">
                  <div className="flex flex-wrap justify-between gap-2">
                    <h2 className="text-sm font-medium m-0">{notification.title}</h2>
                    <time className="crm-muted text-xs">
                      {notification.createdAt
                        ? new Date(notification.createdAt).toLocaleString()
                        : ''}
                    </time>
                  </div>
                  <p className="crm-muted text-sm my-3 whitespace-pre-wrap">
                    {notification.message}
                  </p>
                  <div className="crm-toolbar">
                    {destination(notification) && (
                      <Link
                        className="underline text-xs"
                        to={destination(notification)}
                        onClick={() => {
                          if (!notification.readAt) read(notification);
                        }}
                      >
                        Open record
                      </Link>
                    )}
                    {!notification.readAt && (
                      <Button
                        variant="ghost"
                        onClick={() => read(notification)}
                        disabled={Boolean(busy)}
                      >
                        <Check size={14} />
                        {busy === notification.id ? 'Updating…' : 'Mark read'}
                      </Button>
                    )}
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
