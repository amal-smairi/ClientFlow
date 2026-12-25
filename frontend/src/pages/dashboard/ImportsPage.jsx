import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { RefreshCw } from 'lucide-react';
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
import ImportJobDetails from '../../components/ImportJobDetails';
import { normalizePage, titleCase } from '../../lib/crm';
import { displayDateTime } from '../../lib/dates';
export default function ImportsPage() {
  const { jobId } = useParams();
  const { organization } = useWorkspace();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    if (jobId) return;
    setLoading(true);
    setError('');
    try {
      setResult(
        normalizePage(
          (await CRM_API.get('/platform/imports', { params: { page, size: 20 } })).data,
          page,
          20,
        ),
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [page, jobId]);
  useEffect(() => {
    load();
  }, [load]);
  return (
    <div className="crm-page">
      <PageHeader
        title={jobId ? 'Import receipts' : 'Imports'}
        description="Durable import jobs, exact duplicate skips, and per-row outcomes."
      >
        {jobId ? (
          <Button to="/dashboard/imports">All import jobs</Button>
        ) : (
          <Button onClick={load}>
            <RefreshCw size={15} />
            Refresh
          </Button>
        )}
      </PageHeader>
      {jobId ? (
        <section className="crm-card crm-panel">
          <ImportJobDetails jobId={jobId} />
        </section>
      ) : (
        <>
          <ErrorMessage retry={load}>{error}</ErrorMessage>
          <p className="crm-muted text-sm">
            Start an import from a CRM module’s Import button. Jobs remain available after you close
            the page. Cancelled jobs preserve created records and do not resume; start a new
            explicit import if needed.
          </p>
          <section className="crm-card overflow-hidden">
            {loading ? (
              <Loading />
            ) : result.content.length ? (
              <div className="crm-table-scroll">
                <table className="crm-table">
                  <thead>
                    <tr>
                      <th>Module</th>
                      <th>Status</th>
                      <th>Created</th>
                      <th>Rows / results</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {result.content.map((job) => (
                      <tr key={job.id}>
                        <td>{titleCase(job.module)}</td>
                        <td>
                          <Badge>{titleCase(job.status)}</Badge>
                        </td>
                        <td>{displayDateTime(job.createdAt, organization?.timeZone)}</td>
                        <td>
                          {job.totalRows} total · {job.counts?.created ?? '—'} created ·{' '}
                          {job.counts?.failed ?? '—'} failed
                        </td>
                        <td>
                          <Link
                            className="crm-button crm-button-secondary"
                            to={'/dashboard/imports/' + job.id}
                          >
                            Review receipts
                          </Link>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              !error && (
                <EmptyState
                  title="No imports yet"
                  description="Open Leads, Contacts, Accounts, or another writable module to import a CSV."
                />
              )
            )}
            <div className="crm-pagination">
              <span className="crm-muted text-xs">
                {result.totalElements} jobs · Page {page + 1} of {result.totalPages}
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
        </>
      )}
    </div>
  );
}
