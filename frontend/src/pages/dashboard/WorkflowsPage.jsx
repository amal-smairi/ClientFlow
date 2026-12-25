import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Plus,
  RefreshCw,
  Play,
  Pause,
  Trash2,
  Pencil,
  Workflow,
  Clock3,
  RotateCcw,
} from 'lucide-react';
import {
  CRM_API,
  apiError,
  getAllRules,
  createRule,
  updateRule,
  deleteRule,
  toggleRule,
  getWorkflowLogs,
} from '../../services/api';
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
import { isAdmin, titleCase } from '../../lib/crm';

const newForm = () => ({
  name: '',
  description: '',
  entityType: 'LEAD',
  triggerEvent: 'CREATED',
  actionType: 'SEND_NOTIFICATION',
  active: true,
  delaySeconds: 0,
  join: 'AND',
  conditions: [],
  recipientUserId: '{{assignedTo}}',
  title: '',
  message: '',
  to: '{{email}}',
  subject: '',
  body: '',
  url: '',
});
const operators = [
  'EQ',
  'NE',
  'GT',
  'GTE',
  'LT',
  'LTE',
  'CONTAINS',
  'STARTS_WITH',
  'IN',
  'IS_EMPTY',
  'IS_NOT_EMPTY',
];
const conditionValue = (condition) =>
  ['IS_EMPTY', 'IS_NOT_EMPTY'].includes(condition.operator)
    ? null
    : condition.type === 'NUMBER'
      ? Number(condition.value)
      : condition.type === 'BOOLEAN'
        ? condition.value === 'true'
        : condition.operator === 'IN'
          ? condition.value.split(',').map((value) => value.trim())
          : condition.value;
