import { createContext, useContext, useEffect, useState, useCallback, useMemo } from 'react';
import { getModuleMetadata, getOrganization, getUser, apiError } from '../services/api';

import { applyFieldPolicy } from '../lib/crm';
const WorkspaceContext = createContext(null);
export function WorkspaceProvider({ children }) {
  const [user, setUser] = useState(getUser);
  const [metadata, setMetadata] = useState([]);
  const [organization, setOrganization] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const loadWorkspace = useCallback(async () => {
    setLoading(true);
    setError('');
    const results = await Promise.allSettled([getModuleMetadata(), getOrganization()]);
    if (results[0].status === 'fulfilled') setMetadata(results[0].value);
    if (results[1].status === 'fulfilled') setOrganization(results[1].value);
    const failed = results.find((result) => result.status === 'rejected');
    if (failed) setError(apiError(failed.reason, 'Workspace settings could not be loaded.'));
    setLoading(false);
  }, []);
  const refreshMetadata = useCallback(async () => {
    const rows = await getModuleMetadata();
    setMetadata(rows);
    return rows;
  }, []);
  useEffect(() => {
    loadWorkspace();
  }, [loadWorkspace]);
  useEffect(() => {
    const update = () => setUser(getUser());
    window.addEventListener('auth-changed', update);
    return () => window.removeEventListener('auth-changed', update);
  }, []);
  const policies = JSON.stringify(user?.fieldPermissions || {});
  const admin = Boolean(user?.roles?.includes('ROLE_ADMIN'));
  const modules = useMemo(() => {
    if (admin) return metadata;
    return metadata.map((module) =>
      applyFieldPolicy(module, { fieldPermissions: JSON.parse(policies) }),
    );
  }, [metadata, policies, admin]);
  return (
    <WorkspaceContext.Provider
      value={{
        user,
        modules,
        organization,
        setOrganization,
        loading,
        error,
        loadWorkspace,
        refreshMetadata,
      }}
    >
      {children}
    </WorkspaceContext.Provider>
  );
}
export const useWorkspace = () => useContext(WorkspaceContext);
