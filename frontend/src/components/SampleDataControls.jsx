import { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { CRM_API, apiError, getOrganization } from '../services/api';
import { useWorkspace } from '../context/WorkspaceContext';
import { Badge, Button, ErrorMessage, Loading, Modal } from './ui/Primitives';
import { titleCase } from '../lib/crm';
export default function SampleDataControls() {
  const { organization, setOrganization } = useWorkspace();
  const [job, setJob] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [action, setAction] = useState(null);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [status, org] = await Promise.all([
        CRM_API.get('/platform/sample-data'),
        getOrganization(),
      ]);
      setJob(status.data);
      setOrganization(org);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [setOrganization]);
  useEffect(() => {
    load();
  }, [load]);
  useEffect(() => {
    if (!['PENDING', 'PROCESSING'].includes(job?.status)) return;
    const timer = setInterval(load, 5000);
    return () => clearInterval(timer);
  }, [job?.status, load]);
  const submit = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post('/platform/sample-data', { action });
      setAction(null);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const pending = ['PENDING', 'PROCESSING'].includes(job?.status);
  const result = job?.result;
  return (
    <section className="crm-card crm-panel max-w-3xl">
      <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
        <h2 className="font-medium text-base m-0">Sample records</h2>
        <Button onClick={load} disabled={loading}>
          <RefreshCw size={14} />
          Refresh status
        </Button>
      </div>
      <p className="crm-muted text-sm">
        Try the workspace with identified sample records. Existing company records remain separate.
        Removal preserves sample records that have been changed or have new relationships when a
        conflict requires review.
      </p>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {loading && !job ? (
        <Loading label="Loading sample data status…" />
      ) : (
        <>
          <div className="crm-toolbar mb-4">
            <Badge>{titleCase(job?.status || 'NOT_REQUESTED')}</Badge>
            <span className="crm-muted text-xs">
              {titleCase(organization?.sampleDataState || 'Not requested')}
              {job?.attempts ? ' · ' + job.attempts + ' attempt(s)' : ''}
            </span>
          </div>
          {job?.lastError && <ErrorMessage>{job.lastError}</ErrorMessage>}
          {result && (
            <details className="mb-5 text-sm">
              <summary className="cursor-pointer font-medium">Seed and removal results</summary>
              <div className="mt-3 space-y-3">
                {Object.entries(result).map(([key, value]) => (
                  <div
                    className="p-3 rounded-xl"
                    style={{ background: 'var(--crm-surface)' }}
                    key={key}
                  >
                    <p className="font-medium mb-2">{titleCase(key)}</p>
                    {value && typeof value === 'object' ? (
                      <dl className="space-y-1">
                        {Object.entries(value).map(([name, item]) => (
                          <div key={name} className="flex flex-wrap gap-2">
                            <dt className="crm-muted">{titleCase(name)}:</dt>
                            <dd className="m-0 break-words">
                              {typeof item === 'object' ? JSON.stringify(item) : String(item)}
                            </dd>
                          </div>
                        ))}
                      </dl>
                    ) : (
                      <p className="mb-0">{String(value)}</p>
                    )}
                  </div>
                ))}
              </div>
            </details>
          )}
          <div className="crm-toolbar">
            <Button onClick={() => setAction('CREATE')} disabled={saving || pending}>
              {job?.status === 'FAILED' && job.action === 'CREATE'
                ? 'Retry sample creation'
                : 'Load sample data'}
            </Button>
            <Button onClick={() => setAction('REMOVE')} disabled={saving || pending}>
              {job?.status === 'FAILED' && job.action === 'REMOVE'
                ? 'Retry sample removal'
                : 'Remove unchanged sample records'}
            </Button>
          </div>
          {pending && (
            <p className="crm-muted text-xs mt-3" role="status">
              The durable sample job is processing. This status refreshes automatically.
            </p>
          )}
        </>
      )}
      <Modal
        open={Boolean(action)}
        onClose={() => !saving && setAction(null)}
        title={action === 'REMOVE' ? 'Remove sample data' : 'Load sample data'}
      >
        <p className="crm-muted mb-5">
          {action === 'REMOVE'
            ? 'Remove unchanged records identified as sample data. Modified or linked records may require review and will be reported as conflicts.'
            : 'Create identified sample records for exploring CRM workflows. This is optional and does not replace your existing records.'}
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setAction(null)} disabled={saving}>
            Cancel
          </Button>
          <Button variant="primary" onClick={submit} disabled={saving}>
            {saving ? 'Requesting…' : action === 'REMOVE' ? 'Request removal' : 'Load sample data'}
          </Button>
        </div>
      </Modal>
    </section>
  );
}
