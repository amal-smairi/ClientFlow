import { Button, ErrorMessage, IconButton } from './ui/Primitives';
import { useState } from 'react';
import { Plus, Trash2 } from 'lucide-react';
import { useWorkspace } from '../context/WorkspaceContext';
import { localDateTimeInput, utcDateTime } from '../lib/dates';
import { titleCase } from '../lib/crm';
const comparisonLabels = {
  EQ: 'Equals',
  NE: 'Does not equal',
  CONTAINS: 'Contains',
  GT: 'Greater than',
  GTE: 'At least',
  LT: 'Less than',
  LTE: 'At most',
  IS_EMPTY: 'Is empty',
  IS_NOT_EMPTY: 'Is not empty',
};
export default function SegmentCriteriaEditor({ value, sourceModule, onChange }) {
  const { modules, organization } = useWorkspace();
  const source = modules.find((module) => module.key === sourceModule);
  const fields = (source?.fields || []).filter(
    (field) => !['json', 'lineItems', 'lineitems', 'richtext'].includes(field.type),
  );
  let tree = { operator: 'AND', conditions: [] };
  let error = '';
  try {
    if (value) tree = typeof value === 'string' ? JSON.parse(value) : value;
    if (!tree || typeof tree !== 'object' || Array.isArray(tree)) throw new Error();
  } catch {
    error = 'The saved criteria are invalid. Reset them to create a typed condition group.';
  }
  return (
    <section className="crm-span-all space-y-4" aria-label="Segment condition builder">
      <h3 className="font-medium text-base">Match records using saved conditions</h3>
      <p className="crm-muted text-sm">
        Conditions are evaluated against current records you can read. No sample or cached member
        list is used.
      </p>
      <ErrorMessage>{error}</ErrorMessage>
      {error ? (
        <Button onClick={() => onChange(JSON.stringify({ operator: 'AND', conditions: [] }))}>
          Reset conditions
        </Button>
      ) : (
        <ConditionNode
          node={tree}
          fields={fields}
          path="1"
          depth={0}
          timeZone={organization?.timeZone}
          onChange={(next) => onChange(JSON.stringify(next))}
        />
      )}
    </section>
  );
}
function ConditionNode({ node, fields, path, depth, timeZone, onChange }) {
  const group = ['AND', 'OR'].includes(node.operator);
  const field = fields.find((item) => item.key === node.field);
  const blank = () => ({
    field: fields[0]?.key || '',
    operator: 'EQ',
    value: fields[0]?.type === 'boolean' ? false : fields[0]?.options?.[0] || '',
  });
  if (group)
    return (
      <div
        className="rounded-2xl border p-4 space-y-4"
        style={{ borderColor: 'var(--crm-border)' }}
      >
        <div className="crm-toolbar">
          <label className="text-sm">
            Match{' '}
            <select
              aria-label={'Group ' + path + ' operator'}
              className="crm-select ml-2"
              value={node.operator}
              onChange={(event) => onChange({ ...node, operator: event.target.value })}
            >
              <option value="AND">All conditions</option>
              <option value="OR">Any condition</option>
            </select>
          </label>
          <Button
            disabled={!fields.length || node.conditions?.length >= 20}
            onClick={() => onChange({ ...node, conditions: [...(node.conditions || []), blank()] })}
          >
            <Plus size={14} />
            Add condition
          </Button>
          {depth < 4 && (
            <Button
              onClick={() =>
                onChange({
                  ...node,
                  conditions: [
                    ...(node.conditions || []),
                    { operator: 'OR', conditions: [blank()] },
                  ],
                })
              }
            >
              Add group
            </Button>
          )}
        </div>
        {!node.conditions?.length && (
          <p className="crm-muted text-sm">Add at least one condition before saving.</p>
        )}
        {(node.conditions || []).map((child, index) => (
          <div className="flex items-start gap-2" key={index}>
            <div className="flex-1 min-w-0">
              <ConditionNode
                node={child}
                fields={fields}
                path={path + '.' + (index + 1)}
                depth={depth + 1}
                timeZone={timeZone}
                onChange={(next) =>
                  onChange({
                    ...node,
                    conditions: node.conditions.map((item, itemIndex) =>
                      itemIndex === index ? next : item,
                    ),
                  })
                }
              />
            </div>
            <IconButton
              label={'Remove condition ' + path + '.' + (index + 1)}
              onClick={() =>
                onChange({
                  ...node,
                  conditions: node.conditions.filter((_, item) => item !== index),
                })
              }
            >
              <Trash2 size={15} />
            </IconButton>
          </div>
        ))}
      </div>
    );
  const isBoolean = field?.type === 'boolean';
  const textType = ['text', 'textarea', 'email', 'tel', 'url', 'select'].includes(field?.type);
  const operators = isBoolean
    ? ['EQ', 'NE', 'IS_EMPTY', 'IS_NOT_EMPTY']
    : [
        ...['EQ', 'NE', 'GT', 'GTE', 'LT', 'LTE'],
        ...(textType ? ['CONTAINS'] : []),
        'IS_EMPTY',
        'IS_NOT_EMPTY',
      ];
  return (
    <div className="crm-toolbar">
      <label className="flex-1 min-w-[150px]">
        <span className="sr-only">Condition {path} field</span>
        <select
          className="crm-select w-full"
          value={node.field || ''}
          onChange={(event) => {
            const next = fields.find((item) => item.key === event.target.value);
            onChange({
              field: event.target.value,
              operator: 'EQ',
              value: next?.type === 'boolean' ? false : next?.options?.[0] || '',
            });
          }}
        >
          <option value="">Select field</option>
          {fields.map((item) => (
            <option key={item.key} value={item.key}>
              {item.label}
            </option>
          ))}
        </select>
      </label>
      <label>
        <span className="sr-only">Condition {path} comparison</span>
        <select
          className="crm-select"
          value={node.operator}
          onChange={(event) =>
            onChange({
              field: node.field,
              operator: event.target.value,
              ...(event.target.value.startsWith('IS_')
                ? {}
                : { value: node.value ?? (isBoolean ? false : '') }),
            })
          }
        >
          {operators.map((operator) => (
            <option key={operator} value={operator}>
              {comparisonLabels[operator]}
            </option>
          ))}
        </select>
      </label>
      {!node.operator?.startsWith('IS_') && (
        <label className="flex-1 min-w-[130px]">
          <span className="sr-only">Condition {path} value</span>
          {isBoolean ? (
            <select
              className="crm-select w-full"
              value={String(node.value)}
              onChange={(event) => onChange({ ...node, value: event.target.value === 'true' })}
            >
              <option value="true">True</option>
              <option value="false">False</option>
            </select>
          ) : field?.options?.length ? (
            <select
              className="crm-select w-full"
              value={node.value ?? ''}
              onChange={(event) => onChange({ ...node, value: event.target.value })}
            >
              {field.options.map((option) => (
                <option key={option} value={option}>
                  {titleCase(option)}
                </option>
              ))}
            </select>
          ) : field?.type === 'datetime' ? (
            <DateConditionValue
              key={node.field}
              value={node.value}
              timeZone={timeZone}
              onChange={(value) => onChange({ ...node, value })}
            />
          ) : (
            <input
              className="crm-input"
              value={node.value ?? ''}
              type={field?.type === 'date' ? 'date' : 'text'}
              maxLength={4000}
              onChange={(event) =>
                onChange({
                  ...node,
                  value: event.target.value,
                })
              }
            />
          )}
        </label>
      )}
      {!field && <p className="crm-muted text-xs">Select a source field you can read.</p>}
    </div>
  );
}
function DateConditionValue({ value, timeZone, onChange }) {
  const [text, setText] = useState(() => localDateTimeInput(value, timeZone));
  return (
    <input
      className="crm-input"
      type="datetime-local"
      value={text}
      onChange={(event) => {
        setText(event.target.value);
        event.target.setCustomValidity('');
      }}
      onBlur={(event) => {
        try {
          onChange(utcDateTime(text, timeZone));
          event.target.setCustomValidity('');
        } catch (failure) {
          event.target.setCustomValidity(failure.message);
        }
      }}
    />
  );
}
