import { useCallback, useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Mail, Plus, RefreshCw } from 'lucide-react';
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
import { normalizePage, titleCase } from '../../lib/crm';
import { displayDateTime, utcDateTime } from '../../lib/dates';
const canCompose = (user) =>
  user.roles?.includes('ROLE_ADMIN') ||
  user.permissions?.some((permission) => ['WRITE_CUSTOMERS', 'WRITE_DEALS'].includes(permission));
export default function EmailsPage() {
  const { user, organization } = useWorkspace();
  const timeZone = organization?.timeZone || 'Asia/Kolkata';
  const [params] = useSearchParams();
  const writable = canCompose(user);
  const referenceModule = params.get('referenceModule');
  const referenceId = params.get('referenceId');
  const [page, setPage] = useState(0);
  const [messages, setMessages] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [saving, setSaving] = useState(false);
  const [compose, setCompose] = useState(false);
  const [selected, setSelected] = useState(null);
  const [cancel, setCancel] = useState(null);
  const [form, setForm] = useState({
    to: '',
    cc: '',
    bcc: '',
    subject: '',
    body: '',
    html: false,
    scheduledAt: '',
    referenceModule: null,
    referenceId: null,
  });
  const requestKey = useRef('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setMessages(
        normalizePage(
          (
            await CRM_API.get('/integrations/messages', {
              params: {
                page,
                size: 20,
                ...(referenceModule && referenceId ? { referenceModule, referenceId } : {}),
              },
            })
          ).data,
          page,
          20,
        ),
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [page, referenceModule, referenceId]);
  useEffect(() => {
    load();
  }, [load]);
  const begin = useCallback((reference = {}) => {
    requestKey.current = crypto.randomUUID();
    setForm({
      to: reference.to || '',
      cc: '',
      bcc: '',
      subject: '',
      body: '',
      html: false,
      scheduledAt: '',
      referenceModule: reference.module || null,
      referenceId: reference.id ? Number(reference.id) : null,
    });
    setCompose(true);
    setError('');
  }, []);
  useEffect(() => {
    if (params.get('compose') === '1' && writable)
      begin({ to: params.get('to'), module: referenceModule, id: referenceId });
  }, [params, begin, writable, referenceModule, referenceId]);
  const change = (key, value) => {
    requestKey.current = crypto.randomUUID();
    setForm((previous) => ({ ...previous, [key]: value }));
  };
  const send = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const split = (value) =>
        value
          .split(/[;,\n]/)
          .map((email) => email.trim())
          .filter(Boolean);
      const payload = {
        ...form,
        to: form.to.trim(),
        cc: split(form.cc),
        bcc: split(form.bcc),
        scheduledAt: form.scheduledAt ? utcDateTime(form.scheduledAt, timeZone) : null,
      };
      const result = (
        await CRM_API.post('/integrations/messages', payload, {
          headers: { 'Idempotency-Key': requestKey.current },
        })
      ).data;
      setCompose(false);
      setNotice(
        'Message #' +
          result.id +
          ' ' +
          (result.status === 'SCHEDULED' ? 'scheduled.' : 'queued.') +
          ' Check its saved status for the actual delivery outcome.',
      );
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const view = async (item) => {
    setError('');
    try {
      setSelected((await CRM_API.get('/integrations/messages/' + item.id)).data);
    } catch (failure) {
      setError(apiError(failure));
    }
  };
  const cancelMessage = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post('/integrations/messages/' + cancel.id + '/cancel');
      if (selected?.id === cancel.id) setSelected(null);
      setCancel(null);
      setNotice('Message cancelled before delivery.');
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="Email"
        description={
          referenceModule && referenceId
            ? 'Your email history linked to ' +
              titleCase(referenceModule) +
              ' record #' +
              referenceId +
              '.'
            : 'Your saved messages, scheduled sends, and actual delivery receipts.'
        }
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        {canCompose(user) && (
          <Button
            variant="primary"
            onClick={() =>
              begin({ to: params.get('to'), module: referenceModule, id: referenceId })
            }
          >
            <Plus size={15} />
            Compose email
          </Button>
        )}
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <p className="crm-muted text-xs">
        Delivery follows the configured email connection. Sandbox validated is a local test outcome;
        Sent reflects live transport acceptance.
      </p>
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading label="Loading your messages…" />
        ) : messages.content.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Message</th>
                  <th>To</th>
                  <th>Status</th>
                  <th>Scheduled / created</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {messages.content.map((message) => (
                  <tr key={message.id}>
                    <td>
                      <button
                        type="button"
                        className="text-left font-medium hover:underline"
                        onClick={() => view(message)}
                      >
                        {message.subject}
                      </button>
                    </td>
                    <td>{message.to}</td>
                    <td>
                      <Badge accent={message.status === 'SENT'}>{titleCase(message.status)}</Badge>
                    </td>
                    <td>{displayDateTime(message.scheduledAt || message.createdAt, timeZone)}</td>
                    <td>
                      <div className="crm-toolbar">
                        <Button variant="ghost" onClick={() => view(message)}>
                          View
                        </Button>
                        {['QUEUED', 'SCHEDULED'].includes(message.status) && (
                          <Button variant="ghost" onClick={() => setCancel(message)}>
                            Cancel send
                          </Button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          !error && (
            <EmptyState
              title="A clear place for your conversations."
              description="Compose a message to start your saved email history."
            />
          )
        )}
        <div className="crm-pagination">
          <span className="crm-muted text-xs">
            {messages.totalElements} messages · Page {page + 1} of {messages.totalPages}
          </span>
          <div className="crm-toolbar">
            <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
              Previous
            </Button>
            <Button
              disabled={page + 1 >= messages.totalPages}
              onClick={() => setPage((value) => value + 1)}
            >
              Next
            </Button>
          </div>
        </div>
      </section>
      <Modal open={compose} onClose={() => !saving && setCompose(false)} title="Compose email" wide>
        <form className="space-y-5" onSubmit={send}>
          <ErrorMessage>{error}</ErrorMessage>
          <div className="crm-form-grid">
            <div className="crm-span-all">
              <label className="crm-label" htmlFor="email-to">
                To *
              </label>
              <input
                id="email-to"
                className="crm-input"
                type="email"
                autoComplete="email"
                required
                value={form.to}
                onChange={(event) => change('to', event.target.value)}
                disabled={saving}
              />
            </div>
            {[
              ['cc', 'Cc'],
              ['bcc', 'Bcc'],
            ].map(([key, label]) => (
              <div key={key}>
                <label className="crm-label" htmlFor={'email-' + key}>
                  {label}
                </label>
                <input
                  id={'email-' + key}
                  className="crm-input"
                  type="email"
                  multiple
                  value={form[key]}
                  onChange={(event) => change(key, event.target.value)}
                  disabled={saving}
                />
              </div>
            ))}
            <div className="crm-span-all">
              <label className="crm-label" htmlFor="email-subject">
                Subject *
              </label>
              <input
                id="email-subject"
                className="crm-input"
                required
                maxLength={250}
                value={form.subject}
                onChange={(event) => change('subject', event.target.value)}
                disabled={saving}
              />
            </div>
            <div className="crm-span-all">
              <label className="crm-label" htmlFor="email-body">
                Message *
              </label>
              <textarea
                id="email-body"
                className="crm-input"
                rows={9}
                required
                maxLength={30000}
                value={form.body}
                onChange={(event) => change('body', event.target.value)}
                disabled={saving}
              />
            </div>
            <div>
              <label className="crm-label" htmlFor="email-schedule">
                Schedule for (optional)
              </label>
              <input
                id="email-schedule"
                className="crm-input"
                type="datetime-local"
                value={form.scheduledAt}
                onChange={(event) => change('scheduledAt', event.target.value)}
                disabled={saving}
              />
              <p className="crm-muted text-xs mt-2">
                {timeZone}. Leave blank to queue immediately.
              </p>
            </div>
          </div>
          {form.referenceModule && (
            <p className="crm-muted text-xs">
              Linked to {titleCase(form.referenceModule)} record #{form.referenceId}.
            </p>
          )}
          <div className="crm-notice text-sm">
            The connection’s actual sandbox or live mode is used. You can cancel a message while it
            is queued or scheduled.
          </div>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setCompose(false)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              <Mail size={15} />
              {saving ? 'Queuing…' : form.scheduledAt ? 'Schedule email' : 'Queue email'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(selected)}
        onClose={() => setSelected(null)}
        title={selected?.subject || 'Email message'}
        wide
      >
        <ErrorMessage>{error}</ErrorMessage>
        {selected && (
          <>
            <div className="crm-toolbar mb-5">
              <Badge>{titleCase(selected.status)}</Badge>
              <Button onClick={() => view(selected)}>
                <RefreshCw size={14} />
                Refresh receipt
              </Button>
            </div>
            <dl className="crm-form-grid text-sm mb-6">
              {[
                ['To', selected.to],
                ['Cc', selected.cc?.join(', ')],
                ['Bcc', selected.bcc?.join(', ')],
                ['Scheduled', displayDateTime(selected.scheduledAt, timeZone)],
                ['Created', displayDateTime(selected.createdAt, timeZone)],
                ['Receipt', selected.deliveryId],
                ['Attempts', selected.attempts],
                ['Error', selected.error],
              ].map(([label, value]) => (
                <div key={label}>
                  <dt className="crm-muted text-xs mb-1">{label}</dt>
                  <dd className="m-0 break-words">{value ?? '—'}</dd>
                </div>
              ))}
            </dl>
            <div
              className="p-5 rounded-2xl whitespace-pre-wrap text-sm"
              style={{ background: 'var(--crm-surface)' }}
            >
              {selected.body}
            </div>
            {selected.status === 'UNKNOWN' && (
              <p className="crm-notice text-sm mt-5">
                The transport result is uncertain. Review the saved receipt before sending another
                message.
              </p>
            )}
          </>
        )}
      </Modal>
      <Modal
        open={Boolean(cancel)}
        onClose={() => !saving && setCancel(null)}
        title="Cancel this email?"
      >
        <p className="crm-muted mb-5">
          Cancel “{cancel?.subject}” while it is waiting for delivery? Messages already accepted by
          transport cannot be cancelled.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setCancel(null)} disabled={saving}>
            Keep message
          </Button>
          <Button variant="primary" onClick={cancelMessage} disabled={saving}>
            {saving ? 'Cancelling…' : 'Cancel send'}
          </Button>
        </div>
      </Modal>
    </div>
  );
}
