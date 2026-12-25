import { useCallback, useEffect, useRef, useState } from 'react';
import { Play, Plus, RefreshCw } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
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
import { displayDateTime } from '../../lib/dates';
import { useWorkspace } from '../../context/WorkspaceContext';

const base = '/platform/developer';
const starter = {
  module: 'leads',
  fields: ['id', 'firstName', 'lastName', 'status'],
  page: 0,
  size: 25,
  sort: 'createdAt,desc',
};
function ResultTable({ result }) {
  const rows = result?.content || [];
  const keys = [...new Set(rows.flatMap((row) => Object.keys(row)))];
  return (
    <section className="crm-card overflow-hidden">
      <div className="crm-panel">
        <h2 className="text-base font-medium mb-1">Query results</h2>
        <p className="crm-muted text-xs m-0">
          {result?.totalElements ?? rows.length} matching records · Page {(result?.number || 0) + 1}
          . Results reflect your current record and field access.
        </p>
      </div>
      {rows.length ? (
        <div className="crm-table-scroll">
          <table className="crm-table">
            <thead>
              <tr>
                {keys.map((key) => (
                  <th key={key}>{key}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.map((row, index) => (
                <tr key={row.id || index}>
                  {keys.map((key) => (
                    <td key={key} className="max-w-[400px] whitespace-pre-wrap break-words">
                      {row[key] == null
                        ? '—'
                        : typeof row[key] === 'object'
                          ? JSON.stringify(row[key])
                          : String(row[key])}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <EmptyState
          title="No matching records"
          description="The query completed without visible matches."
        />
      )}
    </section>
  );
}
export default function DeveloperHubPage() {
  const { organization, modules } = useWorkspace();
  const [hub, setHub] = useState(null);
  const [tab, setTab] = useState('connection');
  const [rows, setRows] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [settings, setSettings] = useState({ enabled: false, mutationsEnabled: false });
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({});
  const [deleting, setDeleting] = useState(null);
  const [query, setQuery] = useState(JSON.stringify(starter, null, 2));
  const [result, setResult] = useState(null);
  const [resultDefinition, setResultDefinition] = useState(null);
  const [operationId, setOperationId] = useState('');
  const [operation, setOperation] = useState(null);
  const generation = useRef(0);
  const load = useCallback(async () => {
    const current = ++generation.current;
    setLoading(true);
    setError('');
    try {
      const data = (await CRM_API.get(base)).data;
      if (current !== generation.current) return;
      setHub(data);
      setSettings(data.mcp || {});
      let list = [];
      if (tab === 'variables' && data.canManage)
        list = (await CRM_API.get(base + '/variables')).data;
      if (tab === 'queries' && data.canManage) list = (await CRM_API.get(base + '/queries')).data;
      if (tab === 'usage' && data.canManage)
        list = (await CRM_API.get(base + '/usage', { params: { page, size: 30 } })).data;
      if (current !== generation.current) return;
      const paged = normalizePage(list, page, 30);
      setRows(paged.content);
      setTotalPages(paged.totalPages);
    } catch (failure) {
      if (current === generation.current) setError(apiError(failure));
    } finally {
      if (current === generation.current) setLoading(false);
    }
  }, [tab, page]);
  useEffect(() => {
    load();
    return () => {
      generation.current += 1;
    };
  }, [load]);
  const changeTab = (value) => {
    setTab(value);
    setPage(0);
    setError('');
    setNotice('');
  };
  const saveSettings = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const updated = (
        await CRM_API.put(base + '/settings', {
          enabled: settings.enabled,
          mutationsEnabled: settings.mutationsEnabled,
          rowVersion: settings.rowVersion,
        })
      ).data;
      setSettings(updated);
      setHub((previous) => ({ ...previous, mcp: { ...previous.mcp, ...updated } }));
      setNotice('Developer connection settings saved.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const open = (item, kind) => {
    setEditing({ ...(item || {}), kind });
    setError('');
    setForm(
      kind === 'variables'
        ? {
            name: item?.name || '',
            description: item?.description || '',
            secret: item?.secret || false,
            value: item?.secret ? '' : item?.value || '',
          }
        : {
            name: item?.name || '',
            definitionText: JSON.stringify(item?.definition || starter, null, 2),
          },
    );
  };
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      let body;
      if (editing.kind === 'variables') {
        body = { name: form.name, description: form.description, secret: form.secret };
        if (!editing.id || !form.secret || form.value) body.value = form.value;
      } else {
        body = { name: form.name, definition: JSON.parse(form.definitionText) };
      }
      if (editing.id) {
        body.rowVersion = editing.rowVersion;
        await CRM_API.put(base + '/' + editing.kind + '/' + editing.id, body);
      } else await CRM_API.post(base + '/' + editing.kind, body);
      setEditing(null);
      setNotice('Configuration saved.');
      await load();
    } catch (failure) {
      setError(apiError(failure, 'Check the configuration and try again.'));
    } finally {
      setSaving(false);
    }
  };
  const remove = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.delete(base + '/' + deleting.kind + '/' + deleting.id);
      setDeleting(null);
      await load();
      setNotice('Configuration removed.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const execute = async (item, nextPage) => {
    setSaving(true);
    setError('');
    setResult(null);
    try {
      const definition = item?.definition || JSON.parse(query);
      const body = { ...definition, page: nextPage ?? definition.page ?? 0 };
      const response =
        item && nextPage === undefined
          ? await CRM_API.post(base + '/queries/' + item.id + '/run')
          : await CRM_API.post(base + '/query', body);
      setResult(normalizePage(response.data, body.page, body.size || 25));
      setResultDefinition(body);
    } catch (failure) {
      setError(apiError(failure, 'The query could not be executed.'));
    } finally {
      setSaving(false);
    }
  };
  const checkOperation = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    setOperation(null);
    try {
      setOperation(
        (await CRM_API.get(base + '/operations/' + encodeURIComponent(operationId))).data,
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const admin = Boolean(hub?.canManage);
  const tabs = [
    ['connection', 'Connection & tools'],
    ...(admin ? [['variables', 'Variables']] : []),
    ['queries', 'Queries'],
    ...(admin ? [['usage', 'Usage log']] : []),
  ];
  return (
    <div className="crm-page">
      <PageHeader
        title="Developer Hub"
        description="Scoped CRM tools, protected variables, and declarative queries."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
      </PageHeader>
      <ErrorMessage retry={!editing ? load : undefined}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <div className="crm-tabs" role="tablist" aria-label="Developer sections">
        {tabs.map(([key, label]) => (
          <button
            key={key}
            role="tab"
            type="button"
            className="crm-tab"
            aria-selected={tab === key}
            onClick={() => changeTab(key)}
          >
            {label}
          </button>
        ))}
      </div>
      {loading ? (
        <Loading label="Loading developer configuration…" />
      ) : (
        hub && (
          <>
            {tab === 'connection' && (
              <>
                <section className="crm-card crm-panel space-y-5">
                  <div className="flex flex-wrap justify-between gap-3">
                    <h2 className="font-serif text-2xl m-0">CRM tools over MCP</h2>
                    <Badge>{hub.mcp?.enabled ? 'Enabled' : 'Disabled'}</Badge>
                  </div>
                  <dl className="grid md:grid-cols-2 gap-5 text-sm">
                    {[
                      ['Endpoint', hub.mcp?.endpoint],
                      [
                        'Supported revision',
                        (hub.mcp?.supportedVersions || [hub.mcp?.protocolVersion])
                          .filter(Boolean)
                          .join(', '),
                      ],
                      ['Transport', hub.mcp?.transport],
                      [
                        'Authentication',
                        hub.mcp?.auth === 'CRM_BEARER'
                          ? 'Your CRM bearer token; current permissions apply'
                          : hub.mcp?.auth,
                      ],
                    ].map(([label, value]) => (
                      <div key={label}>
                        <dt className="crm-muted mb-1">{label}</dt>
                        <dd className="m-0 break-words">{value || 'Unavailable'}</dd>
                      </div>
                    ))}
                  </dl>
                  <p className="crm-muted text-sm">
                    Tools use the caller’s current company, record sharing, and field access.
                    Mutation tools also require the server’s mutation setting. Custom functions and
                    embedded widgets remain planned capabilities.
                  </p>
                  {admin && (
                    <form className="space-y-4" onSubmit={saveSettings}>
                      <label className="flex items-center gap-3 text-sm">
                        <input
                          type="checkbox"
                          checked={Boolean(settings.enabled)}
                          onChange={(event) =>
                            setSettings((previous) => ({
                              ...previous,
                              enabled: event.target.checked,
                            }))
                          }
                        />
                        Enable MCP connections
                      </label>
                      <label className="flex items-center gap-3 text-sm">
                        <input
                          type="checkbox"
                          checked={Boolean(settings.mutationsEnabled)}
                          onChange={(event) =>
                            setSettings((previous) => ({
                              ...previous,
                              mutationsEnabled: event.target.checked,
                            }))
                          }
                        />
                        Allow authorized mutation tools
                      </label>
                      <Button variant="primary" type="submit" disabled={saving}>
                        {saving ? 'Saving…' : 'Save connection settings'}
                      </Button>
                    </form>
                  )}
                </section>
                <section className="crm-card overflow-hidden">
                  <div className="crm-panel">
                    <h2 className="text-base font-medium m-0">Available tool descriptors</h2>
                  </div>
                  {hub.tools?.length ? (
                    <div className="crm-table-scroll">
                      <table className="crm-table">
                        <thead>
                          <tr>
                            <th>Tool</th>
                            <th>Description</th>
                          </tr>
                        </thead>
                        <tbody>
                          {hub.tools.map((tool, index) => (
                            <tr key={tool.name || index}>
                              <td className="font-mono text-xs">
                                {tool.name || tool.title || 'Tool'}
                              </td>
                              <td className="whitespace-normal">
                                {tool.description ||
                                  'See the server tool schema for supported parameters.'}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : (
                    <EmptyState
                      title="No tool descriptors available"
                      description={
                        hub.mcp?.enabled
                          ? 'Refresh to check the server configuration.'
                          : 'Enable MCP connections to see the server’s available tool descriptors.'
                      }
                    />
                  )}
                </section>
                <form className="crm-card crm-panel space-y-4" onSubmit={checkOperation}>
                  <h2 className="text-base font-medium m-0">Check a mutation operation</h2>
                  <label className="crm-label" htmlFor="developer-operation">
                    Operation ID
                  </label>
                  <div className="crm-toolbar">
                    <input
                      className="crm-input max-w-xl"
                      id="developer-operation"
                      placeholder="Operation UUID"
                      value={operationId}
                      pattern="[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"
                      required
                      onChange={(event) => setOperationId(event.target.value.trim())}
                    />
                    <Button type="submit" disabled={saving}>
                      Check status
                    </Button>
                  </div>
                  {operation && (
                    <pre className="crm-muted text-xs whitespace-pre-wrap break-words m-0">
                      {JSON.stringify(operation, null, 2)}
                    </pre>
                  )}
                </form>
              </>
            )}
            {tab === 'variables' && admin && (
              <>
                <div className="crm-toolbar justify-between">
                  <p className="crm-muted text-sm m-0">
                    Secret values are never returned by the server.
                  </p>
                  <Button variant="primary" onClick={() => open(null, 'variables')}>
                    <Plus size={15} />
                    Create variable
                  </Button>
                </div>
                {!hub.capabilities?.secretStorageConfigured && (
                  <div className="crm-notice">
                    Encrypted secret storage is not configured on the server. Plain variables are
                    available; secret creation requires server configuration.
                  </div>
                )}
                <section className="crm-card overflow-hidden">
                  {rows.length ? (
                    <div className="crm-table-scroll">
                      <table className="crm-table">
                        <thead>
                          <tr>
                            <th>Name</th>
                            <th>Value</th>
                            <th>Description</th>
                            <th>Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {rows.map((item) => (
                            <tr key={item.id}>
                              <td>
                                {item.name}
                                <div className="mt-1">
                                  <Badge>{item.secret ? 'Secret' : 'Plain value'}</Badge>
                                </div>
                              </td>
                              <td className="whitespace-pre-wrap max-w-xs break-words">
                                {item.secret
                                  ? item.configured
                                    ? 'Configured · value hidden'
                                    : 'Not configured'
                                  : (item.value ?? '—')}
                              </td>
                              <td className="whitespace-normal">{item.description || '—'}</td>
                              <td>
                                <div className="crm-toolbar">
                                  <Button variant="ghost" onClick={() => open(item, 'variables')}>
                                    Edit
                                  </Button>
                                  <Button
                                    variant="ghost"
                                    onClick={() => setDeleting({ ...item, kind: 'variables' })}
                                  >
                                    Delete
                                  </Button>
                                </div>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : (
                    <EmptyState
                      title="No variables configured"
                      description="Create named configuration values for supported developer tools."
                    />
                  )}
                </section>
              </>
            )}
            {tab === 'queries' && (
              <>
                <section className="crm-card crm-panel space-y-4">
                  <div className="crm-toolbar justify-between">
                    <h2 className="font-serif text-2xl m-0">Query your accessible records</h2>
                    {admin && (
                      <Button onClick={() => open(null, 'queries')}>
                        <Plus size={15} />
                        Save a query
                      </Button>
                    )}
                  </div>
                  <p className="crm-muted text-sm">
                    Use a module, visible fields, typed filters, sort, page, and size. These are
                    structured CRM queries; arbitrary SQL and code are not supported.
                  </p>
                  <p className="crm-muted text-xs">
                    Modules:{' '}
                    {(hub.modules || modules)
                      .map((module) => (typeof module === 'string' ? module : module.key))
                      .filter(Boolean)
                      .join(', ') || 'None available'}
                  </p>
                  <label className="crm-label" htmlFor="developer-query">
                    Query definition (JSON)
                  </label>
                  <textarea
                    id="developer-query"
                    className="crm-input font-mono text-xs"
                    value={query}
                    rows={9}
                    spellCheck={false}
                    onChange={(event) => setQuery(event.target.value)}
                    maxLength={20000}
                  />
                  <Button variant="primary" disabled={saving} onClick={() => execute()}>
                    <Play size={15} />
                    {saving ? 'Running…' : 'Run query'}
                  </Button>
                </section>
                <section className="crm-card overflow-hidden">
                  <div className="crm-panel">
                    <h2 className="text-base font-medium m-0">Saved queries</h2>
                  </div>
                  {rows.length ? (
                    <div className="crm-table-scroll">
                      <table className="crm-table">
                        <thead>
                          <tr>
                            <th>Name</th>
                            <th>Module</th>
                            <th>Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {rows.map((item) => (
                            <tr key={item.id}>
                              <td>{item.name}</td>
                              <td>{item.definition?.module || '—'}</td>
                              <td>
                                <div className="crm-toolbar">
                                  <Button onClick={() => execute(item)} disabled={saving}>
                                    Run
                                  </Button>
                                  <Button
                                    variant="ghost"
                                    onClick={() =>
                                      setQuery(JSON.stringify(item.definition, null, 2))
                                    }
                                  >
                                    Use definition
                                  </Button>
                                  {admin && (
                                    <>
                                      <Button variant="ghost" onClick={() => open(item, 'queries')}>
                                        Edit
                                      </Button>
                                      <Button
                                        variant="ghost"
                                        onClick={() => setDeleting({ ...item, kind: 'queries' })}
                                      >
                                        Delete
                                      </Button>
                                    </>
                                  )}
                                </div>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : (
                    <EmptyState
                      title="No saved queries"
                      description={
                        admin
                          ? 'Save a reusable query definition for your workspace.'
                          : 'Saved query definitions are managed by your administrator.'
                      }
                    />
                  )}
                </section>
                {result && (
                  <>
                    <ResultTable result={result} />
                    <div className="crm-toolbar justify-end">
                      <Button
                        disabled={saving || result.number === 0}
                        onClick={() => execute({ definition: resultDefinition }, result.number - 1)}
                      >
                        Previous results
                      </Button>
                      <Button
                        disabled={saving || result.number + 1 >= result.totalPages}
                        onClick={() => execute({ definition: resultDefinition }, result.number + 1)}
                      >
                        Next results
                      </Button>
                    </div>
                  </>
                )}
              </>
            )}
            {tab === 'usage' && admin && (
              <section className="crm-card overflow-hidden">
                {rows.length ? (
                  <div className="crm-table-scroll">
                    <table className="crm-table">
                      <thead>
                        <tr>
                          <th>When</th>
                          <th>Caller</th>
                          <th>Operation</th>
                          <th>Record</th>
                          <th>Status</th>
                          <th>Duration</th>
                        </tr>
                      </thead>
                      <tbody>
                        {rows.map((item) => (
                          <tr key={item.id}>
                            <td>{displayDateTime(item.createdAt, organization?.timeZone)}</td>
                            <td>
                              #{item.userId}
                              <p className="crm-muted text-xs m-0">{item.channel}</p>
                            </td>
                            <td>{item.operation}</td>
                            <td>
                              {item.module || '—'}
                              {item.recordId ? ' · #' + item.recordId : ''}
                            </td>
                            <td>
                              <Badge>{titleCase(item.status)}</Badge>
                              {item.errorCode && (
                                <p className="crm-muted text-xs m-0 mt-1">{item.errorCode}</p>
                              )}
                            </td>
                            <td>{item.durationMs ?? '—'} ms</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <EmptyState
                    title="No developer usage yet"
                    description="Safe operation metadata appears here after developer requests. Arguments, results, and secret values are excluded."
                  />
                )}
                <div className="crm-pagination">
                  <span className="crm-muted text-xs">
                    Page {page + 1} of {totalPages}
                  </span>
                  <div className="crm-toolbar">
                    <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
                      Previous
                    </Button>
                    <Button
                      disabled={page + 1 >= totalPages}
                      onClick={() => setPage((value) => value + 1)}
                    >
                      Next
                    </Button>
                  </div>
                </div>
              </section>
            )}
          </>
        )
      )}
      <Modal
        open={Boolean(editing)}
        onClose={() => !saving && setEditing(null)}
        title={
          (editing?.id ? 'Edit ' : 'Create ') +
          (editing?.kind === 'variables' ? 'variable' : 'saved query')
        }
        wide={editing?.kind === 'queries'}
      >
        <form className="space-y-5" onSubmit={save}>
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label htmlFor="developer-config-name" className="crm-label">
              Name *
            </label>
            <input
              id="developer-config-name"
              className="crm-input"
              required
              maxLength={100}
              value={form.name || ''}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, name: event.target.value }))
              }
            />
          </div>
          {editing?.kind === 'variables' ? (
            <>
              <div>
                <label htmlFor="developer-variable-description" className="crm-label">
                  Description
                </label>
                <input
                  id="developer-variable-description"
                  className="crm-input"
                  value={form.description || ''}
                  maxLength={1000}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, description: event.target.value }))
                  }
                />
              </div>
              <label className="flex gap-3 items-center text-sm">
                <input
                  type="checkbox"
                  checked={form.secret || false}
                  disabled={!hub?.capabilities?.secretStorageConfigured && !editing?.secret}
                  onChange={(event) =>
                    setForm((previous) => ({
                      ...previous,
                      secret: event.target.checked,
                      value: '',
                    }))
                  }
                />
                Store as an encrypted secret
              </label>
              <div>
                <label htmlFor="developer-variable-value" className="crm-label">
                  {editing?.secret && form.secret ? 'Replacement value (optional)' : 'Value *'}
                </label>
                <input
                  id="developer-variable-value"
                  className="crm-input"
                  type={form.secret ? 'password' : 'text'}
                  autoComplete="new-password"
                  value={form.value || ''}
                  required={!(editing?.secret && form.secret)}
                  maxLength={16000}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, value: event.target.value }))
                  }
                />
                {editing?.secret && form.secret && (
                  <p className="crm-muted text-xs mt-2">
                    Leave blank to preserve the configured secret. Renaming or changing its type
                    requires a replacement value.
                  </p>
                )}
              </div>
            </>
          ) : (
            <div>
              <label htmlFor="developer-saved-definition" className="crm-label">
                Query definition (JSON) *
              </label>
              <textarea
                id="developer-saved-definition"
                className="crm-input font-mono text-xs"
                rows={10}
                required
                value={form.definitionText || ''}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, definitionText: event.target.value }))
                }
                maxLength={20000}
                spellCheck={false}
              />
            </div>
          )}
          <div className="crm-toolbar justify-end">
            <Button onClick={() => setEditing(null)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save configuration'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => !saving && setDeleting(null)}
        title="Delete developer configuration"
      >
        <ErrorMessage>{error}</ErrorMessage>
        <p className="crm-muted">Remove {deleting?.name}? Existing usage history is retained.</p>
        <div className="crm-toolbar justify-end">
          <Button disabled={saving} onClick={() => setDeleting(null)}>
            Cancel
          </Button>
          <Button variant="danger" disabled={saving} onClick={remove}>
            Delete configuration
          </Button>
        </div>
      </Modal>
    </div>
  );
}
