import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Plus, Trash2 } from 'lucide-react';
import { CRM_API, apiError } from '../services/api';
import { Button, ErrorMessage, Loading, Modal, Badge } from './ui/Primitives';
import { titleCase } from '../lib/crm';
import { localDateTimeInput, displayDateTime } from '../lib/dates';
import { defaultQueueColumns, optionValue, prepareQueueCondition } from '../lib/workqueue';

const copy = (value) => JSON.parse(JSON.stringify(value ?? null));
const editableFields = (module) =>
  (module?.fields || []).filter(
    (field) =>
      !['json', 'lineItems', 'user', 'account', 'contact', 'pipeline'].includes(field.type) &&
      !['assignedTo', 'createdBy'].includes(field.key),
  );
const leaf = (module) => ({
  field: editableFields(module)[0]?.key || '',
  operator: 'EQ',
  value: '',
});
const operators = [
  ['EQ', 'is'],
  ['NE', 'is not'],
  ['CONTAINS', 'contains'],
  ['GT', 'greater than'],
  ['GTE', 'at least'],
  ['LT', 'less than'],
  ['LTE', 'at most'],
  ['IS_EMPTY', 'is empty'],
  ['IS_NOT_EMPTY', 'is not empty'],
];

export function WorkqueueConditionEditor({ value, onChange, module, timeZone, depth = 0 }) {
  const fields = editableFields(module);
  if (!value)
    return (
      <Button disabled={!fields.length} onClick={() => onChange(leaf(module))}>
        <Plus size={14} />
        Add condition
      </Button>
    );
  if (
    typeof value !== 'object' ||
    typeof value.operator !== 'string' ||
    (['AND', 'OR'].includes(value.operator) && !Array.isArray(value.conditions))
  )
    return (
      <div className="space-y-2">
        <ErrorMessage>This filter needs to be rebuilt.</ErrorMessage>
        <Button onClick={() => onChange(null)}>Clear invalid filter</Button>
      </div>
    );
  if (['AND', 'OR'].includes(value.operator))
    return (
      <div
        className="rounded-2xl border p-3 space-y-3"
        style={{ borderColor: 'var(--crm-border)' }}
      >
        <div className="flex items-center gap-2 flex-wrap">
          <select
            className="crm-input max-w-[180px]"
            aria-label="Condition matching"
            value={value.operator}
            onChange={(event) => onChange({ ...value, operator: event.target.value })}
          >
            <option value="AND">Match all conditions</option>
            <option value="OR">Match any condition</option>
          </select>
          <Button variant="ghost" onClick={() => onChange(null)}>
            Remove group
          </Button>
        </div>
        {value.conditions.map((child, index) => (
          <WorkqueueConditionEditor
            key={index}
            module={module}
            timeZone={timeZone}
            depth={depth + 1}
            value={child}
            onChange={(next) => {
              const conditions = value.conditions
                .map((item, position) => (position === index ? next : item))
                .filter(Boolean);
              onChange(conditions.length ? { ...value, conditions } : null);
            }}
          />
        ))}
        <div className="crm-toolbar">
          <Button
            disabled={!fields.length}
            onClick={() => onChange({ ...value, conditions: [...value.conditions, leaf(module)] })}
          >
            <Plus size={14} />
            Add condition
          </Button>
          {depth < 3 && (
            <Button
              disabled={!fields.length}
              onClick={() =>
                onChange({
                  ...value,
                  conditions: [
                    ...value.conditions,
                    { operator: 'AND', conditions: [leaf(module)] },
                  ],
                })
              }
            >
              Add group
            </Button>
          )}
        </div>
      </div>
    );
  const field = module?.fields?.find((item) => item.key === value.field);
  const inputValue =
    field?.type === 'datetime' && /(?:Z|[+-]\d\d:\d\d)$/.test(String(value.value))
      ? localDateTimeInput(value.value, timeZone)
      : String(value.value ?? '');
  return (
    <div className="space-y-2 rounded-2xl border p-3" style={{ borderColor: 'var(--crm-border)' }}>
      <div className="grid sm:grid-cols-[1fr_1fr_auto] gap-2 items-center">
        <select
          className="crm-input"
          aria-label="Filter field"
          value={value.field}
          onChange={(event) => onChange({ field: event.target.value, operator: 'EQ', value: '' })}
        >
          {!fields.some((item) => item.key === value.field) && (
            <option value={value.field}>Unavailable field</option>
          )}
          {fields.map((item) => (
            <option key={item.key} value={item.key}>
              {item.label}
            </option>
          ))}
        </select>
        <select
          className="crm-input"
          aria-label="Filter comparison"
          value={value.operator}
          onChange={(event) => onChange({ ...value, operator: event.target.value })}
        >
          {operators
            .filter(
              ([key]) =>
                key !== 'CONTAINS' ||
                !['number', 'currency', 'boolean', 'date', 'datetime'].includes(field?.type),
            )
            .map(([key, label]) => (
              <option key={key} value={key}>
                {label}
              </option>
            ))}
        </select>
        <Button variant="ghost" aria-label="Remove condition" onClick={() => onChange(null)}>
          <Trash2 size={15} />
        </Button>
      </div>
      {!value.operator.startsWith('IS_') &&
        (field?.options ? (
          <select
            className="crm-input"
            aria-label="Filter value"
            value={inputValue}
            onChange={(event) => onChange({ ...value, value: event.target.value })}
          >
            <option value="">Choose a value</option>
            {field.options.map((option) => (
              <option key={optionValue(option)} value={optionValue(option)}>
                {titleCase(optionValue(option))}
              </option>
            ))}
          </select>
        ) : field?.type === 'boolean' ? (
          <select
            className="crm-input"
            aria-label="Filter value"
            value={value.value === '' ? '' : String(value.value)}
            onChange={(event) =>
              onChange({
                ...value,
                value: event.target.value === '' ? '' : event.target.value === 'true',
              })
            }
          >
            <option value="">Choose a value</option>
            <option value="true">Yes</option>
            <option value="false">No</option>
          </select>
        ) : (
          <input
            className="crm-input"
            aria-label="Filter value"
            type={
              field?.type === 'date'
                ? 'date'
                : field?.type === 'datetime'
                  ? 'datetime-local'
                  : 'text'
            }
            inputMode={['number', 'currency'].includes(field?.type) ? 'decimal' : undefined}
            value={inputValue}
            onChange={(event) => onChange({ ...value, value: event.target.value })}
          />
        ))}
      {depth === 0 && (
        <Button
          variant="ghost"
          onClick={() => onChange({ operator: 'AND', conditions: [value, leaf(module)] })}
        >
          <Plus size={14} />
          Add another condition
        </Button>
      )}
    </div>
  );
}

