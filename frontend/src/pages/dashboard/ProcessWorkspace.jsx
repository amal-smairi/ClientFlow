import { useCallback, useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Plus, RefreshCw } from 'lucide-react';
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
import { isAdmin, modulePath, normalizePage, recordName, titleCase } from '../../lib/crm';
import { displayDateTime } from '../../lib/dates';
const kinds = ['MACRO', 'CADENCE', 'BLUEPRINT', 'APPROVAL'];
const finalStates = ['APPROVED', 'REJECTED', 'COMPLETED', 'CANCELLED'];
const example = (kind, userId) => {
  const action = {
    type: 'SEND_NOTIFICATION',
    params: {
      recipientUserId: userId,
      title: 'CRM process update',
      message: 'A CRM record is ready for review.',
    },
  };
  if (kind === 'BLUEPRINT')
    return {
      states: ['New', 'Qualified'],
      initialState: 'New',
      transitions: [
        { key: 'qualify', label: 'Qualify', from: 'New', to: 'Qualified', actions: [action] },
      ],
    };
  if (kind === 'APPROVAL')
    return {
      stages: [{ key: 'review', name: 'Review', approverUserIds: [userId], mode: 'ANY' }],
      onApprove: [action],
    };
  return {
    steps: [
      {
        key: 'follow_up',
        name: 'Notify record reviewer',
        delaySeconds: kind === 'CADENCE' ? 86400 : 0,
        action,
      },
    ],
  };
};
export default function ProcessWorkspace({ kind: fixedKind }) {
  const { user, modules, organization } = useWorkspace();
  const admin = isAdmin(user);
  const [params, setParams] = useSearchParams();
  const kind = fixedKind || params.get('kind') || '';
  const [tab, setTab] = useState(admin ? 'definitions' : 'instances');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [saving, setSaving] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({ name: '', kind: 'MACRO', module: 'leads', definition: '' });
  const [deleting, setDeleting] = useState(null);
  const [start, setStart] = useState(null);
  const [recordId, setRecordId] = useState('');
  const [query, setQuery] = useState('');
  const [choices, setChoices] = useState([]);
  const [selected, setSelected] = useState(null);
  const [comment, setComment] = useState('');
  const [versions, setVersions] = useState(null);
  const requestKey = useRef('');
  const generation = useRef(0);
  const sourceModule = useCallback(
    (key) => modules.find((module) => module.key === (key === 'tickets' ? 'cases' : key)),
    [modules],
  );
  const load = useCallback(async () => {
    const request = ++generation.current;
    setLoading(true);
    setError('');
    try {
      const path = tab === 'definitions' ? '/workflows/processes' : '/workflows/instances';
      const data = normalizePage(
        (await CRM_API.get(path, { params: { page, size: 20, kind: kind || undefined } })).data,
        page,
        20,
      );
      if (request === generation.current) setResult(data);
    } catch (failure) {
      if (request === generation.current) setError(apiError(failure));
    } finally {
      if (request === generation.current) setLoading(false);
    }
  }, [tab, page, kind]);
  const invalidatePending = useCallback(() => {
    generation.current += 1;
  }, []);
  useEffect(() => {
    load();
    return invalidatePending;
  }, [load, invalidatePending]);
  useEffect(() => {
    setPage(0);
  }, [kind, tab]);
  const edit = (definition) => {
    const type = definition?.kind || kind || 'MACRO';
    setEditing(definition || {});
    setForm({
      name: definition?.name || '',
      kind: type,
      module: definition?.module || 'leads',
      version: definition?.version,
      definition: definition?.definition
        ? typeof definition.definition === 'string'
          ? JSON.stringify(JSON.parse(definition.definition), null, 2)
          : JSON.stringify(definition.definition, null, 2)
        : JSON.stringify(example(type, user.id), null, 2),
    });
    setError('');
  };
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const definition = JSON.parse(form.definition);
      if (!definition || Array.isArray(definition) || typeof definition !== 'object')
        throw new Error('The process definition must be a JSON object.');
      const body = { ...form, definition };
      if (editing.id) await CRM_API.put('/workflows/processes/' + editing.id, body);
      else await CRM_API.post('/workflows/processes', body);
      setEditing(null);
      await load();
      setNotice('Draft saved. Publish it to create a new executable version.');
    } catch (failure) {
      setError(apiError(failure, 'Enter a valid process definition.'));
    } finally {
      setSaving(false);
    }
  };
  const mutateDefinition = async (definition, action) => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post('/workflows/processes/' + definition.id + '/' + action, {
        version: definition.version,
      });
      await load();
      setNotice('Process ' + action + (action.endsWith('e') ? 'd' : 'ed') + '.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const remove = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.delete('/workflows/processes/' + deleting.id);
      setDeleting(null);
      await load();
      setNotice('Process removed. Its execution history is retained.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const begin = (definition) => {
    setStart(definition);
    setRecordId('');
    setQuery('');
    setChoices([]);
    requestKey.current = crypto.randomUUID();
    setError('');
  };
  useEffect(() => {
    if (!start) return;
    const module = sourceModule(start.module);
    if (!module) {
      setError('The source module is unavailable to your role.');
      return;
    }
    let active = true;
    const timer = setTimeout(
      async () => {
        try {
          const data = normalizePage(
            (
              await CRM_API.get(modulePath(module), {
                params: { page: 0, size: 100, search: query },
              })
            ).data,
          );
          if (active) setChoices(data.content);
        } catch (failure) {
          if (active) setError(apiError(failure));
        }
      },
      query ? 250 : 0,
    );
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [start, query, sourceModule]);
  const view = async (instance) => {
    setError('');
    try {
      setSelected((await CRM_API.get('/workflows/instances/' + instance.id)).data);
      setComment('');
    } catch (failure) {
      setError(apiError(failure));
    }
  };
  const execute = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const instance = (
        await CRM_API.post('/workflows/processes/' + start.id + '/execute', {
          recordId: Number(recordId),
          idempotencyKey: requestKey.current,
        })
      ).data;
      setStart(null);
      setTab('instances');
      setPage(0);
      await view(instance);
      setNotice(
        'Process instance #' + instance.id + ' started. Review its saved state and action results.',
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const act = async (action, body = {}) => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post('/workflows/instances/' + selected.id + '/' + action, {
        ...body,
        expectedVersion: selected.version,
      });
      await view(selected);
      await load();
    } catch (failure) {
      if (failure.response?.status === 409) await view(selected);
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const retry = async (job) => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post('/workflows/process-executions/' + job.id + '/retry');
      await view(selected);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const showVersions = async (definition) => {
    setError('');
    try {
      setVersions({
        name: definition.name,
        items: (await CRM_API.get('/workflows/processes/' + definition.id + '/versions')).data,
      });
    } catch (failure) {
      setError(apiError(failure));
    }
  };
  const canDecide =
    selected?.status === 'WAITING_APPROVAL' &&
    selected.pendingApproverUserIds?.some((id) => String(id) === String(user.id));
  return (
    <div className="crm-page">
      <PageHeader
        title={kind ? titleCase(kind) + ' processes' : 'Processes'}
        description="Published versions, durable actions, record state machines, and approval decisions."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        {admin && (
          <Button variant="primary" onClick={() => edit()}>
            <Plus size={15} />
            Create process
          </Button>
        )}
      </PageHeader>
      <ErrorMessage retry={!editing && !start && !selected ? load : undefined}>
        {error}
      </ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <div className="crm-toolbar">
        <Button
          variant={tab === 'definitions' ? 'primary' : 'secondary'}
          onClick={() => setTab('definitions')}
        >
          Process catalog
        </Button>
        <Button
          variant={tab === 'instances' ? 'primary' : 'secondary'}
          onClick={() => setTab('instances')}
        >
          Instances & approvals
        </Button>
        {!fixedKind && (
          <label>
            <span className="sr-only">Process kind</span>
            <select
              className="crm-select"
              value={kind}
              onChange={(event) => {
                setParams(event.target.value ? { kind: event.target.value } : {});
                setPage(0);
              }}
            >
              <option value="">All process types</option>
              {kinds.map((value) => (
                <option key={value} value={value}>
                  {titleCase(value)}
                </option>
              ))}
            </select>
          </label>
        )}
      </div>
      <p className="crm-muted text-xs">
        Blueprint states and approval decisions belong to the process. They do not silently change a
        CRM field or deal stage. Supported actions are notifications, email, and webhooks.
      </p>
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading label="Loading processes…" />
        ) : result.content.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  {tab === 'definitions' ? (
                    <>
                      <th>Process</th>
                      <th>Type / source</th>
                      <th>Status</th>
                      <th>Published version</th>
                      <th>Actions</th>
                    </>
                  ) : (
                    <>
                      <th>Instance</th>
                      <th>Source record</th>
                      <th>State / status</th>
                      <th>Updated</th>
                      <th>Actions</th>
                    </>
                  )}
                </tr>
              </thead>
              <tbody>
                {result.content.map((item) => (
                  <tr key={item.id}>
                    {tab === 'definitions' ? (
                      <>
                        <td>{item.name}</td>
                        <td>
                          {titleCase(item.kind)} ·{' '}
                          {sourceModule(item.module)?.label || titleCase(item.module)}
                        </td>
                        <td>
                          <Badge>{titleCase(item.status)}</Badge>
                        </td>
                        <td>{item.publishedVersion || 'Unpublished'}</td>
                        <td>
                          <div className="crm-toolbar">
                            {item.status === 'PUBLISHED' && (
                              <Button onClick={() => begin(item)} disabled={saving}>
                                Start for a record
                              </Button>
                            )}
                            {admin && (
                              <>
                                <Button variant="ghost" onClick={() => edit(item)}>
                                  Edit draft
                                </Button>
                                <Button variant="ghost" onClick={() => showVersions(item)}>
                                  Versions
                                </Button>
                                <Button
                                  variant="ghost"
                                  onClick={() => mutateDefinition(item, 'publish')}
                                  disabled={saving}
                                >
                                  Publish
                                </Button>
                                {item.status === 'PUBLISHED' && (
                                  <Button
                                    variant="ghost"
                                    onClick={() => mutateDefinition(item, 'pause')}
                                    disabled={saving}
                                  >
                                    Pause
                                  </Button>
                                )}
                                {item.status === 'PAUSED' && (
                                  <Button
                                    variant="ghost"
                                    onClick={() => mutateDefinition(item, 'resume')}
                                    disabled={saving}
                                  >
                                    Resume
                                  </Button>
                                )}
                                <Button variant="ghost" onClick={() => setDeleting(item)}>
                                  Delete
                                </Button>
                              </>
                            )}
                          </div>
                        </td>
                      </>
                    ) : (
                      <>
                        <td>
                          <button
                            type="button"
                            className="font-medium hover:underline"
                            onClick={() => view(item)}
                          >
                            #{item.id} · {titleCase(item.kind)}
                          </button>
                        </td>
                        <td>
                          {titleCase(item.module)} #{item.recordId}
                        </td>
                        <td>
                          <div className="crm-toolbar">
                            <Badge>{titleCase(item.status)}</Badge>
                            {item.state && <span>{item.state}</span>}
                          </div>
                        </td>
                        <td>
                          {displayDateTime(
                            item.updatedAt || item.createdAt,
                            organization?.timeZone,
                          )}
                        </td>
                        <td>
                          <Button onClick={() => view(item)}>Open instance</Button>
                        </td>
                      </>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          !error && (
            <EmptyState
              title={
                tab === 'definitions'
                  ? 'No published process is available'
                  : 'No process instances found'
              }
              description={
                admin
                  ? 'Create and publish a process, then start it for an accessible source record.'
                  : 'Published processes and instances you can access will appear here.'
              }
            />
          )
        )}
        <div className="crm-pagination">
          <span className="crm-muted text-xs">
            {result.totalElements} records · Page {page + 1} of {result.totalPages}
          </span>
          <div className="crm-toolbar">
            <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
              Previous
            </Button>
            <Button
              disabled={page + 1 >= result.totalPages}
              onClick={() => setPage((value) => value + 1)}
            >
              Next
            </Button>
          </div>
        </div>
      </section>
      <Modal
        open={Boolean(editing)}
        onClose={() => !saving && setEditing(null)}
        title={editing?.id ? 'Edit process draft' : 'Create a process'}
        wide
      >
        <form onSubmit={save} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          <div className="crm-form-grid">
            <div>
              <label className="crm-label" htmlFor="process-name">
                Name *
              </label>
              <input
                id="process-name"
                className="crm-input"
                required
                value={form.name}
                maxLength={150}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, name: event.target.value }))
                }
              />
            </div>
            <div>
              <label className="crm-label" htmlFor="process-kind">
                Type
              </label>
              <select
                id="process-kind"
                className="crm-input"
                value={form.kind}
                disabled={Boolean(editing?.publishedVersion) || Boolean(fixedKind)}
                onChange={(event) =>
                  setForm((previous) => ({
                    ...previous,
                    kind: event.target.value,
                    definition: JSON.stringify(example(event.target.value, user.id), null, 2),
                  }))
                }
              >
                {kinds.map((value) => (
                  <option key={value} value={value}>
                    {titleCase(value)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="crm-label" htmlFor="process-module">
                Source module
              </label>
              <select
                id="process-module"
                className="crm-input"
                value={form.module}
                disabled={Boolean(editing?.publishedVersion)}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, module: event.target.value }))
                }
              >
                {modules
                  .filter((module) =>
                    [
                      'leads',
                      'contacts',
                      'accounts',
                      'deals',
                      'cases',
                      'tasks',
                      'meetings',
                      'calls',
                      'campaigns',
                    ].includes(module.key),
                  )
                  .map((module) => (
                    <option
                      key={module.key}
                      value={module.key === 'cases' ? 'tickets' : module.key}
                    >
                      {module.label}
                    </option>
                  ))}
              </select>
            </div>
          </div>
          <div>
            <div className="crm-toolbar justify-between mb-3">
              <label className="crm-label m-0" htmlFor="process-definition">
                Definition (JSON) *
              </label>
              <Button
                onClick={() =>
                  setForm((previous) => ({
                    ...previous,
                    definition: JSON.stringify(example(previous.kind, user.id), null, 2),
                  }))
                }
              >
                Use a starter definition
              </Button>
            </div>
            <textarea
              id="process-definition"
              className="crm-input font-mono text-xs"
              rows={18}
              required
              value={form.definition}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, definition: event.target.value }))
              }
              spellCheck={false}
            />
            <p className="crm-muted text-xs mt-2">
              Administrator configuration. Definitions are validated before publication. Record
              updates and custom code actions are unsupported. Published versions remain frozen
              until a new version is published.
            </p>
          </div>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setEditing(null)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save draft'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(start)}
        onClose={() => !saving && setStart(null)}
        title={'Start ' + (start?.name || 'process')}
      >
        <form className="space-y-5" onSubmit={execute}>
          <ErrorMessage>{error}</ErrorMessage>
          <label className="block">
            <span className="crm-label">Search source records</span>
            <input
              className="crm-input"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Search by record name"
            />
          </label>
          <label className="block">
            <span className="crm-label">Source record *</span>
            <select
              className="crm-input"
              required
              value={recordId}
              onChange={(event) => {
                requestKey.current = crypto.randomUUID();
                setRecordId(event.target.value);
              }}
            >
              <option value="">Choose a record</option>
              {choices.map((record) => (
                <option key={record.id} value={record.id}>
                  {recordName(record)} · #{record.id}
                </option>
              ))}
            </select>
          </label>
          <p className="crm-muted text-xs">
            The server checks source-record access and uses published version{' '}
            {start?.publishedVersion}. Retrying this unchanged request reuses the same operation.
          </p>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setStart(null)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving || !recordId}>
              {saving ? 'Starting…' : 'Start process'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(selected)}
        onClose={() => setSelected(null)}
        title={'Process instance #' + selected?.id}
        wide
      >
        <ErrorMessage>{error}</ErrorMessage>
        {selected && (
          <div className="space-y-6">
            <div className="crm-toolbar">
              <Badge>{titleCase(selected.status)}</Badge>
              <Badge>{selected.state || 'Stage ' + (selected.currentStage ?? 0)}</Badge>
              <span className="crm-muted text-xs">
                Published version {selected.publishedVersion}
              </span>
              <Button onClick={() => view(selected)}>
                <RefreshCw size={14} />
                Refresh status
              </Button>
              {!finalStates.includes(selected.status) &&
                (admin || String(selected.createdBy) === String(user.id)) && (
                  <Button onClick={() => act('cancel')} disabled={saving}>
                    Cancel instance
                  </Button>
                )}
            </div>
            {selected.error && <ErrorMessage>{selected.error}</ErrorMessage>}
            <p className="crm-muted text-sm">
              {titleCase(selected.module)} record #{selected.recordId}
            </p>
            {selected.availableTransitions?.length > 0 && (
              <section>
                <h3 className="text-sm font-medium mb-3">Available transitions</h3>
                <div className="crm-toolbar">
                  {selected.availableTransitions.map((transition) => {
                    const key = typeof transition === 'string' ? transition : transition.key;
                    return (
                      <Button
                        variant="primary"
                        key={key}
                        disabled={saving}
                        onClick={() => act('transition', { key })}
                      >
                        {typeof transition === 'string'
                          ? titleCase(transition)
                          : transition.label || titleCase(key)}
                      </Button>
                    );
                  })}
                </div>
              </section>
            )}
            {canDecide && (
              <section className="crm-notice">
                <h3 className="font-medium text-sm mb-3">Your approval is requested</h3>
                <label className="block mb-3">
                  <span className="crm-label">Decision comment</span>
                  <textarea
                    className="crm-input"
                    rows={3}
                    maxLength={2000}
                    value={comment}
                    onChange={(event) => setComment(event.target.value)}
                  />
                </label>
                <div className="crm-toolbar">
                  <Button
                    variant="primary"
                    onClick={() => act('decisions', { decision: 'APPROVE', comment })}
                    disabled={saving}
                  >
                    Approve
                  </Button>
                  <Button
                    onClick={() => act('decisions', { decision: 'REJECT', comment })}
                    disabled={saving}
                  >
                    Reject
                  </Button>
                </div>
              </section>
            )}
            <section>
              <h3 className="text-sm font-medium mb-3">Action results</h3>
              {selected.jobs?.length ? (
                <div className="crm-table-scroll">
                  <table className="crm-table">
                    <thead>
                      <tr>
                        <th>Step</th>
                        <th>Action</th>
                        <th>Status</th>
                        <th>Available</th>
                        <th>Attempts / receipt</th>
                      </tr>
                    </thead>
                    <tbody>
                      {selected.jobs.map((job) => (
                        <tr key={job.id}>
                          <td>{job.stepKey}</td>
                          <td>{titleCase(job.actionType)}</td>
                          <td>
                            <Badge>{titleCase(job.status)}</Badge>
                          </td>
                          <td>{displayDateTime(job.availableAt, organization?.timeZone)}</td>
                          <td>
                            <span className="crm-muted text-xs">
                              {job.attempts || 0} attempt(s)
                            </span>
                            {job.output && (
                              <details className="text-xs mt-2">
                                <summary>Result details</summary>
                                <pre className="whitespace-pre-wrap break-words mt-2">
                                  {typeof job.output === 'string'
                                    ? job.output
                                    : JSON.stringify(job.output, null, 2)}
                                </pre>
                              </details>
                            )}
                            {admin && job.status === 'FAILED' && (
                              <Button onClick={() => retry(job)} disabled={saving}>
                                Retry failed action
                              </Button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <p className="crm-muted text-sm">No action jobs yet.</p>
              )}
              <p className="crm-muted text-xs mt-3">
                Sandbox validated and live delivery remain separate outcomes. Unknown outcomes
                require review and cannot be retried automatically.
              </p>
            </section>
            <section>
              <h3 className="text-sm font-medium mb-3">Decisions & events</h3>
              <div className="space-y-3">
                {[...(selected.decisions || []), ...(selected.events || [])].map((event, index) => (
                  <div
                    className="rounded-xl p-3 text-sm"
                    key={event.id + '-' + index}
                    style={{ background: 'var(--crm-surface)' }}
                  >
                    <span>
                      {titleCase(
                        event.decision ||
                          event.action ||
                          event.type ||
                          event.eventType ||
                          'Process event',
                      )}
                    </span>
                    <p className="crm-muted text-xs mt-2 mb-0">
                      {event.comment || event.description || event.message || ''}{' '}
                      {event.createdAt
                        ? displayDateTime(event.createdAt, organization?.timeZone)
                        : ''}
                    </p>
                  </div>
                ))}
              </div>
            </section>
          </div>
        )}
      </Modal>
      <Modal
        open={Boolean(versions)}
        onClose={() => setVersions(null)}
        title={'Published versions · ' + versions?.name}
        wide
      >
        <div className="space-y-4">
          {(Array.isArray(versions?.items) ? versions.items : versions?.items?.content || []).map(
            (version, index) => (
              <details key={version.id || index} className="crm-card crm-panel">
                <summary className="cursor-pointer">
                  Version {version.publishedVersion || version.version || index + 1}
                </summary>
                <pre className="text-xs whitespace-pre-wrap break-words mt-4">
                  {JSON.stringify(version, null, 2)}
                </pre>
              </details>
            ),
          )}
        </div>
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => !saving && setDeleting(null)}
        title="Remove this process?"
      >
        <p className="crm-muted mb-5">
          Remove “{deleting?.name}”. Unstarted work will be cancelled and execution history
          retained.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setDeleting(null)} disabled={saving}>
            Keep process
          </Button>
          <Button variant="danger" onClick={remove} disabled={saving}>
            {saving ? 'Removing…' : 'Remove process'}
          </Button>
        </div>
      </Modal>
    </div>
  );
}
