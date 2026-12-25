import { describe, expect, it } from 'vitest';
import { dateKeyInZone, localDateTimeInput, recordDate, utcDateTime } from './dates';
describe('Company date and time handling', () => {
  it('treats server timestamps without offsets as UTC', () => {
    expect(recordDate('2026-11-24T08:00:00').toISOString()).toBe('2026-11-24T08:00:00.000Z');
    expect(recordDate('2026-11-24 08:00:00').toISOString()).toBe('2026-11-24T08:00:00.000Z');
    expect(recordDate(Date.UTC(2026, 10, 24, 8)).toISOString()).toBe('2026-11-24T08:00:00.000Z');
    expect(localDateTimeInput('2026-11-24T08:00:00', 'Asia/Kolkata')).toBe('2026-11-24T13:30');
  });
  it('converts a company-local activity time into an explicit UTC timestamp', () => {
    expect(utcDateTime('2026-11-24T13:30', 'Asia/Kolkata')).toBe('2026-11-24T08:00:00.000Z');
  });
  it('keeps date-only due dates unchanged across time zones', () => {
    expect(dateKeyInZone('2026-01-01', 'America/Los_Angeles')).toBe('2026-01-01');
    expect(dateKeyInZone('2026-01-01T02:00:00', 'America/Los_Angeles')).toBe('2025-12-31');
  });
  it('rejects a nonexistent local time at a daylight-saving transition', () => {
    expect(() => utcDateTime('2026-03-08T02:30', 'America/New_York')).toThrow('does not exist');
  });
});