export function WorkqueueFilterDialog({ open, onClose, module, initial, timeZone, onApply }) {
  const [draft, setDraft] = useState(null);
  const [error, setError] = useState('');
  const encoded = JSON.stringify(initial);
  useEffect(() => {
    if (open) {
      setDraft(copy(JSON.parse(encoded)));
      setError('');
    }
  }, [open, encoded]);
  return (
    <Modal open={open} onClose={onClose} title="Filter this queue">
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          try {
            onApply(prepareQueueCondition(draft, module, timeZone));
            onClose();
          } catch (failure) {
            setError(failure.message);
          }
        }}
      >
        <p className="crm-muted text-sm">
          Only your records are included. Open activity and date constraints remain applied.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <WorkqueueConditionEditor
          module={module}
          timeZone={timeZone}
          value={draft}
          onChange={setDraft}
        />
        <div className="crm-toolbar justify-end">
          <Button onClick={onClose}>Cancel</Button>
          <Button onClick={() => setDraft(null)}>Clear filters</Button>
          <Button type="submit" variant="primary">
            Apply filters
          </Button>
        </div>
      </form>
    </Modal>
  );
}

export function WorkqueueSettingsDialog({ open, onClose, module, initial, onApply }) {
  const [draft, setDraft] = useState(initial);
  const [error, setError] = useState('');
  const encoded = JSON.stringify(initial);
  useEffect(() => {
    if (open) {
      setDraft(JSON.parse(encoded));
      setError('');
    }
  }, [open, encoded]);
  const fields =
    module?.fields?.filter((field) => !['json', 'lineItems'].includes(field.type)) || [];
  return (
    <Modal open={open} onClose={onClose} title="View settings">
      <form
        className="space-y-5"
        onSubmit={(event) => {
          event.preventDefault();
          if (!draft.columns.length) {
            setError('Choose at least one column.');
            return;
          }
          onApply(draft);
          onClose();
        }}
      >
        <ErrorMessage>{error}</ErrorMessage>
        <fieldset>
          <legend className="font-medium text-sm mb-3">Data columns</legend>
          <div className="grid grid-cols-2 gap-3">
            {fields.map((field) => (
              <label key={field.key} className="flex gap-2 text-sm">
                <input
                  type="checkbox"
                  checked={draft.columns.includes(field.key)}
                  onChange={(event) =>
                    setDraft((previous) => ({
                      ...previous,
                      columns: event.target.checked
                        ? [...previous.columns, field.key]
                        : previous.columns.filter((key) => key !== field.key),
                    }))
                  }
                />
                {field.label}
              </label>
            ))}
          </div>
        </fieldset>
        <label className="block text-sm">
          Rows per page
          <select
            className="crm-input mt-2"
            value={draft.size}
            onChange={(event) => setDraft({ ...draft, size: Number(event.target.value) })}
          >
            {[20, 30, 50, 100].map((size) => (
              <option key={size} value={size}>
                {size}
              </option>
            ))}
          </select>
        </label>
        <label className="flex gap-2 text-sm">
          <input
            type="checkbox"
            checked={draft.compact}
            onChange={(event) => setDraft({ ...draft, compact: event.target.checked })}
          />
          Compact rows
        </label>
        <label className="flex gap-2 text-sm">
          <input
            type="checkbox"
            checked={draft.wrap}
            onChange={(event) => setDraft({ ...draft, wrap: event.target.checked })}
          />
          Wrap cell text
        </label>
        <p className="crm-muted text-xs">
          These settings apply to this view. Customize a saved queue to keep them for later.
        </p>
        <div className="crm-toolbar justify-end">
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="primary">
            Apply settings
          </Button>
        </div>
      </form>
    </Modal>
  );
}

