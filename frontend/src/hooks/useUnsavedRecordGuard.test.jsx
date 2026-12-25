import { describe, expect, it } from 'vitest';
import { act, renderHook } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import useUnsavedRecordGuard from './useUnsavedRecordGuard';

const wrapper = ({ children }) => (
  <MemoryRouter
    initialEntries={['/dashboard/leads/create']}
    future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
  >
    {children}
  </MemoryRouter>
);
const unloadIsBlocked = () =>
  !window.dispatchEvent(new Event('beforeunload', { cancelable: true }));

describe('Unsaved record browser guard', () => {
  it('guards actual draft differences and removes the native warning after revert, save, and unmount', () => {
    const defaults = { name: '', status: 'NEW', lines: [{ quantity: '1.00000000' }] };
    const { result, rerender, unmount } = renderHook(
      (draft) => useUnsavedRecordGuard({ active: true, formKey: 'user/leads/create', draft }),
      { wrapper, initialProps: defaults },
    );
    act(() => result.current.initialize(defaults));
    expect(result.current.dirty).toBe(false);
    expect(unloadIsBlocked()).toBe(false);
    rerender({ ...defaults, name: 'Unsaved' });
    expect(result.current.dirty).toBe(true);
    expect(unloadIsBlocked()).toBe(true);
    rerender(defaults);
    expect(result.current.dirty).toBe(false);
    expect(unloadIsBlocked()).toBe(false);
    rerender({ ...defaults, lines: [{ quantity: '2.00000000' }] });
    expect(unloadIsBlocked()).toBe(true);
    act(() => result.current.markSaved());
    expect(result.current.dirty).toBe(false);
    expect(unloadIsBlocked()).toBe(false);
    rerender({ ...defaults, name: 'Changed again' });
    expect(unloadIsBlocked()).toBe(true);
    unmount();
    expect(unloadIsBlocked()).toBe(false);
  });

  it('preserves the original baseline across metadata refresh and isolates a newly initialized form', () => {
    const initial = { name: 'Original', options: { one: 1, two: 2 } };
    const { result, rerender } = renderHook(
      ({ draft, formKey }) => useUnsavedRecordGuard({ active: true, formKey, draft }),
      { wrapper, initialProps: { draft: initial, formKey: 'edit/1' } },
    );
    act(() => result.current.initialize(initial));
    rerender({ draft: { name: 'Original', options: { two: 2, one: 1 } }, formKey: 'edit/1' });
    expect(result.current.dirty).toBe(false);
    rerender({ draft: { ...initial, name: 'Unsaved', addedField: '' }, formKey: 'edit/1' });
    act(() => result.current.initialize({ ...initial, addedField: '' }, true));
    expect(result.current.dirty).toBe(true);
    expect(unloadIsBlocked()).toBe(true);
    rerender({ draft: { name: 'Other record' }, formKey: 'edit/2' });
    act(() => result.current.initialize({ name: 'Other record' }));
    expect(result.current.dirty).toBe(false);
    expect(unloadIsBlocked()).toBe(false);
  });

  it('keeps same-page accessibility links usable without clearing the dirty draft', () => {
    const { result, rerender } = renderHook(
      (draft) => useUnsavedRecordGuard({ active: true, formKey: 'create', draft }),
      { wrapper, initialProps: { name: '' } },
    );
    act(() => result.current.initialize({ name: '' }));
    rerender({ name: 'Unsaved' });
    const anchor = document.createElement('a');
    anchor.href = window.location.origin + '/dashboard/leads/create#main-content';
    let reachedAnchor = false;
    anchor.addEventListener('click', (event) => {
      reachedAnchor = true;
      event.preventDefault();
    });
    document.body.append(anchor);
    act(() =>
      anchor.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, button: 0 })),
    );
    expect(reachedAnchor).toBe(true);
    expect(result.current.pending).toBeNull();
    expect(result.current.dirty).toBe(true);
    expect(unloadIsBlocked()).toBe(true);
    anchor.remove();
  });
});
