import { useCallback, useEffect, useState } from 'react';
import { Plus, RefreshCw, Trash2 } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  IconButton,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { normalizePage, titleCase } from '../../lib/crm';
const fieldTypes = [
  'text',
  'textarea',
  'email',
  'tel',
  'url',
  'select',
  'boolean',
  'number',
  'currency',
  'date',
  'datetime',
  'user',
  'account',
  'contact',
  'json',
];
const navigationGroups = [
  'Sales',
  'Marketing',
  'Support',
  'Activities',
  'Inventory',
  'Custom',
  'Automation',
  'Customization',
];
export default function ModuleBuilderPage() {
  const { modules, refreshMetadata, loadWorkspace } = useWorkspace();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState('');
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [saving, setSaving] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({});
  const [core, setCore] = useState(false);
  const [archive, setArchive] = useState(null);
  const [versions, setVersions] = useState(null);
  const [advanced, setAdvanced] = useState(false);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setResult(
        normalizePage(
          (
            await CRM_API.get('/platform/metadata/modules', {
              params: { page, size: 20, status: status || undefined },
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
  }, [page, status]);
  useEffect(() => {
    load();
  }, [load]);
  const open = (item) => {
    const definition = item?.definition || {
      key: 'x-new-module',
      label: 'New module',
      group: 'Custom',
      permission: 'CUSTOMERS',
      fields: [{ key: 'name', label: 'Name', type: 'text', required: true }],
    };
    setEditing(item || {});
    setCore(Boolean(item?.coreOverlay));
    setForm({
      ...structuredClone(definition),
      fields: definition.fields.map((field) => ({
        ...field,
        optionsText: (field.options || []).join('\n'),
      })),
      layoutsText: JSON.stringify(definition.layouts || [], null, 2),
      viewsText: JSON.stringify(definition.views || [], null, 2),
      rulesText: JSON.stringify(definition.validationRules || [], null, 2),
    });
    setAdvanced(false);
    setError('');
  };
  const setField = (index, key, value) =>
    setForm((previous) => ({
      ...previous,
      fields: previous.fields.map((field, item) =>
        item === index ? { ...field, [key]: value } : field,
      ),
    }));
  const publishedKeys = new Set(
    editing?.publishedDefinition?.fields?.map((field) => field.key) || [],
  );
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const { layoutsText, viewsText, rulesText, ...definition } = form;
      definition.layouts = JSON.parse(layoutsText);
      definition.views = JSON.parse(viewsText);
      definition.validationRules = JSON.parse(rulesText);
      definition.fields = definition.fields.map(({ optionsText, ...field }) => ({
        ...field,
        options:
          field.type === 'select'
            ? (optionsText || '')
                .split('\n')
                .map((option) => option.trim())
                .filter(Boolean)
            : undefined,
        referenceModule: { user: 'users', account: 'accounts', contact: 'contacts' }[field.type],
      }));
      if (editing.key)
        await CRM_API.put('/platform/metadata/modules/' + encodeURIComponent(editing.key), {
          definition,
          version: editing.version,
        });
      else await CRM_API.post('/platform/metadata/modules', { definition });
      setEditing(null);
      await load();
      setNotice('Module draft saved. Publish it to activate an eligible custom module.');
    } catch (failure) {
      setError(apiError(failure, 'The module definition could not be saved.'));
    } finally {
      setSaving(false);
    }
  };
  const mutate = async (item, action) => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post(
        '/platform/metadata/modules/' + encodeURIComponent(item.key) + '/' + action,
        { version: item.version },
      );
      setArchive(null);
      await load();
      await (refreshMetadata ? refreshMetadata() : loadWorkspace());
      setNotice(
        action === 'publish'
          ? 'Version published. Runtime and configuration status are shown on the module.'
          : 'Module archived. Stored records and published history are retained.',
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const history = async (item) => {
    setError('');
    try {
      const data = (
        await CRM_API.get(
          '/platform/metadata/modules/' + encodeURIComponent(item.key) + '/versions',
        )
      ).data;
      setVersions({ name: item.label, items: Array.isArray(data) ? data : data.content || [] });
    } catch (failure) {
      setError(apiError(failure));
    }
  };
  const chooseCore = (enabled) => {
    setCore(enabled);
    const base = modules.find((module) => !module.key.startsWith('x-'));
    setForm((previous) => ({
      ...previous,
      key: enabled ? base?.key || 'leads' : 'x-new-module',
      label: enabled ? base?.label || 'Leads' : 'New module',
      group: enabled ? base?.group || 'Sales' : 'Custom',
      permission: enabled ? base?.permission || 'CUSTOMERS' : 'CUSTOMERS',
      fields: enabled ? [] : [{ key: 'name', label: 'Name', type: 'text', required: true }],
    }));
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="Modules & customization"
        description="Draft, publish, and version custom module schemas."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button variant="primary" onClick={() => open()}>
          <Plus size={15} />
          Create module definition
        </Button>
      </PageHeader>
      <ErrorMessage retry={!editing ? load : undefined}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <label className="max-w-xs">
        <span className="sr-only">Module definition status</span>
        <select
          className="crm-select"
          value={status}
          onChange={(event) => {
            setStatus(event.target.value);
            setPage(0);
          }}
        >
          <option value="">All statuses</option>
          {['DRAFT', 'PUBLISHED', 'ARCHIVED'].map((value) => (
            <option key={value}>{value}</option>
          ))}
        </select>
      </label>
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading label="Loading module definitions…" />
        ) : result.content.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Module</th>
                  <th>Definition</th>
                  <th>Runtime</th>
                  <th>Version</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {result.content.map((item) => (
                  <tr key={item.key}>
                    <td>
                      <p className="font-medium mb-1">{item.label}</p>
                      <span className="crm-muted text-xs">{item.key}</span>
                    </td>
                    <td>
                      <Badge>{titleCase(item.status)}</Badge>
                      {item.coreOverlay && (
                        <p className="crm-muted text-xs mt-2 mb-0">Core overlay</p>
                      )}
                    </td>
                    <td>
                      <Badge>{titleCase(item.runtimeStatus)}</Badge>
                      <p className="crm-muted text-xs mt-2 mb-0">
                        Layouts and saved-view definitions: configuration only
                      </p>
                    </td>
                    <td>{item.publishedVersion || 'Unpublished'}</td>
                    <td>
                      <div className="crm-toolbar">
                        <Button variant="ghost" onClick={() => open(item)}>
                          Edit draft
                        </Button>
                        <Button variant="ghost" onClick={() => history(item)}>
                          Versions
                        </Button>
                        <Button
                          variant="ghost"
                          onClick={() => mutate(item, 'publish')}
                          disabled={saving}
                        >
                          Publish
                        </Button>
                        {item.status !== 'ARCHIVED' && (
                          <Button variant="ghost" onClick={() => setArchive(item)}>
                            Archive
                          </Button>
                        )}
                        {item.runtimeStatus === 'IMPLEMENTED' && (
                          <Button to={'/dashboard/' + item.key}>Open module</Button>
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
              title="Give your work its own space."
              description="Create an x-* custom module with a required Name field, then publish a validated version."
            />
          )
        )}
        <div className="crm-pagination">
          <span className="crm-muted text-xs">
            {result.totalElements} definitions · Page {page + 1} of {result.totalPages}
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
        title={editing?.key ? 'Edit module draft' : 'Create module definition'}
        wide
      >
        <form className="space-y-5" onSubmit={save}>
          <ErrorMessage>{error}</ErrorMessage>
          {!editing?.key && (
            <label className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={core}
                onChange={(event) => chooseCore(event.target.checked)}
              />
              Plan additions to an existing core module
            </label>
          )}
          {core && (
            <div className="crm-notice">
              Core overlays save additional field definitions only. They do not add live fields to
              existing core records. Their runtime remains metadata only.
            </div>
          )}
          <div className="crm-form-grid">
            <div>
              <label className="crm-label" htmlFor="schema-key">
                Module key *
              </label>
              {core && !editing?.key ? (
                <select
                  id="schema-key"
                  className="crm-input"
                  value={form.key || 'leads'}
                  onChange={(event) => {
                    const module = modules.find((module) => module.key === event.target.value);
                    setForm((previous) => ({
                      ...previous,
                      key: module.key,
                      label: module.label,
                      group: module.group,
                      permission: module.permission,
                    }));
                  }}
                >
                  {modules
                    .filter((module) => !module.key.startsWith('x-'))
                    .map((module) => (
                      <option key={module.key} value={module.key}>
                        {module.label}
                      </option>
                    ))}
                </select>
              ) : (
                <input
                  id="schema-key"
                  className="crm-input"
                  required
                  pattern={core ? undefined : 'x-[a-z][a-z0-9-]*'}
                  readOnly={Boolean(editing?.key)}
                  value={form.key || ''}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, key: event.target.value.toLowerCase() }))
                  }
                />
              )}
              <p className="crm-muted text-xs mt-2">
                Custom keys start with x-, for example x-projects.
              </p>
            </div>
            <div>
              <label className="crm-label" htmlFor="schema-label">
                Module label *
              </label>
              <input
                id="schema-label"
                className="crm-input"
                required
                maxLength={100}
                value={form.label || ''}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, label: event.target.value }))
                }
              />
            </div>
            <div>
              <label className="crm-label" htmlFor="schema-group">
                Navigation group
              </label>
              <select
                id="schema-group"
                className="crm-input"
                required
                value={form.group || ''}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, group: event.target.value }))
                }
              >
                {navigationGroups.map((group) => (
                  <option key={group}>{group}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="crm-label" htmlFor="schema-permission">
                Permission family
              </label>
              <select
                id="schema-permission"
                className="crm-input"
                value={form.permission || 'CUSTOMERS'}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, permission: event.target.value }))
                }
              >
                {['CUSTOMERS', 'DEALS', 'CAMPAIGNS', 'TICKETS'].map((value) => (
                  <option key={value}>{value}</option>
                ))}
              </select>
              <p className="crm-muted text-xs mt-2">
                This family controls module access. Record sharing and field policies still apply.
              </p>
            </div>
          </div>
          <section>
            <div className="crm-toolbar justify-between mb-4">
              <h3 className="font-medium text-sm m-0">
                {core ? 'Additional field definitions' : 'Record fields'}
              </h3>
              <Button
                onClick={() =>
                  setForm((previous) => ({
                    ...previous,
                    fields: [
                      ...previous.fields,
                      {
                        key: 'field' + (previous.fields.length + 1),
                        label: 'New field',
                        type: 'text',
                        required: false,
                      },
                    ],
                  }))
                }
                disabled={form.fields?.length >= 50}
              >
                <Plus size={14} />
                Add field
              </Button>
            </div>
            <div className="crm-table-scroll">
              <table className="crm-table">
                <thead>
                  <tr>
                    <th>Key</th>
                    <th>Label</th>
                    <th>Type</th>
                    <th>Required</th>
                    <th>Options / reference</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {form.fields?.map((field, index) => (
                    <tr key={index}>
                      <td>
                        <input
                          className="crm-input min-w-[130px]"
                          aria-label={'Field ' + (index + 1) + ' key'}
                          required
                          pattern="[a-z][a-zA-Z0-9]*"
                          readOnly={publishedKeys.has(field.key) || (!core && field.key === 'name')}
                          value={field.key}
                          onChange={(event) => setField(index, 'key', event.target.value)}
                        />
                      </td>
                      <td>
                        <input
                          className="crm-input min-w-[150px]"
                          aria-label={'Field ' + (index + 1) + ' label'}
                          required
                          maxLength={100}
                          value={field.label}
                          onChange={(event) => setField(index, 'label', event.target.value)}
                        />
                      </td>
                      <td>
                        <select
                          className="crm-select"
                          aria-label={'Field ' + (index + 1) + ' type'}
                          value={field.type}
                          disabled={publishedKeys.has(field.key)}
                          onChange={(event) => setField(index, 'type', event.target.value)}
                        >
                          {(field.key === 'name'
                            ? ['text', 'email', 'tel', 'url', 'select']
                            : fieldTypes
                          ).map((value) => (
                            <option key={value}>{value}</option>
                          ))}
                        </select>
                      </td>
                      <td>
                        <input
                          type="checkbox"
                          aria-label={'Field ' + (index + 1) + ' required'}
                          checked={field.required || false}
                          disabled={!core && field.key === 'name'}
                          onChange={(event) => setField(index, 'required', event.target.checked)}
                        />
                      </td>
                      <td>
                        {field.type === 'select' ? (
                          <textarea
                            className="crm-input min-w-[160px]"
                            aria-label={'Options for ' + field.label}
                            rows={3}
                            placeholder="One option per line"
                            value={field.optionsText ?? (field.options || []).join('\n')}
                            onChange={(event) => setField(index, 'optionsText', event.target.value)}
                          />
                        ) : ['user', 'account', 'contact'].includes(field.type) ? (
                          <span className="crm-muted text-xs">Existing {field.type} record</span>
                        ) : (
                          <span className="crm-muted text-xs">
                            {field.min !== undefined ? 'Min ' + field.min : ''}
                            {field.max !== undefined ? ' Max ' + field.max : ''}
                          </span>
                        )}
                      </td>
                      <td>
                        <IconButton
                          label={'Remove field ' + (index + 1)}
                          disabled={publishedKeys.has(field.key) || (!core && field.key === 'name')}
                          onClick={() =>
                            setForm((previous) => ({
                              ...previous,
                              fields: previous.fields.filter((_, item) => item !== index),
                            }))
                          }
                        >
                          <Trash2 size={15} />
                        </IconButton>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="crm-muted text-xs mt-3">
              Published field keys and types cannot be changed or removed. Supported built-in field
              validation runs when records are saved.
            </p>
          </section>
          <div>
            <Button onClick={() => setAdvanced((value) => !value)}>
              {advanced ? 'Hide' : 'Show'} advanced configuration
            </Button>
            {advanced && (
              <div className="space-y-4 mt-4">
                {[
                  ['layoutsText', 'Layout definitions (configuration only)'],
                  ['viewsText', 'Saved-view definitions (configuration only)'],
                  ['rulesText', 'Validation rule definitions'],
                ].map(([key, label]) => (
                  <div key={key}>
                    <label className="crm-label" htmlFor={key}>
                      {label}
                    </label>
                    <textarea
                      id={key}
                      className="crm-input font-mono text-xs"
                      rows={5}
                      value={form[key] || '[]'}
                      onChange={(event) =>
                        setForm((previous) => ({ ...previous, [key]: event.target.value }))
                      }
                      spellCheck={false}
                    />
                  </div>
                ))}
              </div>
            )}
          </div>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setEditing(null)} disabled={saving}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" disabled={saving}>
              {saving ? 'Saving…' : 'Save draft'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(archive)}
        onClose={() => !saving && setArchive(null)}
        title="Archive module definition"
      >
        <p className="crm-muted mb-5">
          Archive “{archive?.label}”? Its runtime will be unavailable. Stored records and version
          history are retained.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setArchive(null)} disabled={saving}>
            Keep module
          </Button>
          <Button variant="danger" onClick={() => mutate(archive, 'archive')} disabled={saving}>
            {saving ? 'Archiving…' : 'Archive module'}
          </Button>
        </div>
      </Modal>
      <Modal
        open={Boolean(versions)}
        onClose={() => setVersions(null)}
        title={'Version history · ' + versions?.name}
        wide
      >
        <div className="space-y-4">
          {versions?.items?.map((version, index) => (
            <details className="crm-card crm-panel" key={version.id || index}>
              <summary className="cursor-pointer">
                Version {version.publishedVersion || version.version || index + 1}
              </summary>
              <pre className="text-xs whitespace-pre-wrap break-words mt-4">
                {JSON.stringify(version, null, 2)}
              </pre>
            </details>
          ))}
        </div>
      </Modal>
    </div>
  );
}
