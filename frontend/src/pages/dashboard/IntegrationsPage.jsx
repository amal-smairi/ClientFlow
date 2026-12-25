import { useCallback, useEffect, useState } from 'react';
import {
  Mail,
  Webhook,
  CalendarDays,
  Phone,
  Bot,
  MessageCircle,
  Plug,
  RefreshCw,
  Settings,
  CheckCircle2,
  Circle,
  FlaskConical,
} from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { canManage, titleCase } from '../../lib/crm';

const providers = {
  SMTP: {
    Icon: Mail,
    description: 'Send email through your organization’s configured mail service.',
    supported: true,
  },
  WEBHOOK: {
    Icon: Webhook,
    description: 'Deliver CRM events to an approved external endpoint.',
    supported: true,
  },
  GOOGLE_CALENDAR: {
    Icon: CalendarDays,
    description: 'Connect Google Calendar for synchronized appointments.',
  },
  MICROSOFT_CALENDAR: {
    Icon: CalendarDays,
    description: 'Connect Microsoft Calendar for synchronized appointments.',
  },
  WHATSAPP: { Icon: MessageCircle, description: 'Connect an approved WhatsApp Business account.' },
  TELEPHONY: { Icon: Phone, description: 'Connect a supported calling provider.' },
  LLM: {
    Icon: Bot,
    description: 'Validate AI text requests in sandbox; live delivery requires server credentials.',
    supported: true,
  },
};
const unwrap = (data) => (Array.isArray(data) ? data : data?.content || []);
export default function IntegrationsPage() {
  const { user } = useWorkspace();
  const [connections, setConnections] = useState([]);
  const [deliveries, setDeliveries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({ enabled: false, mode: 'SANDBOX' });
  const [saving, setSaving] = useState(false);
  const [busy, setBusy] = useState('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [connectionData, deliveryData] = await Promise.all([
        CRM_API.get('/integrations/connections'),
        CRM_API.get('/integrations/deliveries'),
      ]);
      setConnections(unwrap(connectionData.data));
      setDeliveries(unwrap(deliveryData.data));
    } catch (failure) {
      setError(
        apiError(failure, 'Connections could not be loaded. No connection status is inferred.'),
      );
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  const configure = (connection) => {
    setEditing(connection);
    setForm({ enabled: Boolean(connection.enabled), mode: connection.mode || 'SANDBOX' });
    setError('');
  };
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await CRM_API.put('/integrations/connections/' + editing.provider, form);
      setEditing(null);
      setNotice('Connection settings saved. Test the connection to verify delivery readiness.');
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const test = async (connection) => {
    setBusy(connection.provider);
    setError('');
    setNotice('');
    try {
      const response = await CRM_API.post(
        '/integrations/connections/' + connection.provider + '/test',
      );
      const current = response.data;
      setNotice(
        current.mode === 'SANDBOX'
          ? 'Sandbox validation completed. No live message was sent.'
          : 'Connection test completed. Review its delivery receipt below.',
      );
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy('');
    }
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="Connections that work together."
        description="Configure providers, verify readiness, and review delivery results."
      >
        <Badge>
          <FlaskConical size={12} />
          Sandbox first
        </Badge>
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      {loading ? (
        <Loading label="Loading connection states…" />
      ) : !connections.length && !error ? (
        <EmptyState
          title="No connections configured"
          description="Your administrator can configure the available providers."
        />
      ) : (
        <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-5">
          {connections.map((connection) => {
            const provider = providers[connection.provider] || {
              Icon: Plug,
              description: 'External service connection.',
            };
            const Icon = provider.Icon;
            const connected = ['SANDBOX_READY', 'CONNECTED'].includes(connection.state);
            return (
              <section key={connection.provider} className="crm-card crm-panel flex flex-col">
                <div className="flex items-center justify-between gap-3 mb-5">
                  <span
                    className="p-3 rounded-2xl"
                    style={{
                      background: connected ? 'var(--crm-accent)' : 'var(--crm-nested)',
                      color: connected ? 'var(--crm-accent-text)' : 'var(--crm-muted)',
                    }}
                  >
                    <Icon size={22} />
                  </span>
                  <Badge accent={connected}>
                    {connected ? <CheckCircle2 size={12} /> : <Circle size={12} />}{' '}
                    {titleCase(connection.state || 'DISCONNECTED')}
                  </Badge>
                </div>
                <h2 className="font-medium text-base mb-2">
                  {connection.label || titleCase(connection.provider)}
                </h2>
                <p className="crm-muted text-sm flex-1">{provider.description}</p>
                <p className="crm-muted text-xs mb-2">
                  {connection.lastTestedAt
                    ? 'Last tested ' + new Date(connection.lastTestedAt).toLocaleString()
                    : 'Not tested'}
                </p>
                {connection.lastError && (
                  <p className="text-xs mb-3" role="status">
                    {connection.lastError}
                  </p>
                )}
                <div
                  className="flex items-center justify-between gap-2 border-t pt-4 mt-2"
                  style={{ borderColor: 'var(--crm-border)' }}
                >
                  <span className="crm-muted text-xs">
                    {titleCase(connection.mode || 'SANDBOX')}
                  </span>
                  <div className="crm-toolbar">
                    {canManage(user) && provider.supported && (
                      <>
                        <Button
                          disabled={busy === connection.provider || !connection.enabled}
                          onClick={() => test(connection)}
                        >
                          {busy === connection.provider ? 'Testing…' : 'Test'}
                        </Button>
                        <Button onClick={() => configure(connection)}>
                          <Settings size={14} />
                          Configure
                        </Button>
                      </>
                    )}
                    {!provider.supported && (
                      <span className="crm-muted text-xs">Adapter not available</span>
                    )}
                  </div>
                </div>
              </section>
            );
          })}
        </div>
      )}
      <section className="crm-card overflow-hidden">
        <div className="crm-panel pb-4">
          <h2 className="text-base font-medium mb-1">Delivery history</h2>
          <p className="crm-muted text-sm mb-0">
            A sandbox validation is recorded separately from a live delivery.
          </p>
        </div>
        {deliveries.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Provider</th>
                  <th>Result</th>
                  <th>Recorded</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {deliveries.map((delivery) => (
                  <tr key={delivery.id}>
                    <td>{delivery.provider}</td>
                    <td>
                      <Badge accent={['SENT', 'SANDBOX_VALIDATED'].includes(delivery.status)}>
                        {titleCase(delivery.status)}
                      </Badge>
                    </td>
                    <td>
                      {delivery.createdAt ? new Date(delivery.createdAt).toLocaleString() : '—'}
                    </td>
                    <td className="crm-muted">
                      {delivery.errorMessage ||
                        (delivery.httpStatus && 'HTTP ' + delivery.httpStatus) ||
                        '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="crm-panel pt-0 crm-muted">No delivery receipts yet.</p>
        )}
      </section>
      <Modal
        open={Boolean(editing)}
        onClose={() => !saving && setEditing(null)}
        title={'Configure ' + (editing?.label || editing?.provider || 'connection')}
      >
        <form onSubmit={save} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          <label className="crm-label" htmlFor="connection-mode">
            Mode
            <select
              id="connection-mode"
              className="crm-input mt-2"
              value={form.mode}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, mode: event.target.value }))
              }
            >
              <option value="SANDBOX">Sandbox — validate without live delivery</option>
              <option value="LIVE">Live — use configured organization account</option>
            </select>
          </label>
          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={form.enabled}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, enabled: event.target.checked }))
              }
            />
            Enable this connection
          </label>
          <p className="crm-muted text-sm">
            Live credentials and approved destinations are managed by your deployment administrator.
            Saving settings does not verify a provider connection.
          </p>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setEditing(null)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save settings'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
