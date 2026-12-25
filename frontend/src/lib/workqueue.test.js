import { describe, expect, it } from 'vitest';
import {
  activityConstraint,
  calendarPeriodBounds,
  suggestedWorkqueues,
  completionStatus,
  ownerConstraint,
  parseQueuePage,
  queueFilter,
  savedQueueConfiguration,
  visibleRecordName,
} from './workqueue';

const activity = (key) => ({
  key,
  permission: 'CUSTOMERS',
  fields: [
    { key: 'subject', label: 'Subject', type: 'text' },
    { key: 'assignedTo', type: 'user' },
    {
      key: 'status',
      type: 'select',
      options: ['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'],
    },
    { key: 'dueDate', type: 'date' },
    { key: 'startTime', type: 'datetime' },
  ],
});
const nodes = (node) => (node.conditions ? node.conditions.flatMap(nodes) : [node]);
describe('Workqueue constraints', () => {
  it('excludes every closed status and pins owner even when a saved filter selects another owner', () => {
    const filter = queueFilter(activity('tasks'), 7, {
      activity: true,
      period: 'all',
      filter: { field: 'assignedTo', operator: 'EQ', value: 9 },
    });
    expect(nodes(filter)).toContainEqual({ field: 'assignedTo', operator: 'EQ', value: 7 });
    expect(
      nodes(filter)
        .filter((node) => node.field === 'status')
        .map((node) => node.value),
    ).toEqual(['NOT_STARTED', 'IN_PROGRESS']);
    expect(filter.operator).toBe('AND');
  });
  it('uses company calendar dates and an exclusive next-day meeting boundary', () => {
    const now = new Date('2026-12-31T20:00:00Z');
    expect(
      nodes(activityConstraint(activity('tasks'), 'today', 'Asia/Kolkata', now)),
    ).toContainEqual({ field: 'dueDate', operator: 'LT', value: '2027-01-02' });
    expect(
      nodes(activityConstraint(activity('meetings'), 'today', 'Asia/Kolkata', now)),
    ).toContainEqual({ field: 'startTime', operator: 'LT', value: '2027-01-01T18:30:00.000Z' });
    const week = nodes(activityConstraint(activity('tasks'), 'week', 'Asia/Kolkata', now));
    expect(week).toContainEqual({ field: 'dueDate', operator: 'GTE', value: '2027-01-01' });
    expect(week).toContainEqual({ field: 'dueDate', operator: 'LT', value: '2027-01-08' });
  });
  it('handles daylight-saving transitions with seven calendar days rather than 168 fixed hours', () => {
    const week = nodes(
      activityConstraint(
        activity('calls'),
        'week',
        'America/New_York',
        new Date('2026-03-06T15:00:00Z'),
      ),
    );
    expect(week).toContainEqual({
      field: 'startTime',
      operator: 'GTE',
      value: '2026-03-06T05:00:00.000Z',
    });
    expect(week).toContainEqual({
      field: 'startTime',
      operator: 'LT',
      value: '2026-03-13T04:00:00.000Z',
    });
  });
  it('rejects unavailable owner/status fields rather than broadening a personal open queue', () => {
    expect(() => ownerConstraint({ key: 'tasks', fields: [] }, 7)).toThrow('owner field');
    expect(() =>
      activityConstraint(
        {
          ...activity('tasks'),
          fields: activity('tasks').fields.filter((field) => field.key !== 'status'),
        },
        'all',
        'UTC',
      ),
    ).toThrow('statuses');
    expect(ownerConstraint({ key: 'campaigns', fields: [{ key: 'createdBy' }] }, 7)).toEqual({
      field: 'createdBy',
      operator: 'EQ',
      value: 7,
    });
  });
  it('distinguishes malformed pages from real zero and rejects invalid saved JSON', () => {
    expect(() => parseQueuePage({ content: [] })).toThrow('invalid page');
    expect(parseQueuePage({ content: [], totalElements: 0, totalPages: 0 }).totalPages).toBe(1);
    expect(() => savedQueueConfiguration({ configuration: '{' })).toThrow('invalid configuration');
  });
  it('honors status field write permissions and excludes hidden names from record labels', () => {
    const module = activity('tasks');
    const user = { id: 7, permissions: ['READ_CUSTOMERS', 'WRITE_CUSTOMERS'] };
    expect(completionStatus(module, user)).toBe('COMPLETED');
    expect(
      completionStatus(
        {
          ...module,
          fields: module.fields.map((field) =>
            field.key === 'status' ? { ...field, readOnly: true } : field,
          ),
        },
        user,
      ),
    ).toBeNull();
    expect(completionStatus(module, { ...user, permissions: ['READ_CUSTOMERS'] })).toBeNull();
    expect(visibleRecordName({ id: 4, subject: 'Hidden subject' }, { fields: [] })).toBe(
      'Record #4',
    );
  });
  it.each([
    ['todayOnly', '2026-12-31T12:00:00Z', { start: '2026-12-31', end: '2027-01-01' }],
    ['tomorrow', '2026-12-31T12:00:00Z', { start: '2027-01-01', end: '2027-01-02' }],
    ['thisWeek', '2027-01-03T12:00:00Z', { start: '2026-12-28', end: '2027-01-04' }],
    ['nextWeek', '2027-01-03T12:00:00Z', { start: '2027-01-04', end: '2027-01-11' }],
    ['thisMonth', '2028-02-29T12:00:00Z', { start: '2028-02-01', end: '2028-03-01' }],
    ['nextMonth', '2026-12-31T12:00:00Z', { start: '2027-01-01', end: '2027-02-01' }],
    ['nextMonth', '2026-01-31T12:00:00Z', { start: '2026-02-01', end: '2026-03-01' }],
  ])('uses calendar boundaries for %s at %s', (period, now, expected) => {
    expect(calendarPeriodBounds(period, 'Asia/Kolkata', new Date(now))).toEqual(expected);
  });
  it('supports a leap-day specific date and rejects missing or nonexistent dates', () => {
    expect(calendarPeriodBounds('specific', 'UTC', new Date(), '2028-02-29')).toEqual({
      start: '2028-02-29',
      end: '2028-03-01',
    });
    for (const date of ['', '2026-02-30', 'invalid'])
      expect(() =>
        activityConstraint(activity('tasks'), 'specific', 'UTC', new Date(), date),
      ).toThrow('valid date');
    const filter = queueFilter(activity('tasks'), 7, {
      activity: true,
      period: 'specific',
      date: '2028-02-29',
      timeZone: 'UTC',
    });
    expect(nodes(filter)).toContainEqual({
      field: 'dueDate',
      operator: 'GTE',
      value: '2028-02-29',
    });
    expect(nodes(filter)).toContainEqual({ field: 'dueDate', operator: 'LT', value: '2028-03-01' });
  });
  it('uses actual local midnight offsets for short DST days and month spans', () => {
    const day = nodes(
      activityConstraint(
        activity('meetings'),
        'todayOnly',
        'America/New_York',
        new Date('2026-03-08T15:00:00Z'),
      ),
    );
    expect(day).toContainEqual({
      field: 'startTime',
      operator: 'GTE',
      value: '2026-03-08T05:00:00.000Z',
    });
    expect(day).toContainEqual({
      field: 'startTime',
      operator: 'LT',
      value: '2026-03-09T04:00:00.000Z',
    });
    const month = nodes(
      activityConstraint(
        activity('calls'),
        'nextMonth',
        'America/New_York',
        new Date('2026-10-15T15:00:00Z'),
      ),
    );
    expect(month).toContainEqual({
      field: 'startTime',
      operator: 'GTE',
      value: '2026-11-01T04:00:00.000Z',
    });
    expect(month).toContainEqual({
      field: 'startTime',
      operator: 'LT',
      value: '2026-12-01T05:00:00.000Z',
    });
  });
  it('offers only supported suggested actions and labels history or Hot classification gaps pending', () => {
    const deal = {
      key: 'deals',
      fields: [
        { key: 'assignedTo', type: 'user' },
        { key: 'expectedCloseDate', type: 'date' },
        { key: 'stage', type: 'select', options: ['NEW', 'CLOSED_WON', 'CLOSED_LOST'] },
      ],
    };
    const suggestions = suggestedWorkqueues(
      [
        activity('tasks'),
        activity('calls'),
        activity('meetings'),
        deal,
        { key: 'leads' },
        { key: 'contacts' },
      ],
      'UTC',
      new Date('2026-12-31T12:00:00Z'),
    );
    expect(suggestions).toHaveLength(8);
    expect(suggestions.filter((entry) => !entry.pending).map((entry) => entry.label)).toEqual([
      'Deals closing next week',
      'My Tasks',
      'My Scheduled Calls',
      'My Meetings',
    ]);
    const closing = suggestions.find((entry) => entry.key === 'closing-deals');
    expect(nodes(closing.filter)).toContainEqual({
      field: 'expectedCloseDate',
      operator: 'GTE',
      value: '2027-01-04',
    });
    expect(nodes(closing.filter)).toContainEqual({
      field: 'expectedCloseDate',
      operator: 'LT',
      value: '2027-01-11',
    });
    expect(closing.name).toContain('2027-01-04 to 2027-01-10');
    const calls = suggestions.find((entry) => entry.key === 'scheduled-calls');
    expect(nodes(calls.filter)).toContainEqual({ field: 'startTime', operator: 'IS_NOT_EMPTY' });
    expect(nodes(calls.filter)).toContainEqual({
      field: 'status',
      operator: 'EQ',
      value: 'NOT_STARTED',
    });
  });
});
