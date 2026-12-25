import { useCallback, useEffect, useState } from 'react';
import { CRM_API, apiError, getAllUsers } from '../services/api';
import { useWorkspace } from '../context/WorkspaceContext';
import { Badge, Button, ErrorMessage, Loading } from './ui/Primitives';
import { modulePath } from '../lib/crm';
export default function RecordSharing({ module, record, onChanged }) {
  const { user } = useWorkspace();
  const [shares, setShares] = useState([]);
  const [users, setUsers] = useState([]);
  const [selected, setSelected] = useState('');
  const [access, setAccess] = useState('READ');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const base = modulePath(module) + '/' + record.id + '/shares';
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [response, directory] = await Promise.all([
        CRM_API.get(base),
        getAllUsers(user.companyId),
      ]);
      if (!Array.isArray(directory))
        throw new Error(
          'The team directory returned an invalid response. Retry loading record sharing.',
        );
      setShares(Array.isArray(response.data) ? response.data : response.data.content || []);
      setUsers(directory);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [base, user.companyId]);
  useEffect(() => {
    load();
  }, [load]);
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await CRM_API.post(base, { userId: Number(selected), access });
      setSelected('');
      await load();
      onChanged();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const remove = async (userId) => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.delete(base + '/' + userId);
      await load();
      onChanged();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <section className="crm-card crm-panel">
      <h2 className="font-medium text-base mb-3">Record sharing</h2>
      <p className="crm-muted text-xs mb-5">
        Administrators can grant explicit record access to a colleague. Module permissions and field
        restrictions still apply.
      </p>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Loading record shares…" />
      ) : (
        <>
          <div className="space-y-3 mb-5">
            {shares.map((share) => (
              <div className="flex flex-wrap gap-3 items-center justify-between" key={share.userId}>
                <span className="text-sm">
                  {users.find((item) => String(item.id) === String(share.userId))?.fullName ||
                    'User #' + share.userId}
                </span>
                <div className="crm-toolbar">
                  <Badge>{share.access}</Badge>
                  <Button variant="ghost" disabled={saving} onClick={() => remove(share.userId)}>
                    Remove access
                  </Button>
                </div>
              </div>
            ))}
            {!shares.length && (
              <p className="crm-muted text-sm">
                No explicit shares. Organization defaults and ownership determine access.
              </p>
            )}
          </div>
          <form className="crm-toolbar" onSubmit={save}>
            <label className="flex-1 min-w-[180px]">
              <span className="sr-only">Colleague to share with</span>
              <select
                className="crm-input"
                value={selected}
                required
                onChange={(event) => setSelected(event.target.value)}
              >
                <option value="">Choose a colleague</option>
                {users
                  .filter((item) => item.enabled !== false && item.id !== user.id)
                  .map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.fullName || item.username} · {item.email}
                    </option>
                  ))}
              </select>
            </label>
            <label>
              <span className="sr-only">Record access level</span>
              <select
                className="crm-select"
                value={access}
                onChange={(event) => setAccess(event.target.value)}
              >
                <option value="READ">Read</option>
                <option value="WRITE">Read and write</option>
              </select>
            </label>
            <Button type="submit" variant="primary" disabled={saving || !selected}>
              {saving ? 'Saving…' : 'Share record'}
            </Button>
          </form>
        </>
      )}
    </section>
  );
}
