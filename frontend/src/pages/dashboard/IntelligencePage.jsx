import { useCallback, useEffect, useRef, useState } from 'react';
import { Play, RefreshCw } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  PageHeader,
} from '../../components/ui/Primitives';
import IntelligenceOutput from '../../components/IntelligenceOutput';
import { modulePath, normalizePage, recordName, titleCase } from '../../lib/crm';
import { displayDateTime } from '../../lib/dates';
const base = '/platform/intelligence';
const choices = [
  ['summary', 'Record summary'],
  ['extract', 'Extract contact candidates'],
  ['lead-score', 'Lead rule score'],
  ['win-rate', 'Historical win rate'],
  ['anomalies', 'Deal value anomalies'],
  ['assist', 'Provider writing & analysis'],
];
export default function IntelligencePage() {
  const { modules, organization } = useWorkspace();
  const [capabilities, setCapabilities] = useState(null);
  const [usage, setUsage] = useState([]);
  const [receipts, setReceipts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [kind, setKind] = useState('summary');
  const [moduleKey, setModuleKey] = useState(modules[0]?.key || 'leads');
  const [recordId, setRecordId] = useState('');
  const [search, setSearch] = useState('');
  const [records, setRecords] = useState([]);
  const [recordsLoading, setRecordsLoading] = useState(false);
  const [recordsError, setRecordsError] = useState('');
  const [text, setText] = useState('');
  const [task, setTask] = useState('SUMMARIZE');
  const [currency, setCurrency] = useState(organization?.currency || 'INR');
  const [result, setResult] = useState(null);
  const operationKey = useRef(crypto.randomUUID());
  const fingerprint = useRef('');
  const currentModule = kind === 'lead-score' ? 'leads' : kind === 'win-rate' ? 'deals' : moduleKey;
  const definition = modules.find((module) => module.key === currentModule);
  const recordRequired = ['summary', 'lead-score', 'win-rate'].includes(kind);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = (await CRM_API.get(base + '/capabilities')).data;
      setCapabilities(data);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  useEffect(() => {
    let active = true;
    setRecordId('');
    setRecords([]);
    setRecordsError('');
    if (!recordRequired || !definition) return;
    setRecordsLoading(true);
    const timer = setTimeout(
      async () => {
        try {
          const response = await CRM_API.get(modulePath(definition), {
            params: { page: 0, size: 50, search },
          });
          if (active) setRecords(normalizePage(response.data).content);
        } catch (failure) {
          if (active) setRecordsError(apiError(failure));
        } finally {
          if (active) setRecordsLoading(false);
        }
      },
      search ? 250 : 0,
    );
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [definition, recordRequired, search]);
  const history = async () => {
    setBusy(true);
    setError('');
    const responses = await Promise.allSettled([
      CRM_API.get(base + '/usage'),
      CRM_API.get('/integrations/ai/usage'),
    ]);
    if (responses[0].status === 'fulfilled')
      setUsage(normalizePage(responses[0].value.data).content);
    if (responses[1].status === 'fulfilled')
      setReceipts(normalizePage(responses[1].value.data).content);
    const failed = responses.filter((item) => item.status === 'rejected');
    if (failed.length) setError(failed.map((item) => apiError(item.reason)).join(' '));
    setBusy(false);
  };
  const run = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    setResult(null);
    try {
      const body =
        kind === 'summary'
          ? { module: currentModule, recordId: Number(recordId) }
          : ['lead-score', 'win-rate'].includes(kind)
            ? { recordId: Number(recordId) }
            : kind === 'anomalies'
              ? { currency }
              : kind === 'assist'
                ? { task, text }
                : { text };
      const signature = JSON.stringify(body);
      if (fingerprint.current !== signature) {
        fingerprint.current = signature;
        operationKey.current = crypto.randomUUID();
      }
      const response = await CRM_API.post(
        base + '/' + kind,
        body,
        kind === 'assist'
          ? { headers: { 'Idempotency-Key': operationKey.current }, timeout: 35000 }
          : undefined,
      );
      setResult(response.data);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const provider = capabilities?.provider || {};
  const disconnected = !['CONNECTED', 'SANDBOX_READY'].includes(provider.state);
  return (
    <div className="crm-page">
      <PageHeader
        title="Intelligence"
        description="Transparent CRM assistance and provider-backed text tasks."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh capabilities
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Checking assistance capabilities…" />
      ) : (
        capabilities && (
          <>
            <section className="crm-card crm-panel">
              <div className="crm-toolbar justify-between">
                <div>
                  <h2 className="font-serif text-2xl mb-2">Start with the evidence.</h2>
                  <p className="crm-muted text-sm mb-0">
                    Built-in summaries, extraction, scoring, and calculations use transparent
                    deterministic methods. Review all results; nothing is automatically applied to
                    records.
                  </p>
                </div>
                <Badge>{titleCase(provider.state || 'Disconnected')}</Badge>
              </div>
              <p className="crm-muted text-xs mt-4 mb-0">
                Provider: {provider.mode || 'Unconfigured'}
                {provider.model ? ' · ' + provider.model : ''}.{' '}
                {provider.mode === 'SANDBOX'
                  ? 'Sandbox validates requests without external calls or generated text.'
                  : provider.liveConfigured
                    ? 'Live provider configuration is available.'
                    : 'Live provider credentials are not configured.'}
              </p>
            </section>
            <form className="crm-card crm-panel space-y-5" onSubmit={run}>
              <div>
                <label htmlFor="intelligence-capability" className="crm-label">
                  Capability
                </label>
                <select
                  id="intelligence-capability"
                  className="crm-select max-w-xl"
                  value={kind}
                  onChange={(event) => {
                    setKind(event.target.value);
                    setResult(null);
                    setError('');
                  }}
                >
                  {choices.map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              </div>
              {kind === 'summary' && (
                <div>
                  <label htmlFor="intelligence-module" className="crm-label">
                    Module
                  </label>
                  <select
                    id="intelligence-module"
                    className="crm-select max-w-xl"
                    value={moduleKey}
                    onChange={(event) => {
                      setModuleKey(event.target.value);
                      setResult(null);
                    }}
                  >
                    {modules.map((module) => (
                      <option key={module.key} value={module.key}>
                        {module.label}
                      </option>
                    ))}
                  </select>
                </div>
              )}
              {recordRequired && (
                <div className="space-y-3">
                  <label htmlFor="intelligence-source-search" className="crm-label">
                    Search {currentModule} records
                  </label>
                  <input
                    id="intelligence-source-search"
                    className="crm-input max-w-xl"
                    value={search}
                    onChange={(event) => {
                      setSearch(event.target.value);
                      setResult(null);
                    }}
                    placeholder="Search records you can read"
                  />
                  <ErrorMessage>{recordsError}</ErrorMessage>
                  <label htmlFor="intelligence-record" className="crm-label">
                    Source record *
                  </label>
                  <select
                    id="intelligence-record"
                    className="crm-select max-w-xl"
                    required
                    value={recordId}
                    onChange={(event) => {
                      setRecordId(event.target.value);
                      setResult(null);
                    }}
                  >
                    <option value="">
                      {recordsLoading ? 'Loading choices…' : 'Select a record'}
                    </option>
                    {records.map((record) => (
                      <option key={record.id} value={record.id}>
                        {recordName(record)} · #{record.id}
                      </option>
                    ))}
                  </select>
                  {!definition && (
                    <p className="crm-muted text-sm">
                      This source module is unavailable to your account.
                    </p>
                  )}
                </div>
              )}
              {['extract', 'assist'].includes(kind) && (
                <>
                  {kind === 'assist' && (
                    <div>
                      <label htmlFor="intelligence-task" className="crm-label">
                        Provider task
                      </label>
                      <select
                        id="intelligence-task"
                        className="crm-select max-w-xl"
                        value={task}
                        onChange={(event) => {
                          setTask(event.target.value);
                          setResult(null);
                        }}
                      >
                        {(
                          provider.tasks || [
                            'SUMMARIZE',
                            'REWRITE',
                            'EXTRACT',
                            'RECOMMEND',
                            'SENTIMENT',
                            'TRANSLATE',
                          ]
                        ).map((value) => (
                          <option key={value} value={value}>
                            {titleCase(value)}
                          </option>
                        ))}
                      </select>
                    </div>
                  )}
                  <div>
                    <label htmlFor="intelligence-input" className="crm-label">
                      Text to {kind === 'extract' ? 'review for contact candidates' : 'submit'} *
                    </label>
                    <textarea
                      id="intelligence-input"
                      className="crm-input"
                      rows={7}
                      required
                      maxLength={32000}
                      value={text}
                      onChange={(event) => {
                        setText(event.target.value);
                        setResult(null);
                      }}
                    />
                  </div>
                </>
              )}
              {kind === 'anomalies' && (
                <div>
                  <label className="crm-label" htmlFor="intelligence-currency">
                    Deal currency
                  </label>
                  <select
                    id="intelligence-currency"
                    className="crm-select max-w-xs"
                    value={currency}
                    onChange={(event) => {
                      setCurrency(event.target.value);
                      setResult(null);
                    }}
                  >
                    {['INR', 'USD', 'EUR', 'GBP', 'SGD', 'AUD', 'AED', 'JPY'].map((value) => (
                      <option key={value}>{value}</option>
                    ))}
                  </select>
                  <p className="crm-muted text-xs mt-2">
                    Amounts are analyzed within one currency. This calculation does not convert
                    currencies.
                  </p>
                </div>
              )}
              {kind === 'assist' && disconnected && (
                <div className="crm-notice">
                  The provider is disconnected. An administrator can configure its sandbox
                  connection in Integrations.
                </div>
              )}
              <div className="crm-toolbar">
                <Button
                  variant="primary"
                  type="submit"
                  disabled={
                    busy ||
                    (recordRequired && (!recordId || recordsLoading)) ||
                    (kind === 'assist' &&
                      (disconnected || ['UNKNOWN', 'PENDING'].includes(result?.status)))
                  }
                >
                  <Play size={15} />
                  {busy
                    ? 'Running…'
                    : kind === 'assist' && provider.mode === 'SANDBOX'
                      ? 'Validate sandbox request'
                      : 'Run assistance'}
                </Button>
                {kind === 'assist' && result && (
                  <Button
                    onClick={() => {
                      setResult(null);
                      fingerprint.current = '';
                      operationKey.current = crypto.randomUUID();
                    }}
                  >
                    Start a new request
                  </Button>
                )}
              </div>
            </form>
            <IntelligenceOutput result={result} />
            <section className="crm-card crm-panel">
              <h2 className="text-base font-medium mb-3">Capabilities still planned</h2>
              <div className="crm-toolbar">
                {(capabilities.unavailable || []).map((item) => (
                  <Badge key={item}>{titleCase(item)}</Badge>
                ))}
              </div>
              <p className="crm-muted text-sm mt-4 mb-0">
                These capabilities do not run from this workspace yet.
              </p>
            </section>
            <section className="crm-card overflow-hidden">
              <div className="crm-panel crm-toolbar justify-between">
                <h2 className="text-base font-medium m-0">Usage & provider receipts</h2>
                <Button onClick={history} disabled={busy}>
                  Refresh history
                </Button>
              </div>
              {usage.length ? (
                <div className="crm-table-scroll">
                  <table className="crm-table">
                    <thead>
                      <tr>
                        <th>When</th>
                        <th>Capability</th>
                        <th>Source</th>
                        <th>Status</th>
                        <th>Method</th>
                      </tr>
                    </thead>
                    <tbody>
                      {usage.map((item) => (
                        <tr key={item.id}>
                          <td>{displayDateTime(item.created_at, organization?.timeZone)}</td>
                          <td>{titleCase(item.capability)}</td>
                          <td>
                            {item.module_key || '—'}
                            {item.record_id ? ' #' + item.record_id : ''}
                          </td>
                          <td>
                            <Badge>{titleCase(item.status)}</Badge>
                          </td>
                          <td>{item.engine}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <EmptyState
                  title="Review usage history"
                  description="Refresh to load permitted operation metadata. Input text and generated output are excluded from this log."
                />
              )}
              {receipts.length > 0 && (
                <div className="crm-panel space-y-4">
                  <h3 className="font-medium text-sm">Provider request history</h3>
                  {receipts.map((receipt) => (
                    <details
                      key={receipt.id}
                      className="border-t pt-3"
                      style={{ borderColor: 'var(--crm-border)' }}
                    >
                      <summary className="cursor-pointer text-sm">
                        {titleCase(receipt.task)} · {titleCase(receipt.status)} ·{' '}
                        {displayDateTime(receipt.createdAt, organization?.timeZone)}
                      </summary>
                      <div className="mt-4">
                        <IntelligenceOutput result={receipt} />
                      </div>
                    </details>
                  ))}
                </div>
              )}
            </section>
          </>
        )
      )}
    </div>
  );
}
