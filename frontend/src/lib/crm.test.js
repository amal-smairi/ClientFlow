import { describe, expect, it } from 'vitest';
import {
  canWriteModule,
  canManage,
  applyFieldPolicy,
  canAccessOwnedRecord,
  csvText,
  formatValue,
  modulePath,
  normalizePage,
  recordData,
  recordName,
} from './crm';

describe('CRM data contracts', () => {
  it('flattens stored generic data while keeping the server record identity', () => {
    expect(recordData({ id: 9, data: '{"id":2,"name":"Sample quote"}' })).toEqual({
      id: 9,
      name: 'Sample quote',
    });
    expect(recordName({ data: { firstName: 'Asha', lastName: 'Rao' } })).toBe('Asha Rao');
  });
  it('retains server pagination even when the current page is empty', () => {
    expect(
      normalizePage({ content: [], totalElements: 72, number: 3, size: 20, totalPages: 4 }),
    ).toMatchObject({ number: 3, totalElements: 72, totalPages: 4 });
  });
  it('accepts only canonical gateway module paths', () => {
    expect(modulePath({ key: 'contacts', apiPath: '/api/v1/contacts' })).toBe('/contacts');
    expect(() => modulePath({ apiPath: 'https://untrusted.example/api' })).toThrow();
  });
  it('quotes cells and neutralizes spreadsheet formulas in CSV exports', () => {
    const text = csvText(
      [{ name: '=HYPERLINK("x")', description: 'Hello,\nworld' }],
      [
        { key: 'name', label: 'Name' },
        { key: 'description', label: 'Description' },
      ],
    );
    expect(text).toContain('"\'=HYPERLINK(""x"")"');
    expect(text).toContain('"Hello,\nworld"');
  });
  it('keeps exported numeric, boolean, and date values suitable for import', () => {
    const text = csvText(
      [{ amount: -42.5, active: false, dueDate: '2026-11-24' }],
      [
        { key: 'amount', label: 'Amount', type: 'currency' },
        { key: 'active', label: 'Active', type: 'boolean' },
        { key: 'dueDate', label: 'Due', type: 'date' },
      ],
    );
    expect(text).toContain('"-42.5","false","2026-11-24"');
  });
  it('does not grant record writes from user-administration access alone', () => {
    expect(canManage({ roles: ['ROLE_USER'], permissions: ['MANAGE_USERS'] })).toBe(false);
    expect(
      canWriteModule(
        { id: 2, roles: ['ROLE_USER'], permissions: ['MANAGE_USERS'] },
        { key: 'deals', permission: 'DEALS' },
      ),
    ).toBe(false);
    expect(
      canWriteModule(
        { id: 2, roles: ['ROLE_SALES'], permissions: ['WRITE_DEALS'] },
        { key: 'deals', permission: 'DEALS' },
      ),
    ).toBe(true);
  });
  it('renders malformed amounts and explicit false values truthfully', () => {
    expect(formatValue('false', { type: 'boolean' })).toBe('No');
    expect(formatValue('bad', { type: 'currency' })).toBe('Invalid amount');
  });
  it('hides protected fields and makes non-writable fields read-only', () => {
    const result = applyFieldPolicy(
      { key: 'contacts', fields: [{ key: 'email' }, { key: 'phone' }, { key: 'firstName' }] },
      {
        roles: ['ROLE_USER'],
        fieldPermissions: {
          contacts: { email: { read: false, write: false }, phone: { read: true, write: false } },
        },
      },
    );
    expect(result.fields.map((field) => field.key)).toEqual(['phone', 'firstName']);
    expect(result.fields[0].readOnly).toBe(true);
  });
  it('applies activity fallback policies while allowing administrator access', () => {
    const module = { key: 'tasks', fields: [{ key: 'description' }] };
    const policy = { activities: { description: { read: false, write: false } } };
    expect(
      applyFieldPolicy(module, { roles: ['ROLE_USER'], fieldPermissions: policy }).fields,
    ).toEqual([]);
    expect(
      applyFieldPolicy(module, { roles: ['ROLE_ADMIN'], fieldPermissions: policy }).fields,
    ).toEqual(module.fields);
  });
  it('limits ownership actions to the owner or a permitted descendant role', () => {
    const user = {
      id: 1,
      roles: ['ROLE_USER'],
      managedUserIds: [2],
      moduleSharing: { tickets: { write: 'HIERARCHY' } },
    };
    expect(canAccessOwnedRecord(user, { key: 'cases' }, { assignedTo: 2 })).toBe(true);
    expect(canAccessOwnedRecord(user, { key: 'cases' }, { assignedTo: 3 })).toBe(false);
    expect(canAccessOwnedRecord(user, { key: 'leads' }, { assignedTo: 2 })).toBe(false);
  });
});
