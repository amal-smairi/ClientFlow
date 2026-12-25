import { describe, expect, it, vi } from 'vitest';
import {
  DEFAULT_HOME_PREFERENCES,
  loadPersonalRecords,
  personalDealFilter,
  validateHomePreferences,
} from './homeModel';
import { CRM_API } from '../../services/api';

vi.mock('../../services/api', () => ({ CRM_API: { get: vi.fn() } }));

describe('Home query and preference contracts', () => {
  it('keeps the owner and company-local date while resolving closed stages per pipeline', () => {
    const filter = personalDealFilter(
      7,
      [
        { id: 3, stages: [{ code: 'DONE', closed: true }] },
        {
          id: 4,
          stages: [
            { code: 'DONE', closed: false },
            { code: 'WON', closed: true },
          ],
        },
      ],
      'Asia/Kolkata',
      new Date('2026-11-24T20:00:00Z'),
    );
    expect(filter.conditions.slice(0, 2)).toEqual([
      { field: 'assignedTo', operator: 'EQ', value: 7 },
      { field: 'expectedCloseDate', operator: 'GTE', value: '2026-11-25' },
    ]);
    const branches = filter.conditions[2].conditions;
    expect(branches[0].conditions).toEqual([
      { field: 'pipelineId', operator: 'EQ', value: 3 },
      { field: 'stage', operator: 'NE', value: 'DONE' },
    ]);
    expect(branches[1].conditions).toEqual([
      { field: 'pipelineId', operator: 'EQ', value: 4 },
      { field: 'stage', operator: 'NE', value: 'WON' },
    ]);
    expect(branches[2].conditions[0]).toEqual({ field: 'pipelineId', operator: 'IS_EMPTY' });
  });

  it('rejects unknown, repeated, and malformed saved layouts rather than inventing components', () => {
    for (const patch of [
      { components: ['tasks', 'tasks'] },
      { components: ['placeholder'] },
      { view: 'UNKNOWN' },
      { setupCollapsed: 'true' },
      { activeSetupStep: 'unknown' },
      { version: -1 },
    ])
      expect(() => validateHomePreferences({ ...DEFAULT_HOME_PREFERENCES, ...patch })).toThrow(
        /invalid/,
      );
    expect(
      validateHomePreferences({ ...DEFAULT_HOME_PREFERENCES, components: [] }).components,
    ).toEqual([]);
  });

  it('does not fall back to an unscoped request when identity, metadata, or a response is invalid', async () => {
    CRM_API.get.mockReset();
    await expect(loadPersonalRecords({ type: 'tasks', userId: undefined })).rejects.toThrow(
      /identity/,
    );
    await expect(loadPersonalRecords({ type: 'tasks', userId: 7 })).rejects.toThrow(
      /current access/,
    );
    expect(CRM_API.get).not.toHaveBeenCalled();
    CRM_API.get.mockResolvedValue({ data: {} });
    await expect(
      loadPersonalRecords({
        type: 'tasks',
        userId: 7,
        module: { key: 'tasks', apiPath: '/api/v1/tasks' },
      }),
    ).rejects.toThrow(/invalid record list/);
  });

  it('reports oversized pipeline filters as an error instead of an empty deal list', () => {
    expect(() =>
      personalDealFilter(
        7,
        Array.from({ length: 50 }, (_, id) => ({ id, stages: [] })),
        'Asia/Kolkata',
      ),
    ).toThrow(/Home query limit/);
  });
});
