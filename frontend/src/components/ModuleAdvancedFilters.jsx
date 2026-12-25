import { useState } from 'react';
import { Plus, Trash2, X } from 'lucide-react';
import { Button, ErrorMessage, IconButton } from './ui/Primitives';
import {
  compileModuleFilterDraft,
  countModuleConditions,
  moduleFilterDraft,
  moduleFilterFields,
  moduleFilterOperators,
  newModuleCondition,
} from '../lib/moduleViewState';

const labels = {
  EQ: 'is',
  NE: 'is not',
  CONTAINS: 'contains',
  GT: 'is greater than',
  GTE: 'is at least',
  LT: 'is less than',
  LTE: 'is at most',
  IS_EMPTY: 'is empty',
  IS_NOT_EMPTY: 'is not empty',
};

export default function ModuleAdvancedFilters({ fields, filter, timeZone, onApply, onClose }) {
  const available = moduleFilterFields(fields);
  const [draft, setDraft] = useState(() => moduleFilterDraft(filter, available, timeZone));
  const [error, setError] = useState('');
  const update = (path, change) =>
    setDraft((previous) => {
      const copy = structuredClone(previous);
      let node = copy;
      for (const index of path) node = node.conditions[index];
      Object.assign(node, change);
      return copy;
    });
  const remove = (path) =>
    setDraft((previous) => {
      const copy = structuredClone(previous);
      let parent = copy;
      for (const index of path.slice(0, -1)) parent = parent.conditions[index];
      parent.conditions.splice(path.at(-1), 1);
      return copy;
    });
  const render = (node, path = []) => {
    const number = path.map((value) => value + 1).join('.') || 'root';
    if (node.conditions)
      return (
        <fieldset
          className="space-y-3 rounded-2xl border p-3 sm:p-4"
          style={{ borderColor: 'var(--crm-border)' }}
          key={number}
        >
          <legend className="sr-only">
            {path.length ? 'Condition group ' + number : 'Filter conditions'}
          </legend>
          <div className="crm-toolbar justify-between">
            <label className="flex items-center gap-2 text-sm">
              Match
              <select
                className="crm-input w-auto"
                aria-label={path.length ? 'Match group ' + number : 'Match conditions'}
                value={node.operator}
                onChange={(event) => update(path, { operator: event.target.value })}
              >
                <option value="AND">All conditions (AND)</option>
                <option value="OR">Any condition (OR)</option>
              </select>
            </label>
            {path.length > 0 && (
              <IconButton label={'Remove group ' + number} onClick={() => remove(path)}>
                <Trash2 size={15} />
              </IconButton>
            )}
          </div>
          {node.conditions.map((child, index) => render(child, [...path, index]))}
          <div className="crm-toolbar">
            <Button
              disabled={!available.length || countModuleConditions(draft) >= 20}
              onClick={() =>
                update(path, { conditions: [...node.conditions, newModuleCondition(available)] })
              }
            >
              <Plus size={14} />
              Add condition
            </Button>
            <Button
              disabled={!available.length || path.length >= 3 || countModuleConditions(draft) >= 20}
              onClick={() =>
                update(path, {
                  conditions: [
                    ...node.conditions,
                    { operator: 'OR', conditions: [newModuleCondition(available)] },
                  ],
                })
              }
            >
              <Plus size={14} />
              Add group
            </Button>
          </div>
        </fieldset>
      );
    const field = available.find((item) => item.key === node.field);
    const type = String(field?.type || 'text').toLowerCase();
    const choices = field?.options || [];
    return (
      <div key={number} className="grid gap-2 items-start sm:grid-cols-[1fr_1fr_1.2fr_auto]">
        <select
          className="crm-input"
          aria-label={'Filter field ' + number}
          value={node.field}
          onChange={(event) =>
            update(path, {
              field: event.target.value,
              operator: 'EQ',
              value: '',
              originalDateValue: undefined,
              originalDateDisplay: undefined,
            })
          }
        >
          {available.map((item) => (
            <option key={item.key} value={item.key}>
              {item.label}
            </option>
          ))}
        </select>
        <select
          className="crm-input"
          aria-label={'Filter operator ' + number}
          value={node.operator}
          onChange={(event) => update(path, { operator: event.target.value })}
        >
          {moduleFilterOperators(field).map((operator) => (
            <option key={operator} value={operator}>
              {labels[operator]}
            </option>
          ))}
        </select>
        {['IS_EMPTY', 'IS_NOT_EMPTY'].includes(node.operator) ? (
          <span className="crm-muted text-sm py-2">No value needed</span>
        ) : type === 'boolean' ? (
          <select
            className="crm-input"
            aria-label={'Filter value ' + number}
            value={String(node.value)}
            onChange={(event) => update(path, { value: event.target.value })}
          >
            <option value="">Choose value</option>
            <option value="true">True</option>
            <option value="false">False</option>
          </select>
        ) : choices.length ? (
          <select
            className="crm-input"
            aria-label={'Filter value ' + number}
            value={node.value}
            onChange={(event) => update(path, { value: event.target.value })}
          >
            <option value="">Choose value</option>
            {choices.map((choice) => (
              <option
                key={typeof choice === 'object' ? choice.value : choice}
                value={typeof choice === 'object' ? choice.value : choice}
              >
                {typeof choice === 'object' ? choice.label : choice}
              </option>
            ))}
          </select>
        ) : (
          <input
            className="crm-input"
            aria-label={'Filter value ' + number}
            type={type === 'date' ? 'date' : type === 'datetime' ? 'datetime-local' : 'text'}
            inputMode={
              [
                'number',
                'integer',
                'decimal',
                'currency',
                'money',
                'user',
                'account',
                'contact',
                'pipeline',
              ].includes(type)
                ? 'decimal'
                : undefined
            }
            maxLength={1000}
            value={node.value ?? ''}
            onChange={(event) => update(path, { value: event.target.value })}
          />
        )}
        <IconButton label={'Remove condition ' + number} onClick={() => remove(path)}>
          <X size={15} />
        </IconButton>
      </div>
    );
  };
  return (
    <section
      id="module-advanced-filters"
      aria-labelledby="module-filter-title"
      className="p-4 space-y-4 border-b"
      style={{ borderColor: 'var(--crm-border)' }}
    >
      <div className="crm-toolbar justify-between">
        <div>
          <h2 id="module-filter-title" className="font-medium text-base">
            Advanced filters
          </h2>
          <p className="crm-muted text-xs mt-1 mb-0">
            Match fields in this module. Date and time values use {timeZone}.
          </p>
        </div>
        <IconButton label="Close filters" onClick={onClose}>
          <X size={16} />
        </IconButton>
      </div>
      <ErrorMessage>{error}</ErrorMessage>
      {!available.length ? (
        <p className="crm-muted text-sm">No fields are available for filtering.</p>
      ) : (
        render(draft.conditions ? draft : { operator: 'AND', conditions: [draft] })
      )}
      <div className="crm-toolbar justify-end">
        <Button onClick={() => onApply(null)}>Clear filters</Button>
        <Button onClick={onClose}>Cancel</Button>
        <Button
          variant="primary"
          disabled={!available.length}
          onClick={() => {
            try {
              onApply(compileModuleFilterDraft(draft, available, timeZone));
            } catch (failure) {
              setError(failure.message);
            }
          }}
        >
          Apply filters
        </Button>
      </div>
    </section>
  );
}
