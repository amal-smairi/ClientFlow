import { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { normalizePage, titleCase } from '../../lib/crm';
import { displayDateTime } from '../../lib/dates';
export default function AccessAuditPage() {
  const { organization } = useWorkspace();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [selected, setSelected] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setResult(
        normalizePage(
          (await CRM_API.get('/auth/access-audit', { params: { page, size: 30 } })).data,
          page,
          30,
        ),
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [page]);
  useEffect(() => {
    load();
  }, [load]);
  return (
    <div className="crm-page">
      <PageHeader
        title="Access audit"
        description="A persisted history of profile, hierarchy, assignment, and sharing changes."
      >
        <Button to="/dashboard/access">Access settings</Button>
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading />
        ) : result.content.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Time</th>
                  <th>Change</th>
                  <th>Actor</th>
                  <th>Target</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {result.content.map((item) => (
                  <tr key={item.id}>
                    <td>{displayDateTime(item.created_at, organization?.timeZone)}</td>
                    <td>{titleCase(item.action)}</td>
                    <td>User #{item.actor_id}</td>
                    <td>
                      {titleCase(item.target_type)} #{item.target_id}
                    </td>
                    <td>
                      <Button variant="ghost" onClick={() => setSelected(item)}>
                        Review change
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          !error && (
            <EmptyState
              title="No access changes recorded"
              description="Administrative access changes will appear here."
            />
          )
        )}
        <div className="crm-pagination">
          <span className="crm-muted text-xs">
            {result.totalElements} changes · Page {page + 1} of {result.totalPages}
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
      <Modal
        open={Boolean(selected)}
        onClose={() => setSelected(null)}
        title={selected ? titleCase(selected.action) : 'Access change'}
        wide
      >
        <div className="crm-two-columns">
          {[
            ['Before', selected?.before],
            ['After', selected?.after],
          ].map(([label, value]) => (
            <section key={label}>
              <h2 className="text-sm font-medium mb-3">{label}</h2>
              <pre
                className="rounded-2xl p-4 text-xs whitespace-pre-wrap break-words overflow-auto"
                style={{ background: 'var(--crm-surface)' }}
              >
                {value ? JSON.stringify(value, null, 2) : 'No previous configuration'}
              </pre>
            </section>
          ))}
        </div>
      </Modal>
    </div>
  );
}
