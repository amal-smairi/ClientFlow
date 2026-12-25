import { afterEach, describe, expect, it, vi } from 'vitest';
import { CRM_API, apiError } from './api';
const originalAdapter = CRM_API.defaults.adapter;
afterEach(() => {
  CRM_API.defaults.adapter = originalAdapter;
  vi.unstubAllGlobals();
});
describe('Gateway session handling', () => {
  it('uses same-origin canonical APIs and attaches the session only to protected requests', async () => {
    vi.stubGlobal('sessionStorage', { getItem: () => 'fixture-token' });
    const seen = [];
    CRM_API.defaults.adapter = async (config) => {
      seen.push(config);
      return { data: {}, status: 200, statusText: 'OK', headers: {}, config };
    };
    await CRM_API.get('/leads');
    await CRM_API.get('/public/campaigns/unsubscribe', { params: { token: 'fixture-link' } });
    expect(seen[0].baseURL).toBe('/api/v1');
    expect(seen[0].headers.get('Authorization')).toBe('Bearer fixture-token');
    expect(seen[1].headers.get('Authorization')).toBeUndefined();
  });
  it('shows safe permission and field validation feedback', () => {
    expect(apiError({ response: { status: 403, data: { message: 'internal details' } } })).toBe(
      'You do not have permission to perform this action.',
    );
    expect(
      apiError({
        response: {
          status: 400,
          data: { message: 'Validation failed.', fieldErrors: { email: 'Enter a valid email.' } },
        },
      }),
    ).toContain('email: Enter a valid email.');
  });
  it('does not let an old failed request sign out a newer session', async () => {
    const storage = new Map([['token', 'old-session']]);
    vi.stubGlobal('sessionStorage', {
      getItem: (key) => storage.get(key),
      removeItem: (key) => storage.delete(key),
    });
    let rejectRequest, start;
    const started = new Promise((resolve) => {
      start = resolve;
    });
    CRM_API.defaults.adapter = (config) =>
      new Promise((_, reject) => {
        rejectRequest = () => reject({ response: { status: 401 }, config });
        start();
      });
    const request = CRM_API.get('/leads').catch((error) => error);
    await started;
    storage.set('token', 'new-session');
    rejectRequest();
    await request;
    expect(storage.get('token')).toBe('new-session');
  });
});
