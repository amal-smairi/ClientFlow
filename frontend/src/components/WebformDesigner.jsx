import { Button, ErrorMessage } from './ui/Primitives';
import { useWorkspace } from '../context/WorkspaceContext';
const allowedTypes = [
  'text',
  'textarea',
  'email',
  'tel',
  'url',
  'number',
  'currency',
  'boolean',
  'date',
  'datetime',
  'select',
];
const privateFields = [
  'id',
  'companyId',
  'assignedTo',
  'createdBy',
  'createdAt',
  'updatedAt',
  'version',
  'rowVersion',
  'status',
  'source',
  'score',
];
const initial = {
  inputs: [],
  fixedValues: {},
  consentText: 'I agree that my information may be used to respond to this request.',
  description: '',
  submitLabel: 'Submit',
  successMessage: 'Thank you. Your request has been received.',
};
export default function WebformDesigner({ value, sourceModule, onChange }) {
  const { modules } = useWorkspace();
  const source = modules.find(
    (module) => module.key === (sourceModule === 'tickets' ? 'cases' : sourceModule),
  );
  let config = initial;
  let error = '';
  try {
    if (value) {
      const parsed = typeof value === 'string' ? JSON.parse(value) : value;
      config = Array.isArray(parsed)
        ? {
            ...initial,
            inputs: parsed.map((item) => (typeof item === 'string' ? { key: item } : item)),
          }
        : { ...initial, ...parsed };
    }
    if (
      !Array.isArray(config.inputs) ||
      config.inputs.some((item) => !item || typeof item.key !== 'string')
    )
      throw new Error();
  } catch {
    config = initial;
    error = 'The saved form definition is invalid. Reset it to build a new draft.';
  }
  const fields = (source?.fields || []).filter(
    (field) =>
      !field.readOnly && !privateFields.includes(field.key) && allowedTypes.includes(field.type),
  );
  const update = (next) => onChange(JSON.stringify({ ...config, ...next }));
  const selected = (key) => config.inputs.find((item) => item.key === key);
  return (
    <section className="crm-span-all space-y-5" aria-label="Public form designer">
      <div>
        <h3 className="font-medium text-base mb-2">Public form fields</h3>
        <p className="crm-muted text-sm">
          Choose the fields visitors can enter. Required source fields must be included. New-record
          status, ownership, and source are set by the server.
        </p>
      </div>
      <ErrorMessage>{error}</ErrorMessage>
      {error ? (
        <Button onClick={() => onChange(JSON.stringify(initial))}>Reset form definition</Button>
      ) : (
        <>
          <div className="space-y-3">
            {fields.map((field) => (
              <div
                key={field.key}
                className="rounded-2xl border p-4"
                style={{ borderColor: 'var(--crm-border)' }}
              >
                <div className="flex flex-wrap items-center gap-4">
                  <label className="flex items-center gap-3 text-sm min-w-[160px]">
                    <input
                      type="checkbox"
                      checked={Boolean(selected(field.key))}
                      disabled={!selected(field.key) && config.inputs.length >= 30}
                      onChange={(event) =>
                        update({
                          inputs: event.target.checked
                            ? [
                                ...config.inputs,
                                {
                                  key: field.key,
                                  label: field.label,
                                  required: Boolean(field.required),
                                },
                              ]
                            : config.inputs.filter((item) => item.key !== field.key),
                        })
                      }
                    />
                    {field.label}
                    {field.required ? ' *' : ''}
                  </label>
                  {selected(field.key) && (
                    <>
                      <label className="flex-1 min-w-[160px]">
                        <span className="sr-only">Public label for {field.label}</span>
                        <input
                          className="crm-input"
                          required
                          maxLength={100}
                          value={selected(field.key).label || field.label}
                          onChange={(event) =>
                            update({
                              inputs: config.inputs.map((item) =>
                                item.key === field.key
                                  ? { ...item, label: event.target.value }
                                  : item,
                              ),
                            })
                          }
                        />
                      </label>
                      <label className="flex gap-2 items-center text-sm">
                        <input
                          type="checkbox"
                          checked={Boolean(field.required || selected(field.key).required)}
                          disabled={field.required}
                          onChange={(event) =>
                            update({
                              inputs: config.inputs.map((item) =>
                                item.key === field.key
                                  ? { ...item, required: event.target.checked }
                                  : item,
                              ),
                            })
                          }
                        />
                        Required
                      </label>
                    </>
                  )}
                </div>
              </div>
            ))}
          </div>
          {!fields.length && (
            <p className="crm-muted text-sm">
              Choose an available source module with writable public fields.
            </p>
          )}
          {config.inputs
            .filter((input) => !fields.some((field) => field.key === input.key))
            .map((input) => (
              <div className="crm-notice crm-toolbar justify-between" key={input.key}>
                <span>Unavailable field: {input.key}</span>
                <Button
                  onClick={() =>
                    update({ inputs: config.inputs.filter((item) => item.key !== input.key) })
                  }
                >
                  Remove field
                </Button>
              </div>
            ))}
          <div className="crm-form-grid">
            {[
              ['description', 'Form description', 2000],
              ['consentText', 'Consent text *', 1000],
              ['submitLabel', 'Submit button label *', 80],
              ['successMessage', 'Receipt message *', 1000],
            ].map(([key, label, limit]) => (
              <div key={key}>
                <label className="crm-label" htmlFor={'webform-' + key}>
                  {label}
                </label>
                <textarea
                  id={'webform-' + key}
                  className="crm-input"
                  rows={key === 'submitLabel' ? 1 : 3}
                  value={config[key] || ''}
                  required={key !== 'description'}
                  maxLength={limit}
                  onChange={(event) => update({ [key]: event.target.value })}
                />
              </div>
            ))}
          </div>
          <details className="text-sm">
            <summary className="cursor-pointer font-medium">Fixed values for new records</summary>
            <p className="crm-muted text-xs mt-3">
              Optional scalar values, set by the organization rather than by visitors. They must use
              distinct writable source fields. Status must create a new active record.
            </p>
            <FixedValues
              value={config.fixedValues || {}}
              onChange={(fixedValues) => update({ fixedValues })}
            />
          </details>
          <p className="crm-muted text-xs">
            Saving updates the draft. Publishing is a separate action that freezes the public form
            version.
          </p>
        </>
      )}
    </section>
  );
}
function FixedValues({ value, onChange }) {
  return (
    <textarea
      aria-label="Fixed form values JSON"
      className="crm-input font-mono text-xs"
      rows={4}
      defaultValue={JSON.stringify(value, null, 2)}
      onBlur={(event) => {
        try {
          const parsed = JSON.parse(event.target.value);
          if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error();
          onChange(parsed);
          event.target.setCustomValidity('');
        } catch {
          event.target.setCustomValidity('Enter a valid object of fixed scalar values.');
          event.target.reportValidity();
        }
      }}
      spellCheck={false}
    />
  );
}
