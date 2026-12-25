import { describe, expect, it } from 'vitest';
import {
  compileModuleFilterDraft,
  moduleFilterDraft,
  moduleViewQuery,
  readModuleQuery,
  savedModuleView,
  validateModuleFilter,
} from './moduleViewState';

const fields = [
  { key: 'name', label: 'Name', type: 'text' },
  { key: 'status', label: 'Status', type: 'select', options: ['NEW', 'QUALIFIED'] },
  { key: 'amount', label: 'Amount', type: 'currency' },
  { key: 'active', label: 'Active', type: 'boolean' },
  { key: 'dueDate', label: 'Due date', type: 'date' },
  { key: 'startTime', label: 'Start time', type: 'datetime' },
  { key: 'details', label: 'Details', type: 'json' },
];

describe('Module list view contracts', () => {
  it('validates nested typed conditions and keeps precise numbers and false values', () => {
    const tree = {
      operator: 'AND',
      conditions: [
        { field: 'amount', operator: 'GTE', value: '9007199254740991.12345678' },
        {
          operator: 'OR',
          conditions: [
            { field: 'active', operator: 'EQ', value: false },
            { field: 'name', operator: 'IS_EMPTY' },
          ],
        },
      ],
    };
    expect(validateModuleFilter(tree, fields)).toEqual(tree);
    for (const invalid of [
      { field: 'companyId', operator: 'EQ', value: 'other-company' },
      { field: 'details', operator: 'CONTAINS', value: 'private' },
      { field: 'amount', operator: 'CONTAINS', value: '100' },
      { field: 'amount', operator: 'EQ', value: '1e999999' },
      { field: 'amount', operator: 'EQ', value: '0.123456789' },
      { field: 'dueDate', operator: 'EQ', value: '2027-02-30' },
      { operator: 'OR', conditions: [] },
    ])
      expect(() => validateModuleFilter(invalid, fields)).toThrow();
  });
  it('round-trips all saved list settings through the URL and supports old status views', () => {
    const configuration = {
      search: 'Studio',
      sort: 'amount,desc',
      size: 20,
      columns: ['amount', 'name'],
      compact: true,
      wrap: true,
      filter: { field: 'status', operator: 'EQ', value: 'QUALIFIED' },
    };
    const params = new URLSearchParams();
    Object.entries(moduleViewQuery(configuration, '7', 2)).forEach(([key, value]) => {
      if (value !== null) params.set(key, String(value));
    });
    expect(readModuleQuery(params, fields)).toEqual({
      ...configuration,
      view: '7',
      page: 2,
      snapshot: true,
    });
    expect(savedModuleView(JSON.stringify({ filterValue: 'NEW' }), fields).filter).toEqual({
      field: 'status',
      operator: 'EQ',
      value: 'NEW',
    });
    expect(() => readModuleQuery(new URLSearchParams('size=2.5'), fields)).toThrow();
    expect(() => savedModuleView({ columns: [] }, fields)).toThrow();
    expect(() => savedModuleView({ sort: 'details,asc' }, fields)).toThrow();
  });
  it('preserves an existing datetime precisely unless the user edits its local value', () => {
    const filter = { field: 'startTime', operator: 'GTE', value: '2026-11-24T10:15:30.123456Z' };
    const draft = moduleFilterDraft(filter, fields, 'Asia/Kolkata');
    expect(draft.conditions[0].value).toBe('2026-11-24T15:45');
    expect(compileModuleFilterDraft(draft, fields, 'Asia/Kolkata')).toEqual(filter);
    draft.conditions[0].value = '2026-11-24T16:00';
    expect(compileModuleFilterDraft(draft, fields, 'Asia/Kolkata').value).toBe(
      '2026-11-24T10:30:00.000Z',
    );
  });
});
