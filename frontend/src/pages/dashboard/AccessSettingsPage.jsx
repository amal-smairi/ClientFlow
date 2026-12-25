import { useCallback, useEffect, useMemo, useState } from 'react';
import { Pencil, Plus, RefreshCw, Trash2 } from 'lucide-react';
import { CRM_API, apiError, refreshUserProfile } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  IconButton,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { titleCase } from '../../lib/crm';
const canonical = (key) => (key === 'cases' ? 'tickets' : key);
export default function AccessSettingsPage() {
  const { modules } = useWorkspace();
  const [tab, setTab] = useState('profiles');
  const [profiles, setProfiles] = useState([]);
  const [roles, setRoles] = useState([]);
  const [catalog, setCatalog] = useState([]);
  const [sharing, setSharing] = useState({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({});
  const [fieldModule, setFieldModule] = useState('leads');
  const [deleting, setDeleting] = useState(null);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const results = await Promise.all([
        CRM_API.get('/auth/profiles'),
        CRM_API.get('/auth/organization-roles'),
        CRM_API.get('/auth/sharing-defaults'),
        CRM_API.get('/auth/permissions'),
      ]);
      setProfiles(results[0].data);
      setRoles(results[1].data);
      setSharing(results[2].data);
      setCatalog(results[3].data);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  const permissions = useMemo(
    () =>
      Array.from(
        new Set([
          ...catalog.map((permission) => permission.name),
          ...profiles.flatMap((profile) => profile.permissions || []),
        ]),
      )
        .filter((value) => !value.endsWith('_undefined'))
        .sort(),
    [catalog, profiles],
  );
  const selectedModule = modules.find((module) => module.key === fieldModule) || modules[0];
  const open = (type, item) => {
    setEditing({ type, id: item?.id });
    setForm(
      type === 'profiles'
        ? {
            name: item?.name || '',
            description: item?.description || '',
            permissions: [...(item?.permissions || [])],
            fieldPermissions: structuredClone(item?.fieldPermissions || {}),
            rowVersion: item?.rowVersion,
          }
        : { name: item?.name || '', parentId: item?.parentId ?? '', rowVersion: item?.rowVersion },
    );
    setFieldModule(modules.find((module) => module.key === 'leads')?.key || modules[0]?.key || '');
    setError('');
  };
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const payload =
        editing.type === 'profiles'
          ? form
          : {
              name: form.name,
              parentId: form.parentId ? Number(form.parentId) : null,
              rowVersion: form.rowVersion,
            };
      const path = '/auth/' + editing.type;
      if (editing.id) await CRM_API.put(path + '/' + editing.id, payload);
      else await CRM_API.post(path, payload);
      setEditing(null);
      await load();
      await refreshUserProfile();
      setNotice('Access configuration saved.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const remove = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.delete('/auth/' + deleting.type + '/' + deleting.id);
      setDeleting(null);
      await load();
      setNotice('Configuration deleted.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const saveSharing = async () => {
    setSaving(true);
    setError('');
    try {
      setSharing((await CRM_API.put('/auth/sharing-defaults', sharing)).data);
      await refreshUserProfile();
      setNotice('Record sharing defaults saved.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const fieldAccess = (module, field) =>
    form.fieldPermissions?.[canonical(module)]?.[field] || { read: true, write: true };
  const setFieldAccess = (module, field, key, enabled) =>
    setForm((previous) => {
      const moduleKey = canonical(module);
      const current = previous.fieldPermissions?.[moduleKey]?.[field] || {
        read: true,
        write: true,
      };
      const next = { ...current, [key]: enabled };
      if (key === 'read' && !enabled) next.write = false;
      if (key === 'write' && enabled) next.read = true;
      return {
        ...previous,
        fieldPermissions: {
          ...previous.fieldPermissions,
          [moduleKey]: { ...previous.fieldPermissions?.[moduleKey], [field]: next },
        },
      };
    });
  const setModuleSharing = (module, key, value) =>
    setSharing((previous) => ({
      ...previous,
      [canonical(module)]: {
        read: 'ORG',
        write: 'OWNER',
        ...previous[canonical(module)],
        [key]: value,
      },
    }));
  return (
    <div className="crm-page">
      <PageHeader
        title="Access, with clear boundaries."
        description="Reusable profiles, role hierarchy, field access, and record sharing."
      >
        <Button to="/dashboard/team">Users & assignments</Button>
        <Button to="/dashboard/access/audit">Access audit</Button>
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        {tab !== 'sharing' && (
          <Button variant="primary" onClick={() => open(tab)}>
            <Plus size={15} />
            Create {tab === 'profiles' ? 'profile' : 'organization role'}
          </Button>
        )}
      </PageHeader>
      <ErrorMessage retry={!editing ? load : undefined}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <div className="crm-toolbar">
        {[
          ['profiles', 'Access profiles'],
          ['organization-roles', 'Role hierarchy'],
          ['sharing', 'Record sharing'],
        ].map(([key, label]) => (
          <Button
            key={key}
            variant={tab === key ? 'primary' : 'secondary'}
            onClick={() => setTab(key)}
          >
            {label}
          </Button>
        ))}
      </div>
      {loading ? (
        <Loading label="Loading access settings…" />
      ) : tab === 'profiles' ? (
        <>
          <p className="crm-muted text-sm">
            An assigned custom profile replaces the user’s coarse role permissions. Direct grants
            remain additive. Administrators retain administrative access. Customer-record
            permissions cover Leads, Contacts, Accounts, Tasks, Meetings, and Calls. Deal
            permissions cover Deals, Pipelines, and Forecasts. Profile changes may require affected
            users to sign in again.
          </p>
          <div className="grid lg:grid-cols-2 gap-5">
            {profiles.map((profile) => (
              <section className="crm-card crm-panel" key={profile.id}>
                <div className="flex justify-between gap-4 mb-4">
                  <div>
                    <h2 className="font-serif text-2xl mb-2">{profile.name}</h2>
                    <p className="crm-muted text-sm mb-0">{profile.description}</p>
                  </div>
                  <div className="crm-toolbar">
                    <IconButton
                      label={'Edit profile ' + profile.name}
                      onClick={() => open('profiles', profile)}
                    >
                      <Pencil size={16} />
                    </IconButton>
                    <IconButton
                      label={'Delete profile ' + profile.name}
                      onClick={() => {
                        setDeleting({ type: 'profiles', ...profile });
                        setError('');
                      }}
                    >
                      <Trash2 size={16} />
                    </IconButton>
                  </div>
                </div>
                <div className="crm-toolbar">
                  {profile.permissions?.map((permission) => (
                    <Badge key={permission}>{titleCase(permission)}</Badge>
                  ))}
                </div>
                {!profile.permissions?.length && (
                  <p className="crm-muted text-xs">No module permissions granted.</p>
                )}
              </section>
            ))}
          </div>
          {!profiles.length && (
            <EmptyState
              title="No custom profiles yet"
              description="Create a profile to reuse a set of module and field permissions."
            />
          )}
        </>
      ) : tab === 'organization-roles' ? (
        <section className="crm-card overflow-hidden">
          <p className="crm-muted text-sm crm-panel mb-0">
            A parent role manages its descendant roles. Peers are excluded from hierarchy-based
            access.
          </p>
          {roles.length ? (
            <div className="crm-table-scroll">
              <table className="crm-table">
                <thead>
                  <tr>
                    <th>Role</th>
                    <th>Reports to</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {roles.map((role) => (
                    <tr key={role.id}>
                      <td>{role.name}</td>
                      <td>
                        {roles.find((item) => item.id === role.parentId)?.name || 'Top-level role'}
                      </td>
                      <td>
                        <div className="crm-toolbar">
                          <Button onClick={() => open('organization-roles', role)}>
                            <Pencil size={14} />
                            Edit
                          </Button>
                          <IconButton
                            label={'Delete role ' + role.name}
                            onClick={() => {
                              setDeleting({ type: 'organization-roles', ...role });
                              setError('');
                            }}
                          >
                            <Trash2 size={15} />
                          </IconButton>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState
              title="No hierarchy configured"
              description="Create organization roles, then assign people in Users & roles."
            />
          )}
        </section>
      ) : (
        <section className="crm-card overflow-hidden">
          <p className="crm-muted crm-panel text-sm mb-0">
            Organization access allows same-company readers. Owner access restricts records to their
            owner. Hierarchy access includes the owner and users in descendant roles.
          </p>
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Module</th>
                  <th>Read access</th>
                  <th>Write access</th>
                </tr>
              </thead>
              <tbody>
                {modules
                  .filter((module) => module.capabilities?.create !== false)
                  .map((module) => (
                    <tr key={module.key}>
                      <td>{module.label}</td>
                      <td>
                        <select
                          className="crm-select"
                          aria-label={module.label + ' read sharing'}
                          value={sharing[canonical(module.key)]?.read || 'ORG'}
                          onChange={(event) =>
                            setModuleSharing(module.key, 'read', event.target.value)
                          }
                        >
                          <option value="ORG">Organization</option>
                          <option value="OWNER">Owner</option>
                          <option value="HIERARCHY">Role hierarchy</option>
                        </select>
                      </td>
                      <td>
                        <select
                          className="crm-select"
                          aria-label={module.label + ' write sharing'}
                          value={sharing[canonical(module.key)]?.write || 'OWNER'}
                          onChange={(event) =>
                            setModuleSharing(module.key, 'write', event.target.value)
                          }
                        >
                          <option value="OWNER">Owner</option>
                          <option value="HIERARCHY">Role hierarchy</option>
                        </select>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
          <div className="crm-modal-footer">
            <Button variant="primary" onClick={saveSharing} disabled={saving}>
              {saving ? 'Saving…' : 'Save sharing defaults'}
            </Button>
          </div>
        </section>
      )}
      <Modal
        open={Boolean(editing)}
        onClose={() => !saving && setEditing(null)}
        title={
          (editing?.id ? 'Edit ' : 'Create ') +
          (editing?.type === 'profiles' ? 'access profile' : 'organization role')
        }
        wide
      >
        <form className="space-y-5" onSubmit={save}>
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label className="crm-label" htmlFor="access-name">
              Name *
            </label>
            <input
              id="access-name"
              className="crm-input"
              required
              maxLength={100}
              value={form.name || ''}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, name: event.target.value }))
              }
            />
          </div>
          {editing?.type === 'profiles' ? (
            <>
              <div>
                <label className="crm-label" htmlFor="access-description">
                  Description
                </label>
                <input
                  id="access-description"
                  className="crm-input"
                  value={form.description || ''}
                  maxLength={500}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, description: event.target.value }))
                  }
                />
              </div>
              <fieldset>
                <legend className="crm-label mb-3">Module permissions</legend>
                <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3 max-h-60 overflow-auto">
                  {permissions.map((permission) => (
                    <label className="text-xs flex items-start gap-2" key={permission}>
                      <input
                        className="mt-0.5"
                        type="checkbox"
                        checked={form.permissions?.includes(permission) || false}
                        onChange={(event) =>
                          setForm((previous) => ({
                            ...previous,
                            permissions: event.target.checked
                              ? [...previous.permissions, permission]
                              : previous.permissions.filter((value) => value !== permission),
                          }))
                        }
                      />
                      {titleCase(permission)}
                    </label>
                  ))}
                </div>
              </fieldset>
              <section>
                <div className="crm-toolbar justify-between mb-4">
                  <h3 className="font-medium text-sm m-0">Field permissions</h3>
                  <label>
                    <span className="sr-only">Field permission module</span>
                    <select
                      className="crm-select"
                      value={selectedModule?.key || ''}
                      onChange={(event) => setFieldModule(event.target.value)}
                    >
                      {modules.map((module) => (
                        <option key={module.key} value={module.key}>
                          {module.label}
                        </option>
                      ))}
                    </select>
                  </label>
                </div>
                <p className="crm-muted text-xs">
                  Unspecified fields remain readable and writable when the module permission permits
                  it. A hidden field cannot be writable.
                </p>
                <div className="crm-table-scroll max-h-80 overflow-auto">
                  <table className="crm-table">
                    <thead>
                      <tr>
                        <th>Field</th>
                        <th>Read</th>
                        <th>Write</th>
                      </tr>
                    </thead>
                    <tbody>
                      {selectedModule?.fields?.map((field) => {
                        const policy = fieldAccess(selectedModule.key, field.key);
                        return (
                          <tr key={field.key}>
                            <td>{field.label}</td>
                            <td>
                              <input
                                type="checkbox"
                                aria-label={'Read ' + field.label}
                                checked={policy.read}
                                onChange={(event) =>
                                  setFieldAccess(
                                    selectedModule.key,
                                    field.key,
                                    'read',
                                    event.target.checked,
                                  )
                                }
                              />
                            </td>
                            <td>
                              <input
                                type="checkbox"
                                aria-label={'Write ' + field.label}
                                checked={policy.write}
                                onChange={(event) =>
                                  setFieldAccess(
                                    selectedModule.key,
                                    field.key,
                                    'write',
                                    event.target.checked,
                                  )
                                }
                              />
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </section>
            </>
          ) : (
            <div>
              <label className="crm-label" htmlFor="parent-role">
                Parent role
              </label>
              <select
                id="parent-role"
                className="crm-input"
                value={form.parentId || ''}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, parentId: event.target.value }))
                }
              >
                <option value="">Top level</option>
                {roles
                  .filter((role) => role.id !== editing?.id)
                  .map((role) => (
                    <option key={role.id} value={role.id}>
                      {role.name}
                    </option>
                  ))}
              </select>
              <p className="crm-muted text-xs mt-2">
                The server validates the hierarchy and rejects cycles.
              </p>
            </div>
          )}
          <div className="flex justify-end gap-3">
            <Button onClick={() => setEditing(null)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save configuration'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => !saving && setDeleting(null)}
        title="Delete access configuration"
      >
        <p className="crm-muted mb-5">
          Delete “{deleting?.name}”? Assigned profiles and roles with users or child roles must be
          unassigned first.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setDeleting(null)} disabled={saving}>
            Cancel
          </Button>
          <Button variant="danger" onClick={remove} disabled={saving}>
            {saving ? 'Deleting…' : 'Delete configuration'}
          </Button>
        </div>
      </Modal>
    </div>
  );
}
