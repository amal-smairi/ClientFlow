import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';

const fingerprint = (value) => {
  const ordered = (item) =>
    Array.isArray(item)
      ? item.map(ordered)
      : item && typeof item === 'object'
        ? Object.fromEntries(
            Object.keys(item)
              .sort()
              .map((key) => [key, ordered(item[key])]),
          )
        : item;
  return JSON.stringify(ordered(value));
};

export default function useUnsavedRecordGuard({ active, formKey, draft, locked = false }) {
  const location = useLocation();
  const navigate = useNavigate();
  const [baseline, setBaseline] = useState({ formKey: '', value: {} });
  const [pending, setPending] = useState(null);
  const dirty = useMemo(
    () =>
      active && baseline.formKey === formKey && fingerprint(draft) !== fingerprint(baseline.value),
    [active, baseline, formKey, draft],
  );
  const dirtyRef = useRef(dirty);
  dirtyRef.current = dirty;
  const initialize = useCallback(
    (initial, preserve = false) => {
      const value = structuredClone(initial);
      setBaseline((previous) => ({
        formKey,
        value: preserve && previous.formKey === formKey ? { ...value, ...previous.value } : value,
      }));
    },
    [formKey],
  );
  const markSaved = useCallback(() => {
    dirtyRef.current = false;
    setBaseline({ formKey, value: structuredClone(draft) });
    setPending(null);
  }, [formKey, draft]);
  const keepEditing = useCallback(() => setPending(null), []);
  const discardChanges = useCallback(() => {
    if (!pending || locked) return;
    dirtyRef.current = false;
    setBaseline({ formKey, value: structuredClone(draft) });
    setPending(null);
    navigate(pending);
  }, [pending, locked, formKey, draft, navigate]);

  useEffect(() => setPending(null), [location.key, formKey]);
  useEffect(() => {
    if (!active) return;
    const captureLink = (event) => {
      if (
        !dirtyRef.current ||
        event.defaultPrevented ||
        event.button !== 0 ||
        event.metaKey ||
        event.ctrlKey ||
        event.shiftKey ||
        event.altKey
      )
        return;
      const anchor = event.target instanceof Element ? event.target.closest('a[href]') : null;
      if (
        !anchor ||
        anchor.hasAttribute('download') ||
        (anchor.target && anchor.target !== '_self')
      )
        return;
      const destination = new URL(anchor.href, window.location.href);
      if (
        destination.origin !== window.location.origin ||
        !(destination.pathname === '/dashboard' || destination.pathname.startsWith('/dashboard/'))
      )
        return;
      if (destination.pathname === location.pathname && destination.search === location.search)
        return;
      const target = destination.pathname + destination.search + destination.hash;
      if (target === location.pathname + location.search + location.hash) return;
      event.preventDefault();
      event.stopPropagation();
      event.stopImmediatePropagation();
      setPending(target);
    };
    document.addEventListener('click', captureLink, true);
    return () => document.removeEventListener('click', captureLink, true);
  }, [active, location.pathname, location.search, location.hash]);
  useEffect(() => {
    if (!active || !dirty) return;
    const beforeUnload = (event) => {
      if (!dirtyRef.current) return;
      event.preventDefault();
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', beforeUnload);
    return () => window.removeEventListener('beforeunload', beforeUnload);
  }, [active, dirty]);

  return { dirty, pending, initialize, markSaved, keepEditing, discardChanges };
}