export default function WorkflowsPage() {
  const { user, modules } = useWorkspace();
  const [rules, setRules] = useState([]);
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [tab, setTab] = useState('rules');
  const [editing, setEditing] = useState(undefined);
  const [form, setForm] = useState(newForm);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(null);
  const [busy, setBusy] = useState('');
  const [invalidLegacy, setInvalidLegacy] = useState(false);
  const admin = isAdmin(user);
  const load = useCallback(async () => {
    if (!admin) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    try {
      const [ruleData, logData] = await Promise.all([getAllRules(), getWorkflowLogs()]);
      setRules(Array.isArray(ruleData) ? ruleData : ruleData.content || []);
      setLogs(Array.isArray(logData) ? logData : logData.content || []);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [admin]);
  useEffect(() => {
    load();
  }, [load]);
  const entityModule = useMemo(
    () =>
      modules.find(
        (module) =>
          module.key ===
          {
            LEAD: 'leads',
            DEAL: 'deals',
            CONTACT: 'contacts',
            CUSTOMER: 'contacts',
            ACCOUNT: 'accounts',
            ACTIVITY: 'tasks',
            CAMPAIGN: 'campaigns',
            TICKET: 'cases',
          }[form.entityType],
      ),
    [modules, form.entityType],
  );
  const open = (rule) => {
    const next = { ...newForm(), ...(rule || {}) };
    let invalid = false;
    if (rule?.conditionExpression) {
      try {
        const tree = JSON.parse(rule.conditionExpression);
        const conditions = tree.conditions || [tree];
        next.join = tree.conditions ? tree.operator : 'AND';
        next.conditions = conditions.map((condition) => ({
          ...condition,
          type: condition.type || 'AUTO',
          value: Array.isArray(condition.value)
            ? condition.value.join(', ')
            : String(condition.value ?? ''),
        }));
        if (conditions.some((condition) => condition.conditions)) invalid = true;
      } catch {
        invalid = true;
      }
    }
    if (rule?.actionParams) {
      try {
        Object.assign(next, JSON.parse(rule.actionParams));
      } catch {
        invalid = true;
      }
    }
    setForm(next);
    setInvalidLegacy(invalid);
    setEditing(rule || null);
    setError('');
  };
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const conditionExpression = form.conditions.length
        ? JSON.stringify({
            operator: form.join,
            conditions: form.conditions.map((condition) => ({
              ...condition,
              value: conditionValue(condition),
            })),
          })
        : '';
      const actionParams =
        form.actionType === 'SEND_NOTIFICATION'
          ? { recipientUserId: form.recipientUserId, title: form.title, message: form.message }
          : form.actionType === 'SEND_EMAIL'
            ? { to: form.to, subject: form.subject, body: form.body }
            : { url: form.url };
      if (Number(form.delaySeconds) > 0) actionParams.delaySeconds = Number(form.delaySeconds);
      const payload = {
        name: form.name,
        description: form.description,
        entityType: form.entityType,
        triggerEvent: form.triggerEvent,
        conditionExpression,
        actionType: form.actionType,
        actionParams: JSON.stringify(actionParams),
        active: form.active,
      };
      if (editing?.id) await updateRule(editing.id, payload);
      else await createRule(payload);
      setEditing(undefined);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const toggle = async (rule) => {
    setBusy(rule.id);
    try {
      await toggleRule(rule.id);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy('');
    }
  };
  const remove = async () => {
    setSaving(true);
    try {
      await deleteRule(deleting.id);
      setDeleting(null);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const retry = async (log) => {
    setBusy(log.id);
    try {
      await CRM_API.post('/workflows/executions/' + log.id + '/retry');
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy('');
    }
  };
  if (!admin)
    return (
      <div className="crm-page">
        <PageHeader title="Automation" />
        <ErrorMessage>
          Only a workspace administrator can configure automation and review execution logs.
        </ErrorMessage>
      </div>
    );
  return (
    <div className="crm-page">
      <PageHeader
        title="Let the routine take care of itself."
        description="Define when a workflow runs, the conditions it checks, and the action it performs."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button variant="primary" onClick={() => open(null)}>
          <Plus size={15} />
          Create workflow
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      <div className="crm-tabs" role="tablist" aria-label="Automation views">
        {[
          ['rules', 'Workflow rules', Workflow],
          ['logs', 'Execution history', Clock3],
        ].map(([key, label, Icon]) => (
          <button
            type="button"
            role="tab"
            className="crm-tab flex items-center gap-2"
            key={key}
            aria-selected={tab === key}
            onClick={() => setTab(key)}
          >
            <Icon size={16} />
            {label}
          </button>
        ))}
      </div>
      {loading ? (
        <Loading />
      ) : tab === 'rules' ? (
        rules.length ? (
          <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-5">
            {rules.map((rule) => (
              <section key={rule.id} className="crm-card crm-panel">
                <div className="flex justify-between gap-4 mb-4">
                  <span
                    className="p-3 rounded-2xl"
                    style={{ background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }}
                  >
                    <Workflow size={20} />
                  </span>
                  <div className="crm-toolbar">
                    <IconButton label={'Edit ' + rule.name} onClick={() => open(rule)}>
                      <Pencil size={16} />
                    </IconButton>
                    <IconButton
                      label={(rule.active ? 'Pause ' : 'Activate ') + rule.name}
                      disabled={busy === rule.id}
                      onClick={() => toggle(rule)}
                    >
                      {rule.active ? <Pause size={16} /> : <Play size={16} />}
                    </IconButton>
                    <IconButton label={'Delete ' + rule.name} onClick={() => setDeleting(rule)}>
                      <Trash2 size={16} />
                    </IconButton>
                  </div>
                </div>
                <h2 className="font-medium text-base mb-2">{rule.name}</h2>
                <p className="crm-muted text-sm">
                  {rule.description ||
                    titleCase(rule.entityType) + ' · ' + titleCase(rule.triggerEvent)}
                </p>
                <div className="flex flex-wrap gap-2">
                  <Badge accent={rule.active}>{rule.active ? 'Active' : 'Paused'}</Badge>
                  <Badge>{titleCase(rule.actionType)}</Badge>
                </div>
              </section>
            ))}
          </div>
        ) : (
          <div className="crm-card">
            <EmptyState
              title="Your first workflow starts here"
              description="Automate a notification, email, or approved webhook when a record changes."
              action={
                <Button variant="primary" onClick={() => open(null)}>
                  Create workflow
                </Button>
              }
            />
          </div>
        )
      ) : (
        <section className="crm-card overflow-hidden">
          {logs.length ? (
            <div className="crm-table-scroll">
              <table className="crm-table">
                <thead>
                  <tr>
                    <th>Workflow</th>
                    <th>Trigger</th>
                    <th>Result</th>
                    <th>Recorded</th>
                    <th>Details</th>
                    <th>
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {logs.map((log) => (
                    <tr key={log.id}>
                      <td>{log.ruleName || 'Workflow #' + log.ruleId}</td>
                      <td>
                        {titleCase(log.entityType)} #{log.entityId} · {titleCase(log.triggerEvent)}
                      </td>
                      <td>
                        <Badge accent={['SUCCESS', 'SANDBOX_VALIDATED'].includes(log.status)}>
                          {titleCase(log.status)}
                        </Badge>
                      </td>
                      <td>
                        {log.executedAt || log.createdAt
                          ? new Date(log.executedAt || log.createdAt).toLocaleString()
                          : '—'}
                      </td>
                      <td className="crm-muted max-w-xs break-words">
                        {log.outputData || log.errorMessage || '—'}
                      </td>
                      <td>
                        {log.status === 'FAILED' && (
                          <IconButton
                            label="Retry failed execution"
                            disabled={busy === log.id}
                            onClick={() => retry(log)}
                          >
                            <RotateCcw size={16} />
                          </IconButton>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState
              title="No execution history"
              description="Published workflows appear here when a matching record event is processed."
            />
          )}
        </section>
      )}
      <Modal
        open={editing !== undefined}
        onClose={() => !saving && setEditing(undefined)}
        title={editing?.id ? 'Edit workflow' : 'Create workflow'}
        wide
      >
        <form onSubmit={submit} className="space-y-6">
          <ErrorMessage>{error}</ErrorMessage>
          {invalidLegacy && (
            <ErrorMessage>
              This rule uses a condition or action format that the visual editor cannot safely
              modify. Rebuild its conditions before saving.
              <button
                type="button"
                className="underline block mt-2"
                onClick={() => {
                  setInvalidLegacy(false);
                  setForm((previous) => ({ ...previous, conditions: [] }));
                }}
              >
                Replace with new conditions
              </button>
            </ErrorMessage>
          )}
          <div className="crm-form-grid">
            <div>
              <label htmlFor="workflow-name" className="crm-label">
                Workflow name *
              </label>
              <input
                id="workflow-name"
                className="crm-input"
                value={form.name}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, name: event.target.value }))
                }
                required
                maxLength={150}
              />
            </div>
            <div>
              <label htmlFor="workflow-module" className="crm-label">
                Module
              </label>
              <select
                id="workflow-module"
                className="crm-input"
                value={form.entityType}
                onChange={(event) =>
                  setForm((previous) => ({
                    ...previous,
                    entityType: event.target.value,
                    conditions: [],
                  }))
                }
              >
                {[
                  'LEAD',
                  'CONTACT',
                  'CUSTOMER',
                  'ACCOUNT',
                  'DEAL',
                  'ACTIVITY',
                  'CAMPAIGN',
                  'TICKET',
                ].map((value) => (
                  <option value={value} key={value}>
                    {titleCase(value)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="workflow-event" className="crm-label">
                Run when
              </label>
              <select
                id="workflow-event"
                className="crm-input"
                value={form.triggerEvent}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, triggerEvent: event.target.value }))
                }
              >
                {['CREATED', 'UPDATED', 'STATUS_CHANGED', 'ASSIGNED'].map((value) => (
                  <option key={value} value={value}>
                    {titleCase(value)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="workflow-description" className="crm-label">
                Description
              </label>
              <input
                id="workflow-description"
                className="crm-input"
                value={form.description}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, description: event.target.value }))
                }
              />
            </div>
          </div>
          <section className="rounded-2xl border p-4" style={{ borderColor: 'var(--crm-border)' }}>
            <div className="flex justify-between items-center gap-3 mb-4">
              <h3 className="text-sm font-medium m-0">Conditions</h3>
              <select
                className="crm-input w-auto text-xs"
                aria-label="Condition matching"
                value={form.join}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, join: event.target.value }))
                }
              >
                <option value="AND">Match all</option>
                <option value="OR">Match any</option>
              </select>
            </div>
            {!form.conditions.length && (
              <p className="crm-muted text-sm">Run for every matching event.</p>
            )}
            <div className="space-y-3">
              {form.conditions.map((condition, index) => (
                <div key={index} className="grid grid-cols-[1fr_1fr_1fr_auto] gap-2">
                  <select
                    className="crm-input"
                    aria-label={'Condition ' + (index + 1) + ' field'}
                    value={condition.field}
                    required
                    onChange={(event) =>
                      setForm((previous) => ({
                        ...previous,
                        conditions: previous.conditions.map((item, itemIndex) =>
                          itemIndex === index ? { ...item, field: event.target.value } : item,
                        ),
                      }))
                    }
                  >
                    <option value="">Select field</option>
                    {(entityModule?.fields || []).map((field) => (
                      <option key={field.key} value={field.key}>
                        {field.label}
                      </option>
                    ))}
                    {condition.field &&
                      !entityModule?.fields?.some((field) => field.key === condition.field) && (
                        <option value={condition.field}>{condition.field}</option>
                      )}
                  </select>
                  <select
                    className="crm-input"
                    aria-label={'Condition ' + (index + 1) + ' operator'}
                    value={condition.operator}
                    onChange={(event) =>
                      setForm((previous) => ({
                        ...previous,
                        conditions: previous.conditions.map((item, itemIndex) =>
                          itemIndex === index ? { ...item, operator: event.target.value } : item,
                        ),
                      }))
                    }
                  >
                    {operators.map((operator) => (
                      <option key={operator} value={operator}>
                        {titleCase(operator)}
                      </option>
                    ))}
                  </select>
                  <div>
                    <input
                      className="crm-input"
                      aria-label={'Condition ' + (index + 1) + ' value'}
                      value={condition.value}
                      disabled={condition.operator.startsWith('IS_')}
                      onChange={(event) =>
                        setForm((previous) => ({
                          ...previous,
                          conditions: previous.conditions.map((item, itemIndex) =>
                            itemIndex === index ? { ...item, value: event.target.value } : item,
                          ),
                        }))
                      }
                    />
                    <select
                      className="mt-1 text-xs w-full bg-transparent"
                      aria-label={'Condition ' + (index + 1) + ' value type'}
                      value={condition.type}
                      onChange={(event) =>
                        setForm((previous) => ({
                          ...previous,
                          conditions: previous.conditions.map((item, itemIndex) =>
                            itemIndex === index ? { ...item, type: event.target.value } : item,
                          ),
                        }))
                      }
                    >
                      {['AUTO', 'STRING', 'NUMBER', 'DATE', 'BOOLEAN'].map((type) => (
                        <option value={type} key={type}>
                          {titleCase(type)}
                        </option>
                      ))}
                    </select>
                  </div>
                  <IconButton
                    label={'Remove condition ' + (index + 1)}
                    onClick={() =>
                      setForm((previous) => ({
                        ...previous,
                        conditions: previous.conditions.filter(
                          (_, itemIndex) => itemIndex !== index,
                        ),
                      }))
                    }
                  >
                    <Trash2 size={15} />
                  </IconButton>
                </div>
              ))}
            </div>
            <Button
              className="mt-3"
              onClick={() =>
                setForm((previous) => ({
                  ...previous,
                  conditions: [
                    ...previous.conditions,
                    { field: '', operator: 'EQ', type: 'AUTO', value: '' },
                  ],
                }))
              }
            >
              <Plus size={14} />
              Add condition
            </Button>
          </section>
          <div className="crm-form-grid">
            <div>
              <label htmlFor="workflow-action" className="crm-label">
                Action
              </label>
              <select
                id="workflow-action"
                className="crm-input"
                value={form.actionType}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, actionType: event.target.value }))
                }
              >
                <option value="SEND_NOTIFICATION">Send notification</option>
                <option value="SEND_EMAIL">Send email</option>
                <option value="WEBHOOK">Send approved webhook</option>
              </select>
            </div>
            <div>
              <label htmlFor="workflow-delay" className="crm-label">
                Delay (seconds)
              </label>
              <input
                id="workflow-delay"
                className="crm-input"
                type="number"
                min="0"
                max="31536000"
                value={form.delaySeconds}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, delaySeconds: event.target.value }))
                }
              />
            </div>
            {(form.actionType === 'SEND_NOTIFICATION'
              ? [
                  ['recipientUserId', 'Recipient user ID or {{assignedTo}}'],
                  ['title', 'Notification title'],
                  ['message', 'Message'],
                ]
              : form.actionType === 'SEND_EMAIL'
                ? [
                    ['to', 'Recipient email or {{email}}'],
                    ['subject', 'Email subject'],
                    ['body', 'Email body'],
                  ]
                : [['url', 'Approved destination URL']]
            ).map(([key, label]) => (
              <div className={['message', 'body'].includes(key) ? 'crm-span-all' : ''} key={key}>
                <label className="crm-label" htmlFor={'action-' + key}>
                  {label} *
                </label>
                {['message', 'body'].includes(key) ? (
                  <textarea
                    id={'action-' + key}
                    className="crm-input"
                    rows="4"
                    required
                    value={form[key]}
                    onChange={(event) =>
                      setForm((previous) => ({ ...previous, [key]: event.target.value }))
                    }
                  />
                ) : (
                  <input
                    id={'action-' + key}
                    className="crm-input"
                    required
                    value={form[key]}
                    onChange={(event) =>
                      setForm((previous) => ({ ...previous, [key]: event.target.value }))
                    }
                  />
                )}
              </div>
            ))}
          </div>
          <p className="crm-muted text-xs">
            Record fields can be inserted with a placeholder such as {'{{firstName}}'}. Email and
            webhook delivery use the organization’s configured connection mode.
          </p>
          <div className="flex justify-between items-center gap-4">
            <label className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={form.active}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, active: event.target.checked }))
                }
              />
              Activate workflow
            </label>
            <div className="crm-toolbar">
              <Button onClick={() => setEditing(undefined)} disabled={saving}>
                Cancel
              </Button>
              <Button variant="primary" type="submit" disabled={saving || invalidLegacy}>
                {saving ? 'Saving…' : 'Save workflow'}
              </Button>
            </div>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => setDeleting(null)}
        title="Delete workflow"
        footer={
          <>
            <Button onClick={() => setDeleting(null)}>Cancel</Button>
            <Button variant="danger" disabled={saving} onClick={remove}>
              Delete workflow
            </Button>
          </>
        }
      >
        <p>Delete {deleting?.name}? Existing execution history will remain available.</p>
      </Modal>
    </div>
  );
}
