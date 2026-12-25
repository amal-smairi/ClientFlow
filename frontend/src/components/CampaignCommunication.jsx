import { useCallback, useEffect, useRef, useState } from 'react';
import { Mail, Plus, RefreshCw, Search } from 'lucide-react';
import { useWorkspace } from '../context/WorkspaceContext';
import { CRM_API, apiError } from '../services/api';
import { Badge, Button, EmptyState, ErrorMessage, Loading, Modal } from './ui/Primitives';
import { modulePath, normalizePage, recordData, recordName, titleCase } from '../lib/crm';
import { utcDateTime } from '../lib/dates';
const countKeys = ['PENDING', 'SENT', 'SANDBOX_VALIDATED', 'UNKNOWN', 'FAILED', 'SKIPPED'];
export default function CampaignCommunication({ record, canWrite }) {
  const { modules, organization } = useWorkspace();
  const [members, setMembers] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [page, setPage] = useState(0);
  const [runs, setRuns] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const [addOpen, setAddOpen] = useState(false);
  const [sourceKey, setSourceKey] = useState('contacts');
  const [query, setQuery] = useState('');
  const [choices, setChoices] = useState([]);
  const [selected, setSelected] = useState([]);
  const [choicesLoading, setChoicesLoading] = useState(false);
  const [compose, setCompose] = useState(false);
  const [message, setMessage] = useState({
    subject: '',
    body: '',
    templateId: '',
    scheduledAt: '',
  });
  const [templates, setTemplates] = useState([]);
  const [run, setRun] = useState(null);
  const requestKey = useRef('');
  const base = '/campaigns/' + record.id;
  const source = modules.find((module) => module.key === sourceKey);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    const results = await Promise.allSettled([
      CRM_API.get(base + '/members', { params: { page, size: 20 } }),
      CRM_API.get(base + '/runs'),
    ]);
    if (results[0].status === 'fulfilled')
      setMembers(normalizePage(results[0].value.data, page, 20));
    if (results[1].status === 'fulfilled')
      setRuns(
        Array.isArray(results[1].value.data)
          ? results[1].value.data
          : results[1].value.data.content || [],
      );
    const failures = results.filter((result) => result.status === 'rejected');
    if (failures.length) setError(failures.map((result) => apiError(result.reason)).join(' '));
    setLoading(false);
  }, [base, page]);
  useEffect(() => {
    load();
  }, [load]);
  useEffect(() => {
    if (!addOpen || !source) return;
    let active = true;
    const timer = setTimeout(
      async () => {
        setChoicesLoading(true);
        try {
          const data = normalizePage(
            (
              await CRM_API.get(modulePath(source), {
                params: { page: 0, size: 100, search: query },
              })
            ).data,
          );
          if (active) setChoices(data.content);
        } catch (failure) {
          if (active) setError(apiError(failure));
        } finally {
          if (active) setChoicesLoading(false);
        }
      },
      query ? 250 : 0,
    );
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [addOpen, source, query]);
  const add = async () => {
    setBusy(true);
    setError('');
    try {
      await CRM_API.post(base + '/members', { module: sourceKey, recordIds: selected });
      setAddOpen(false);
      setSelected([]);
      setNotice('Campaign members saved.');
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const changeStatus = async (member, status) => {
    setBusy(true);
    setError('');
    try {
      await CRM_API.put(base + '/members/' + member.id, { status });
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const beginCompose = async () => {
    setMessage({ subject: '', body: '', templateId: '', scheduledAt: '' });
    requestKey.current = crypto.randomUUID();
    setCompose(true);
    setError('');
    const templateModule = modules.find((module) => module.key === 'templates');
    if (templateModule) {
      try {
        setTemplates(
          normalizePage(
            (await CRM_API.get(modulePath(templateModule), { params: { page: 0, size: 100 } }))
              .data,
          ).content,
        );
      } catch (failure) {
        setError(apiError(failure, 'Templates could not be loaded. You can compose a message.'));
      }
    }
  };
  const changeMessage = (key, value) => {
    requestKey.current = crypto.randomUUID();
    setMessage((previous) => ({ ...previous, [key]: value }));
  };
  const send = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const response = (
        await CRM_API.post(
          base + '/send',
          {
            ...(message.templateId
              ? { templateId: Number(message.templateId) }
              : { subject: message.subject, body: message.body }),
            scheduledAt: message.scheduledAt
              ? utcDateTime(message.scheduledAt, organization?.timeZone)
              : null,
          },
          { headers: { 'Idempotency-Key': requestKey.current } },
        )
      ).data;
      setCompose(false);
      setNotice(
        'Delivery run #' + response.id + ' queued. Check its receipts for actual delivery results.',
      );
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const showRun = async (item) => {
    setBusy(true);
    setError('');
    try {
      setRun((await CRM_API.get(base + '/runs/' + item.id)).data);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  return (
    <section className="crm-card overflow-hidden">
      <div className="crm-panel flex flex-wrap justify-between items-center gap-3">
        <div>
          <h2 className="font-medium text-base mb-1">Campaign audience & communication</h2>
          <p className="crm-muted text-xs mb-0">
            Opt-outs and delivery results stay attached to the campaign.
          </p>
        </div>
        <div className="crm-toolbar">
          <Button onClick={load}>
            <RefreshCw size={14} />
            Refresh
          </Button>
          {canWrite && (
            <>
              <Button
                onClick={() => {
                  setAddOpen(true);
                  setSelected([]);
                  setError('');
                }}
              >
                <Plus size={14} />
                Add members
              </Button>
              <Button
                variant="primary"
                onClick={beginCompose}
                disabled={record.status !== 'ACTIVE' || busy}
              >
                <Mail size={14} />
                Compose email
              </Button>
            </>
          )}
        </div>
      </div>
      <div className="px-6 space-y-3">
        <ErrorMessage>{error}</ErrorMessage>
        {notice && (
          <div className="crm-notice" role="status">
            {notice}
          </div>
        )}
        {record.status !== 'ACTIVE' && (
          <p className="crm-muted text-xs">
            Set the campaign to Active before starting a delivery run.
          </p>
        )}
      </div>
      {loading ? (
        <Loading label="Loading campaign activity…" />
      ) : (
        <>
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Member</th>
                  <th>Email</th>
                  <th>Status</th>
                  <th>Preference</th>
                </tr>
              </thead>
              <tbody>
                {members.content.map((member) => (
                  <tr key={member.id}>
                    <td>{member.displayName || 'Record #' + member.recordId}</td>
                    <td>{member.email}</td>
                    <td>
                      <Badge>{titleCase(member.status)}</Badge>
                    </td>
                    <td>
                      {canWrite ? (
                        <select
                          className="crm-select"
                          aria-label={'Email preference for ' + member.email}
                          value={member.status}
                          disabled={busy}
                          onChange={(event) => changeStatus(member, event.target.value)}
                        >
                          <option value="ACTIVE">Active</option>
                          <option value="UNSUBSCRIBED">Unsubscribed</option>
                          <option value="BOUNCED">Bounced</option>
                        </select>
                      ) : (
                        titleCase(member.status)
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {!members.content.length && (
            <p className="crm-muted crm-panel">No campaign members yet.</p>
          )}
          <div className="crm-pagination">
            <span className="crm-muted text-xs">{members.totalElements} members</span>
            <div className="crm-toolbar">
              <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
                Previous
              </Button>
              <Button
                disabled={page + 1 >= members.totalPages}
                onClick={() => setPage((value) => value + 1)}
              >
                Next
              </Button>
            </div>
          </div>
          <div className="crm-panel border-t" style={{ borderColor: 'var(--crm-border)' }}>
            <h3 className="font-medium text-sm mb-4">Delivery runs</h3>
            {runs.length ? (
              <div className="crm-table-scroll">
                <table className="crm-table">
                  <thead>
                    <tr>
                      <th>Run</th>
                      <th>Status</th>
                      <th>Sent</th>
                      <th>Sandbox</th>
                      <th>Failed</th>
                      <th>Evidence</th>
                    </tr>
                  </thead>
                  <tbody>
                    {runs.map((item) => (
                      <tr key={item.id}>
                        <td>{item.subject || 'Run #' + item.id}</td>
                        <td>
                          <Badge>{titleCase(item.status)}</Badge>
                        </td>
                        <td>{item.counts?.SENT ?? 0}</td>
                        <td>{item.counts?.SANDBOX_VALIDATED ?? 0}</td>
                        <td>{item.counts?.FAILED ?? 0}</td>
                        <td>
                          <Button onClick={() => showRun(item)} disabled={busy}>
                            View receipts
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="crm-muted text-sm">No email runs have been created.</p>
            )}
          </div>
        </>
      )}
      <Modal
        open={addOpen}
        onClose={() => !busy && setAddOpen(false)}
        title="Add campaign members"
        wide
      >
        <ErrorMessage>{error}</ErrorMessage>
        <div className="crm-toolbar mb-5">
          <label>
            <span className="sr-only">Member source</span>
            <select
              className="crm-select"
              value={sourceKey}
              onChange={(event) => {
                setSourceKey(event.target.value);
                setSelected([]);
              }}
            >
              <option value="contacts">Contacts</option>
              <option value="leads">Leads</option>
            </select>
          </label>
          <label className="relative flex-1">
            <span className="sr-only">Search campaign member choices</span>
            <Search size={15} className="absolute left-3 top-3" />
            <input
              className="crm-input pl-9"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Search people"
            />
          </label>
        </div>
        {choicesLoading ? (
          <Loading />
        ) : (
          <div className="max-h-80 overflow-auto space-y-2">
            {choices.map((item) => (
              <label className="flex gap-3 items-start py-2" key={item.id}>
                <input
                  type="checkbox"
                  className="mt-1"
                  disabled={!item.email || busy}
                  checked={selected.includes(item.id)}
                  onChange={(event) =>
                    setSelected((previous) =>
                      event.target.checked
                        ? [...previous, item.id]
                        : previous.filter((id) => id !== item.id),
                    )
                  }
                />
                <span>
                  <span className="block text-sm">{recordName(item)}</span>
                  <span className="crm-muted text-xs">
                    {item.email || 'An email address is required'}
                  </span>
                </span>
              </label>
            ))}
          </div>
        )}
        <p className="crm-muted text-xs mt-3">
          Search shows up to 100 choices. Each selected record is validated before membership is
          saved.
        </p>
        <div className="flex justify-end gap-3 mt-5">
          <Button onClick={() => setAddOpen(false)} disabled={busy}>
            Cancel
          </Button>
          <Button variant="primary" onClick={add} disabled={busy || !selected.length}>
            {busy ? 'Saving…' : 'Add ' + selected.length + ' members'}
          </Button>
        </div>
      </Modal>
      <Modal
        open={compose}
        onClose={() => !busy && setCompose(false)}
        title="Compose campaign email"
      >
        <form className="space-y-5" onSubmit={send}>
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label className="crm-label" htmlFor="campaign-template">
              Email template (optional)
            </label>
            <select
              id="campaign-template"
              className="crm-input"
              value={message.templateId}
              onChange={(event) => changeMessage('templateId', event.target.value)}
              disabled={busy}
            >
              <option value="">Write a message</option>
              {templates.map((template) => {
                const item = recordData(template);
                return (
                  <option key={item.id} value={item.id}>
                    {recordName(item)}
                  </option>
                );
              })}
            </select>
          </div>
          {message.templateId ? (
            <div className="crm-notice text-sm">
              The selected template’s subject and body will be used for the delivery run.
            </div>
          ) : (
            <>
              <div>
                <label className="crm-label" htmlFor="campaign-subject">
                  Subject *
                </label>
                <input
                  id="campaign-subject"
                  className="crm-input"
                  required
                  maxLength={250}
                  value={message.subject}
                  onChange={(event) => changeMessage('subject', event.target.value)}
                  disabled={busy}
                />
              </div>
              <div>
                <label className="crm-label" htmlFor="campaign-body">
                  Message *
                </label>
                <textarea
                  id="campaign-body"
                  className="crm-input"
                  required
                  rows={8}
                  maxLength={30000}
                  value={message.body}
                  onChange={(event) => changeMessage('body', event.target.value)}
                  disabled={busy}
                />
              </div>
            </>
          )}
          <div>
            <label className="crm-label" htmlFor="campaign-schedule">
              Schedule for (optional)
            </label>
            <input
              id="campaign-schedule"
              className="crm-input"
              type="datetime-local"
              value={message.scheduledAt}
              onChange={(event) => changeMessage('scheduledAt', event.target.value)}
              disabled={busy}
            />
            <p className="crm-muted text-xs mt-2">
              {organization?.timeZone || 'Asia/Kolkata'}. Leave blank to queue immediately.
            </p>
          </div>
          <p className="crm-muted text-xs">
            Only active members are eligible. The saved email connection determines sandbox or live
            delivery. Review the run receipts after sending.
          </p>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setCompose(false)} disabled={busy}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={busy}>
              {busy ? 'Queuing…' : 'Queue delivery run'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(run)}
        onClose={() => setRun(null)}
        title={'Delivery run #' + run?.id}
        wide
      >
        <div className="crm-toolbar mb-5">
          <Badge>{titleCase(run?.status)}</Badge>
          {run && (
            <Button onClick={() => showRun(run)} disabled={busy}>
              <RefreshCw size={14} />
              Refresh status
            </Button>
          )}
        </div>
        <div className="grid grid-cols-3 gap-3 mb-6">
          {countKeys.map((key) => (
            <div key={key}>
              <span className="crm-muted text-xs">
                {key === 'SANDBOX_VALIDATED' ? 'Sandbox validated' : titleCase(key)}
              </span>
              <p className="text-xl mt-1 mb-0">{run?.counts?.[key] ?? 0}</p>
            </div>
          ))}
        </div>
        <p className="crm-muted text-xs">
          Sandbox validated means a local test passed. Unknown outcomes require review before
          retrying.
        </p>
        {run?.deliveries?.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Recipient</th>
                  <th>Result</th>
                  <th>Receipt</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {run.deliveries.map((item) => (
                  <tr key={item.id}>
                    <td>{item.target}</td>
                    <td>{titleCase(item.status)}</td>
                    <td>{item.deliveryId || '—'}</td>
                    <td>{item.error || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            title="No receipts yet"
            description="Refresh the run after the delivery worker processes it."
          />
        )}
      </Modal>
    </section>
  );
}