export function WorkqueueQueueEditor({ initial, modules, timeZone, onClose, onSave }) {
  const [moduleKey, setModuleKey] = useState(initial.module);
  const [name, setName] = useState(initial.name || '');
  const [filter, setFilter] = useState(copy(initial.filter));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const module = modules.find((item) => item.key === moduleKey);
  return (
    <Modal
      open
      onClose={() => {
        if (!saving) onClose();
      }}
      title={initial.id ? 'Customize saved queue' : 'Add a queue'}
    >
      <form
        className="space-y-5"
        onSubmit={async (event) => {
          event.preventDefault();
          setError('');
          setSaving(true);
          try {
            if (!name.trim()) throw new Error('Enter a queue name.');
            await onSave({
              ...initial,
              module: moduleKey,
              name: name.trim(),
              filter: prepareQueueCondition(filter, module, timeZone),
              columns: initial.module === moduleKey ? initial.columns : defaultQueueColumns(module),
              search: initial.module === moduleKey ? initial.search : '',
              sort: initial.module === moduleKey ? initial.sort : 'createdAt,desc',
            });
          } catch (failure) {
            setError(apiError(failure));
          } finally {
            setSaving(false);
          }
        }}
      >
        <ErrorMessage>{error}</ErrorMessage>
        <label className="block text-sm">
          Queue name
          <input
            className="crm-input mt-2"
            value={name}
            required
            maxLength={80}
            onChange={(event) => setName(event.target.value)}
          />
        </label>
        <label className="block text-sm">
          Module
          <select
            className="crm-input mt-2"
            value={moduleKey}
            disabled={Boolean(initial.id) || saving}
            onChange={(event) => {
              setModuleKey(event.target.value);
              setFilter(null);
            }}
          >
            {modules.map((item) => (
              <option key={item.key} value={item.key}>
                {item.label}
              </option>
            ))}
          </select>
        </label>
        <p className="crm-muted text-sm">
          Records are always scoped to you. Campaigns use their creator as owner.
        </p>
        <WorkqueueConditionEditor
          module={module}
          timeZone={timeZone}
          value={filter}
          onChange={setFilter}
        />
        <div className="crm-toolbar justify-end">
          <Button disabled={saving} onClick={onClose}>
            Cancel
          </Button>
          <Button disabled={saving || !module} type="submit" variant="primary">
            {saving ? 'Saving…' : 'Save queue'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}

export function WorkqueueJobDialog({ id, onClose, modules, timeZone }) {
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState('');
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setDetail(null);
    setError('');
    CRM_API.get('/workflows/instances/' + id, { signal: controller.signal })
      .then(({ data }) => {
        if (active) setDetail(data);
      })
      .catch((failure) => {
        if (active) setError(apiError(failure));
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [id, retry]);
  const source =
    detail &&
    modules.find(
      (module) => module.key === (detail.module === 'tickets' ? 'cases' : detail.module),
    );
  return (
    <Modal open onClose={onClose} title={'Blueprint job #' + id}>
      <ErrorMessage retry={() => setRetry((value) => value + 1)}>{error}</ErrorMessage>
      {!detail && !error ? (
        <Loading label="Loading Blueprint job…" />
      ) : (
        detail && (
          <div className="space-y-4">
            <div className="flex gap-3 items-center">
              <Badge>{titleCase(detail.status)}</Badge>
              <span>{detail.state}</span>
            </div>
            {source && (
              <Link className="crm-link" to={'/dashboard/' + source.key + '/' + detail.recordId}>
                {source.label} record #{detail.recordId}
              </Link>
            )}
            <p className="crm-muted text-sm">
              Updated {displayDateTime(detail.updatedAt, timeZone)}
            </p>
            {detail.error && <ErrorMessage>{detail.error}</ErrorMessage>}
            {detail.availableTransitions?.length > 0 && (
              <p className="text-sm">
                Available transitions:{' '}
                {detail.availableTransitions.map((item) => item.label).join(', ')}
              </p>
            )}
            <div className="crm-toolbar">
              <Button to="/dashboard/blueprints">Manage Blueprints</Button>
              <Button onClick={onClose}>Close</Button>
            </div>
            {detail.events?.length > 0 && (
              <ol className="space-y-3 text-sm">
                {detail.events.slice(0, 10).map((event) => (
                  <li key={event.id}>
                    <strong>{titleCase(event.type || event.action || 'Update')}</strong>{' '}
                    {event.message || event.detail}
                    <span className="block crm-muted text-xs">
                      {displayDateTime(event.createdAt, timeZone)}
                    </span>
                  </li>
                ))}
              </ol>
            )}
          </div>
        )
      )}
    </Modal>
  );
}
