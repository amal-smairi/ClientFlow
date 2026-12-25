import { useCallback, useEffect, useState } from 'react';
import { RefreshCw, RotateCcw } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import {
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { titleCase } from '../../lib/crm';
export default function RecycleBinPage() {
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [restore, setRestore] = useState(null);
  const [notice, setNotice] = useState('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = (await CRM_API.get('/platform/recycle-bin')).data;
      setRecords(Array.isArray(data) ? data : data.content || []);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  const submit = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.post(
        '/platform/recycle-bin/' +
          encodeURIComponent(restore.module) +
          '/' +
          restore.id +
          '/restore',
      );
      setNotice('Record restored.');
      setRestore(null);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="Recycle bin"
        description="Review deleted records and restore them to their original modules."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading />
        ) : records.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Record</th>
                  <th>Module</th>
                  <th>Deleted</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {records.map((record) => (
                  <tr key={record.module + '-' + record.id}>
                    <td>{record.name || 'Record #' + record.id}</td>
                    <td>{titleCase(record.module)}</td>
                    <td>{record.deletedAt ? new Date(record.deletedAt).toLocaleString() : '—'}</td>
                    <td>
                      <Button onClick={() => setRestore(record)}>
                        <RotateCcw size={15} />
                        Restore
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
              title="Nothing in the recycle bin"
              description="Deleted records available for restoration will appear here."
            />
          )
        )}
      </section>
      <Modal
        open={Boolean(restore)}
        onClose={() => !saving && setRestore(null)}
        title="Restore record"
      >
        <p className="crm-muted mb-6">
          Restore “{restore?.name || 'Record #' + restore?.id}” to {titleCase(restore?.module)}?
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setRestore(null)}>Cancel</Button>
          <Button variant="primary" onClick={submit} disabled={saving}>
            {saving ? 'Restoring…' : 'Restore record'}
          </Button>
        </div>
      </Modal>
    </div>
  );
}
