import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { RefreshCw } from 'lucide-react';
import { CRM_API, apiError } from '../services/api';
import { Badge, Button, ErrorMessage, Loading } from './ui/Primitives';
import { normalizePage, titleCase } from '../lib/crm';
const activeStatuses = ['PENDING', 'RUNNING'];
export default function ImportJobDetails({ jobId, onChanged }) {
  const [job, setJob] = useState(null);
  const [items, setItems] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [page, setPage] = useState(0);
  const [refresh, setRefresh] = useState(0);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const notified = useRef('');
  const callback = useRef(onChanged);
  callback.current = onChanged;
  useEffect(() => {
    let active = true,
      timer;
    setLoading(true);
    const poll = async () => {
      try {
        const [summary, rows] = await Promise.all([
          CRM_API.get('/platform/imports/' + jobId),
          CRM_API.get('/platform/imports/' + jobId + '/items', { params: { page, size: 50 } }),
        ]);
        if (!active) return;
        setJob(summary.data);
        setItems(normalizePage(rows.data, page, 50));
        setError('');
        setLoading(false);
        if (
          !activeStatuses.includes(summary.data.status) &&
          notified.current !== summary.data.status
        ) {
          notified.current = summary.data.status;
          callback.current?.(summary.data);
        }
        if (activeStatuses.includes(summary.data.status)) timer = setTimeout(poll, 3000);
      } catch (failure) {
        if (active) {
          setError(
            apiError(
              failure,
              'Import status could not be loaded. The saved job remains available.',
            ),
          );
          setLoading(false);
        }
      }
    };
    poll();
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [jobId, page, refresh]);
  const act = async (action) => {
    setSaving(true);
    setError('');
    try {
      setJob((await CRM_API.post('/platform/imports/' + jobId + '/' + action)).data);
      setRefresh((value) => value + 1);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  if (loading && !job) return <Loading label="Loading import receipts…" />;
  const counts = job?.counts || {};
  const processed =
    (counts.created || 0) + (counts.skipped || 0) + (counts.failed || 0) + (counts.cancelled || 0);
  return (
    <div className="space-y-5">
      <ErrorMessage retry={() => setRefresh((value) => value + 1)}>{error}</ErrorMessage>
      {job && (
        <>
          <div className="crm-toolbar justify-between">
            <div className="crm-toolbar">
              <Badge>{titleCase(job.status)}</Badge>
              <span className="crm-muted text-xs">
                {titleCase(job.module)} · {job.totalRows} rows
              </span>
            </div>
            <Button onClick={() => setRefresh((value) => value + 1)}>
              <RefreshCw size={14} />
              Refresh status
            </Button>
          </div>
          <div>
            <progress className="w-full" max={job.totalRows || 1} value={processed} />
            <p className="crm-muted text-xs mt-2">
              {processed} of {job.totalRows} rows processed.{' '}
              {(counts.pending || 0) + (counts.processing || 0)} waiting or processing.
            </p>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {[
              ['created', 'Created'],
              ['skipped', 'Skipped'],
              ['failed', 'Failed'],
              ['cancelled', 'Cancelled'],
            ].map(([key, label]) => (
              <div
                key={key}
                className="p-4 rounded-2xl"
                style={{ background: 'var(--crm-surface)' }}
              >
                <p className="crm-muted text-xs mb-2">{label}</p>
                <p className="text-2xl font-serif mb-0">{counts[key] ?? '—'}</p>
              </div>
            ))}
          </div>
          {job.lastError && <ErrorMessage>{job.lastError}</ErrorMessage>}
          <div className="crm-toolbar">
            {activeStatuses.includes(job.status) && (
              <Button onClick={() => act('cancel')} disabled={saving || job.cancelRequested}>
                {job.cancelRequested ? 'Cancellation requested' : 'Cancel remaining rows'}
              </Button>
            )}
            {['BLOCKED', 'COMPLETED_WITH_ERRORS'].includes(job.status) &&
              (job.status === 'BLOCKED' || counts.failed > 0) && (
                <Button onClick={() => act('retry')} variant="primary" disabled={saving}>
                  Retry failed rows
                </Button>
              )}
            <Link className="text-xs underline crm-muted" to={'/dashboard/imports/' + jobId}>
              Open saved import job
            </Link>
          </div>
          {job.cancelRequested && (
            <p className="crm-muted text-xs">
              The current row may finish. Created records are retained; remaining rows will be
              cancelled.
            </p>
          )}
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Data row</th>
                  <th>Status</th>
                  <th>Record</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {items.content.map((item) => (
                  <tr key={item.row}>
                    <td>{item.row}</td>
                    <td>
                      <Badge>{titleCase(item.status)}</Badge>
                    </td>
                    <td>
                      {item.recordId ? (
                        <Link
                          to={
                            '/dashboard/' +
                            (job.module === 'tickets' ? 'cases' : job.module) +
                            '/' +
                            item.recordId
                          }
                        >
                          #{item.recordId}
                        </Link>
                      ) : (
                        '—'
                      )}
                    </td>
                    <td className="whitespace-normal">{item.error || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="crm-toolbar justify-between">
            <span className="crm-muted text-xs">
              Receipt page {page + 1} of {items.totalPages}
            </span>
            <div className="crm-toolbar">
              <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
                Previous receipts
              </Button>
              <Button
                disabled={page + 1 >= items.totalPages}
                onClick={() => setPage((value) => value + 1)}
              >
                Next receipts
              </Button>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
