import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';

export default function ScrollToAnchor() {
  const { pathname, hash } = useLocation();
  useEffect(() => {
    if (!hash) {
      window.scrollTo({ top: 0, behavior: 'instant' });
      return;
    }
    let anchor;
    try {
      anchor = decodeURIComponent(hash.slice(1));
    } catch {
      return;
    }
    let frame;
    const scroll = () => {
      const element = document.getElementById(anchor);
      if (!element) return false;
      frame = requestAnimationFrame(() =>
        element.scrollIntoView({
          behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches
            ? 'instant'
            : 'smooth',
        }),
      );
      return true;
    };
    if (scroll()) return () => cancelAnimationFrame(frame);
    // Route chunks can mount after navigation; wait for their actual anchor.
    const observer = new MutationObserver(() => {
      if (scroll()) observer.disconnect();
    });
    observer.observe(document.body, { childList: true, subtree: true });
    const timeout = setTimeout(() => observer.disconnect(), 10000);
    return () => {
      observer.disconnect();
      clearTimeout(timeout);
      if (frame) cancelAnimationFrame(frame);
    };
  }, [pathname, hash]);
  return null;
}
