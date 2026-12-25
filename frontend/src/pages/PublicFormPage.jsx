import { useCallback, useEffect, useRef, useState } from 'react';
import { useParams } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout';
import { CRM_API, apiError } from '../services/api';
import { Badge, Button, ErrorMessage, Loading } from '../components/ui/Primitives';
import { decimalInput } from '../lib/decimal';
import { utcDateTime } from '../lib/dates';
export default function PublicFormPage() {
  const { token } = useParams();
  const base = '/public/forms/' + encodeURIComponent(token);
  const storageKey = 'crm-form-receipt:' + token;
  const [definition, setDefinition] = useState(null);
  const [values, setValues] = useState({});
  const [consent, setConsent] = useState(false);
  const [honeyPot, setHoneyPot] = useState('');
  const [receipt, setReceipt] = useState(() => {
    try {
      return JSON.parse(sessionStorage.getItem(storageKey)) || null;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const operationKey = useRef(crypto.randomUUID());
  const signature = useRef('');
  const failures = useRef(0);
  const [polling, setPolling] = useState(true);
  const currentReceipt = useRef(receipt?.receipt);
  const currentEndpoint = useRef(base);
  currentEndpoint.current = base;
  const storeReceipt = useCallback(
    (next) => {
      currentReceipt.current = next.receipt;
      setReceipt(next);
      try {
        sessionStorage.setItem(storageKey, JSON.stringify(next));
      } catch {
        /* Receipt remains available for this visit. */
      }
    },
    [storageKey],
  );
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await CRM_API.get(base);
      if (currentEndpoint.current === base) setDefinition(response.data);
    } catch (failure) {
      if (currentEndpoint.current === base)
        setError(
          apiError(failure, 'This form is unavailable. Check its link with the organization.'),
        );
    } finally {
      if (currentEndpoint.current === base) setLoading(false);
    }
  }, [base]);
  useEffect(() => {
    load();
  }, [load]);
  useEffect(() => {
    let saved = null;
    try {
      saved = JSON.parse(sessionStorage.getItem(storageKey)) || null;
    } catch {
      /* No valid receipt is stored. */
    }
    currentReceipt.current = saved?.receipt;
    setReceipt(saved);
    setValues({});
    setConsent(false);
    operationKey.current = crypto.randomUUID();
    signature.current = '';
    setPolling(true);
  }, [storageKey]);
  const check = useCallback(async () => {
    if (!receipt?.receipt) return;
    try {
      const response = await CRM_API.get(
        base + '/submissions/' + encodeURIComponent(receipt.receipt),
      );
      if (currentReceipt.current !== receipt.receipt || currentEndpoint.current !== base) return;
      storeReceipt(response.data);
      setError('');
      failures.current = 0;
    } catch (failure) {
      setError(apiError(failure, 'The request status could not be checked.'));
      failures.current += 1;
      if (failures.current >= 3) setPolling(false);
    }
  }, [base, receipt?.receipt, storeReceipt]);
  useEffect(() => {
    if (!polling || !['PENDING', 'PROCESSING'].includes(receipt?.status)) return;
    const timer = setInterval(check, 2500);
    return () => clearInterval(timer);
  }, [check, receipt?.status, polling]);
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const clean = Object.fromEntries(
        definition.inputs.map((field) => [
          field.key,
          ['number', 'currency'].includes(field.type)
            ? decimalInput(values[field.key], field.label, field.required)
            : field.type === 'boolean'
              ? values[field.key] === undefined
                ? null
                : Boolean(values[field.key])
              : field.type === 'datetime'
                ? utcDateTime(values[field.key], Intl.DateTimeFormat().resolvedOptions().timeZone)
                : values[field.key] || null,
        ]),
      );
      const body = { values: clean, consent, honeyPot };
      const fingerprint = JSON.stringify(body);
      if (signature.current && signature.current !== fingerprint)
        operationKey.current = crypto.randomUUID();
      signature.current = fingerprint;
      const response = await CRM_API.post(base, body, {
        headers: { 'Idempotency-Key': operationKey.current },
      });
      if (currentEndpoint.current !== base) return;
      storeReceipt(response.data);
      setPolling(true);
    } catch (failure) {
      setError(apiError(failure, 'Your request could not be submitted. You can retry safely.'));
    } finally {
      setSaving(false);
    }
  };
  return (
    <AuthLayout
      title={definition?.name || 'Your request.'}
      description={
        definition?.description ||
        'Complete this form to send your information to the organization.'
      }
    >
      <ErrorMessage retry={receipt ? check : load}>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Opening the form…" />
      ) : (
        definition &&
        (receipt ? (
          <div className="space-y-5">
            <Badge>
              {receipt.status === 'COMPLETE'
                ? 'Received'
                : receipt.status === 'NEEDS_REVIEW'
                  ? 'Needs review'
                  : 'Processing'}
            </Badge>
            <p className="crm-muted" role="status">
              {receipt.status === 'COMPLETE'
                ? definition.successMessage
                : receipt.status === 'NEEDS_REVIEW'
                  ? 'Your request was received and needs review by the organization. Keep this receipt if you contact them.'
                  : 'Your request was received and is being processed. This page will check its status.'}
            </p>
            <p className="crm-muted text-xs break-all">Receipt: {receipt.receipt}</p>
            <div className="crm-toolbar">
              <Button onClick={check}>Check status</Button>
              <Button
                onClick={() => {
                  setReceipt(null);
                  currentReceipt.current = null;
                  setValues({});
                  setConsent(false);
                  signature.current = '';
                  operationKey.current = crypto.randomUUID();
                  try {
                    sessionStorage.removeItem(storageKey);
                  } catch {
                    /* No persistent receipt to clear. */
                  }
                }}
              >
                Submit another request
              </Button>
            </div>
          </div>
        ) : (
          <form className="space-y-5" onSubmit={submit}>
            {definition.inputs.map((field) => (
              <div key={field.key}>
                <label className="crm-label" htmlFor={'public-' + field.key}>
                  {field.label}
                  {field.required ? ' *' : ''}
                </label>
                {field.type === 'boolean' ? (
                  <select
                    id={'public-' + field.key}
                    className="crm-select w-full"
                    value={values[field.key] === undefined ? '' : String(values[field.key])}
                    required={field.required}
                    onChange={(event) =>
                      setValues((previous) => ({
                        ...previous,
                        [field.key]:
                          event.target.value === '' ? undefined : event.target.value === 'true',
                      }))
                    }
                  >
                    <option value="">Choose an option</option>
                    <option value="true">Yes</option>
                    <option value="false">No</option>
                  </select>
                ) : field.options?.length ? (
                  <select
                    id={'public-' + field.key}
                    className="crm-select w-full"
                    value={values[field.key] || ''}
                    required={field.required}
                    onChange={(event) =>
                      setValues((previous) => ({ ...previous, [field.key]: event.target.value }))
                    }
                  >
                    <option value="">Choose an option</option>
                    {field.options.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                ) : field.type === 'textarea' ? (
                  <textarea
                    id={'public-' + field.key}
                    className="crm-input"
                    rows={4}
                    required={field.required}
                    maxLength={field.maxLength}
                    value={values[field.key] || ''}
                    onChange={(event) =>
                      setValues((previous) => ({ ...previous, [field.key]: event.target.value }))
                    }
                  />
                ) : (
                  <input
                    id={'public-' + field.key}
                    className="crm-input"
                    type={
                      ['text', 'email', 'tel', 'url', 'date'].includes(field.type)
                        ? field.type
                        : field.type === 'datetime'
                          ? 'datetime-local'
                          : ['number', 'currency'].includes(field.type)
                            ? 'number'
                            : 'text'
                    }
                    step={['number', 'currency'].includes(field.type) ? 'any' : undefined}
                    min={field.min}
                    max={field.max}
                    maxLength={field.maxLength}
                    required={field.required}
                    value={values[field.key] ?? ''}
                    onChange={(event) =>
                      setValues((previous) => ({ ...previous, [field.key]: event.target.value }))
                    }
                  />
                )}
              </div>
            ))}
            <label className="flex gap-3 items-start text-sm">
              <input
                className="mt-1"
                type="checkbox"
                checked={consent}
                required
                onChange={(event) => setConsent(event.target.checked)}
              />
              <span>{definition.consentText}</span>
            </label>
            <div className="absolute -left-[10000px]" aria-hidden="true">
              <label htmlFor="form-honeypot">Leave this field empty</label>
              <input
                id="form-honeypot"
                tabIndex={-1}
                autoComplete="off"
                value={honeyPot}
                onChange={(event) => setHoneyPot(event.target.value)}
              />
            </div>
            <Button
              type="submit"
              variant="primary"
              className="w-full"
              disabled={saving || !consent}
            >
              {saving ? 'Submitting…' : definition.submitLabel || 'Submit'}
            </Button>
          </form>
        ))
      )}
    </AuthLayout>
  );
}
