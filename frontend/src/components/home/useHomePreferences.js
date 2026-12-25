import { useCallback, useEffect, useRef, useState } from 'react';
import { CRM_API, apiError } from '../../services/api';
import { DEFAULT_HOME_PREFERENCES, validateHomePreferences } from './homeModel';

export default function useHomePreferences(scope) {
  const [preferences, setPreferences] = useState(DEFAULT_HOME_PREFERENCES);
  const [loading, setLoading] = useState(true);
  const [loaded, setLoaded] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [conflicted, setConflicted] = useState(false);
  const current = useRef(DEFAULT_HOME_PREFERENCES);
  const currentScope = useRef(scope);
  const mounted = useRef(true);
  const busy = useRef(false);
  const available = useRef(false);
  const generation = useRef(0);
  currentScope.current = scope;
  const reload = useCallback(async () => {
    if (busy.current) return false;
    const request = ++generation.current;
    setLoading(true);
    setError('');
    try {
      const response = await CRM_API.get('/platform/home-preferences');
      const next = validateHomePreferences(response.data);
      if (!mounted.current || currentScope.current !== scope || request !== generation.current)
        return false;
      current.current = next;
      available.current = true;
      setPreferences(next);
      setLoaded(true);
      setConflicted(false);
      return true;
    } catch (failure) {
      if (mounted.current && currentScope.current === scope && request === generation.current) {
        available.current = false;
        setLoaded(false);
        setError(
          apiError(
            failure,
            'Your saved Home layout could not be loaded. Reload it before customizing.',
          ),
        );
      }
      return false;
    } finally {
      if (mounted.current && currentScope.current === scope && request === generation.current)
        setLoading(false);
    }
  }, [scope]);
  useEffect(() => {
    mounted.current = true;
    available.current = false;
    busy.current = false;
    setSaving(false);
    current.current = DEFAULT_HOME_PREFERENCES;
    setPreferences(DEFAULT_HOME_PREFERENCES);
    setLoaded(false);
    reload();
    return () => {
      mounted.current = false;
      generation.current += 1;
    };
  }, [reload]);
  const save = useCallback(
    async (patch) => {
      if (busy.current || !available.current || currentScope.current !== scope) return false;
      let next;
      try {
        next = validateHomePreferences({ ...current.current, ...patch });
      } catch (failure) {
        setError(apiError(failure));
        return false;
      }
      busy.current = true;
      const request = ++generation.current;
      const previous = current.current;
      setPreferences(next);
      setSaving(true);
      setError('');
      try {
        const response = await CRM_API.put('/platform/home-preferences', next);
        const stored = validateHomePreferences(response.data);
        if (!mounted.current || currentScope.current !== scope || request !== generation.current)
          return false;
        current.current = stored;
        setPreferences(stored);
        return true;
      } catch (failure) {
        if (mounted.current && currentScope.current === scope && request === generation.current) {
          setPreferences(previous);
          setError(apiError(failure));
          if (failure.response?.status === 409) {
            available.current = false;
            setConflicted(true);
          }
        }
        return false;
      } finally {
        if (mounted.current && currentScope.current === scope && request === generation.current) {
          busy.current = false;
          setSaving(false);
        }
      }
    },
    [scope],
  );
  return { preferences, loading, loaded, saving, error, conflicted, reload, save };
}
