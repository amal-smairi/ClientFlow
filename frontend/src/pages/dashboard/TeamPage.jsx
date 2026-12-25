import { useCallback, useEffect, useMemo, useState } from 'react';
import { Mail, Plus, RefreshCw, Search, Shield, Users } from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  apiError,
  getAllUsers,
  grantPermission,
  inviteUser,
  revokePermission,
  updateUserRole,
  CRM_API,
  refreshUserProfile,
} from '../../services/api';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { titleCase } from '../../lib/crm';

const roles = ['ROLE_ADMIN', 'ROLE_SALES', 'ROLE_MARKETING', 'ROLE_SUPPORT', 'ROLE_USER'];
const knownPermissions = [
  'READ_CUSTOMERS',
  'WRITE_CUSTOMERS',
  'DELETE_CUSTOMERS',
  'READ_DEALS',
  'WRITE_DEALS',
  'DELETE_DEALS',
  'READ_TICKETS',
  'WRITE_TICKETS',
  'DELETE_TICKETS',
  'READ_CAMPAIGNS',
  'WRITE_CAMPAIGNS',
  'DELETE_CAMPAIGNS',
  'VIEW_ANALYTICS',
  'MANAGE_USERS',
];
export default function TeamPage() {
  const { user, modules } = useWorkspace();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [search, setSearch] = useState('');
  const [inviteOpen, setInviteOpen] = useState(false);
  const [form, setForm] = useState({ fullName: '', email: '', role: 'ROLE_USER' });
  const [editing, setEditing] = useState(null);
  const [editRole, setEditRole] = useState('ROLE_USER');
  const [direct, setDirect] = useState([]);
  const [saving, setSaving] = useState(false);
  const [profiles, setProfiles] = useState([]);
  const [organizationRoles, setOrganizationRoles] = useState([]);
  const [profileId, setProfileId] = useState('');
  const [organizationRoleId, setOrganizationRoleId] = useState('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const results = await Promise.allSettled([
        getAllUsers(user.companyId),
        CRM_API.get('/auth/profiles'),
        CRM_API.get('/auth/organization-roles'),
      ]);
      const records = results[0].status === 'fulfilled' ? results[0].value : [];
      setUsers(records);
      if (results[1].status === 'fulfilled') setProfiles(results[1].value.data);
      if (results[2].status === 'fulfilled') setOrganizationRoles(results[2].value.data);
      const failures = results.filter((result) => result.status === 'rejected');
      if (failures.length) setError(failures.map((result) => apiError(result.reason)).join(' '));
      return records;
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [user.companyId]);
  useEffect(() => {
    load();
  }, [load]);
  const visible = useMemo(
    () =>
      users.filter((item) =>
        [item.fullName, item.username, item.email, ...(item.roles || [])]
          .join(' ')
          .toLowerCase()
          .includes(search.toLowerCase()),
      ),
    [users, search],
  );
  const permissions = useMemo(
    () =>
      Array.from(
        new Set([
          ...knownPermissions,
          ...modules
            .flatMap((module) =>
              ['READ', 'WRITE', 'DELETE'].map(
                (action) =>
                  module[action.toLowerCase() + 'Permission'] || action + '_' + module.permission,
              ),
            )
            .filter((permission) => !permission.endsWith('_undefined')),
          ...users.flatMap((item) => [
            ...(item.permissions || []),
            ...(item.directPermissions || []),
          ]),
        ]),
      ).sort(),
    [users, modules],
  );
  const invite = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const result = await inviteUser({ ...form, email: form.email.trim() });
      setNotice(
        result.message ||
          'Invitation queued. Your colleague will receive a link to set their own password.',
      );
      setInviteOpen(false);
      setForm({ fullName: '', email: '', role: 'ROLE_USER' });
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const openEdit = (item) => {
    setEditing(item);
    setEditRole(item.roles?.[0] || 'ROLE_USER');
    setDirect(item.directPermissions || []);
    setProfileId(item.profileId || '');
    setOrganizationRoleId(item.organizationRoleId || '');
    setError('');
  };
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      if (editRole !== editing.roles?.[0]) await updateUserRole(editing.id, editRole);
      const before = editing.directPermissions || [];
      for (const permission of direct.filter((value) => !before.includes(value)))
        await grantPermission(editing.id, permission);
      for (const permission of before.filter((value) => !direct.includes(value)))
        await revokePermission(editing.id, permission);
      if (
        String(profileId || '') !== String(editing.profileId || '') ||
        String(organizationRoleId || '') !== String(editing.organizationRoleId || '')
      )
        await CRM_API.put('/auth/users/' + editing.id + '/access-profile', {
          profileId: profileId ? Number(profileId) : null,
          organizationRoleId: organizationRoleId ? Number(organizationRoleId) : null,
        });
      if (editing.id === user.id) await refreshUserProfile();
      setEditing(null);
      setNotice('User access updated.');
      await load();
    } catch (failure) {
      const latest = await load();
      const current = latest?.find((item) => item.id === editing.id);
      if (current) {
        setEditing(current);
        setEditRole(current.roles?.[0] || 'ROLE_USER');
        setDirect(current.directPermissions || []);
        setProfileId(current.profileId || '');
        setOrganizationRoleId(current.organizationRoleId || '');
      }
      setError(
        apiError(failure) +
          ' Some changes may already have been saved. Review the current access before retrying.',
      );
    } finally {
      setSaving(false);
    }
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="The people behind the relationships."
        description="Invite colleagues and manage access within your organization."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button
          variant="primary"
          onClick={() => {
            setInviteOpen(true);
            setError('');
          }}
        >
          <Plus size={15} />
          Invite user
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <section className="crm-card overflow-hidden">
        <div className="p-4 flex items-center justify-between gap-4">
          <div className="relative">
            <Search size={15} className="absolute top-3 left-3 crm-muted" />
            <input
              className="crm-input pl-9"
              aria-label="Search team members"
              placeholder="Search people…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <Badge>
            <Users size={13} />
            {users.length} users
          </Badge>
        </div>
        {loading ? (
          <Loading />
        ) : !visible.length ? (
          <EmptyState
            title="No matching team members"
            description="Change your search or invite a colleague."
          />
        ) : (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Account status</th>
                  <th>
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visible.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <div className="flex items-center gap-3">
                        <span className="crm-avatar">
                          {(item.fullName || item.username || 'U').slice(0, 2).toUpperCase()}
                        </span>
                        <span>
                          {item.fullName || item.username}
                          {item.id === user.id && (
                            <span className="crm-muted text-xs ml-2">(you)</span>
                          )}
                        </span>
                      </div>
                    </td>
                    <td>{item.email}</td>
                    <td>
                      {(item.roles || []).map((role) => (
                        <Badge key={role}>{titleCase(role.replace('ROLE_', ''))}</Badge>
                      ))}
                    </td>
                    <td>
                      <Badge accent={item.enabled}>
                        {item.enabled ? 'Active' : 'Invitation pending / disabled'}
                      </Badge>
                    </td>
                    <td>
                      <Button variant="ghost" onClick={() => openEdit(item)}>
                        <Shield size={14} />
                        Manage access
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <Modal
        open={inviteOpen}
        onClose={() => !saving && setInviteOpen(false)}
        title="Invite a colleague"
      >
        <form className="space-y-5" onSubmit={invite}>
          <ErrorMessage>{error}</ErrorMessage>
          {[
            ['fullName', 'Full name'],
            ['email', 'Email address'],
          ].map(([name, label]) => (
            <div key={name}>
              <label className="crm-label" htmlFor={'invite-' + name}>
                {label} *
              </label>
              <input
                id={'invite-' + name}
                className="crm-input"
                type={name === 'email' ? 'email' : 'text'}
                required
                value={form[name]}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, [name]: event.target.value }))
                }
              />
            </div>
          ))}
          <div>
            <label className="crm-label" htmlFor="invite-role">
              Role
            </label>
            <select
              id="invite-role"
              className="crm-input"
              value={form.role}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, role: event.target.value }))
              }
            >
              {roles.map((role) => (
                <option key={role} value={role}>
                  {titleCase(role.replace('ROLE_', ''))}
                </option>
              ))}
            </select>
          </div>
          <p className="crm-muted text-sm">
            Your colleague sets their own password through the invitation link. Email delivery
            follows your organization’s mail configuration.
          </p>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setInviteOpen(false)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              <Mail size={15} />
              {saving ? 'Sending…' : 'Send invitation'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(editing)}
        onClose={() => !saving && setEditing(null)}
        title={'Access for ' + (editing?.fullName || editing?.username || 'user')}
      >
        <form onSubmit={save} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label className="crm-label" htmlFor="edit-user-role">
              Role
            </label>
            <select
              id="edit-user-role"
              className="crm-input"
              value={editRole}
              onChange={(event) => setEditRole(event.target.value)}
            >
              {roles.map((role) => (
                <option key={role} value={role}>
                  {titleCase(role.replace('ROLE_', ''))}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="crm-label" htmlFor="user-access-profile">
              Access profile
            </label>
            <select
              id="user-access-profile"
              className="crm-input"
              value={profileId}
              onChange={(event) => setProfileId(event.target.value)}
            >
              <option value="">Use the selected role’s permissions</option>
              {profiles.map((profile) => (
                <option key={profile.id} value={profile.id}>
                  {profile.name}
                </option>
              ))}
            </select>
            <p className="crm-muted text-xs mt-2">
              A custom profile replaces the coarse role’s module permissions. Direct grants stay
              additive.
            </p>
          </div>
          <div>
            <label className="crm-label" htmlFor="user-hierarchy-role">
              Organization hierarchy role
            </label>
            <select
              id="user-hierarchy-role"
              className="crm-input"
              value={organizationRoleId}
              onChange={(event) => setOrganizationRoleId(event.target.value)}
            >
              <option value="">No hierarchy role</option>
              {organizationRoles.map((role) => (
                <option key={role.id} value={role.id}>
                  {role.name}
                </option>
              ))}
            </select>
          </div>
          <div>
            <h3 className="font-medium text-sm mb-2">Additional permissions</h3>
            <p className="crm-muted text-xs">
              These are direct grants in addition to the active role or profile. Inherited
              permissions remain effective when a direct grant is removed.
            </p>
            <div className="grid sm:grid-cols-2 gap-3 max-h-64 overflow-y-auto">
              {permissions.map((permission) => (
                <label className="flex items-start gap-2 text-xs" key={permission}>
                  <input
                    className="mt-0.5"
                    type="checkbox"
                    checked={direct.includes(permission)}
                    onChange={(event) =>
                      setDirect((previous) =>
                        event.target.checked
                          ? [...previous, permission]
                          : previous.filter((value) => value !== permission),
                      )
                    }
                  />
                  {titleCase(permission)}
                </label>
              ))}
            </div>
          </div>
          <details className="crm-muted text-xs">
            <summary className="cursor-pointer">Current effective permissions</summary>
            <p className="mt-2 leading-relaxed">
              {editing?.permissions?.map(titleCase).join(', ') || 'None'}
            </p>
          </details>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setEditing(null)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save access'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
