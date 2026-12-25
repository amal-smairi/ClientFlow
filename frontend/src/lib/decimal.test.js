import { describe, expect, it } from 'vitest';
import { decimalInput, decimalPercent, formatDecimalCurrency } from './decimal';
import { csvText, formatValue } from './crm';
describe('Exact financial decimal handling', () => {
  it('preserves entered digits when sending amounts to BigDecimal', () => {
    expect(decimalInput('9007199254740993.12')).toBe('9007199254740993.12');
    expect(decimalInput(' 0.10000001 ')).toBe('0.10000001');
    expect(() => decimalInput('NaN')).toThrow('must be numeric');
    expect(() => decimalInput('', 'Quantity', true)).toThrow('required');
  });
  it('formats large monetary strings without a Number conversion or lost cents', () => {
    expect(formatDecimalCurrency('9007199254740993.12').replace(/[^\d.-]/g, '')).toBe(
      '9007199254740993.12',
    );
    expect(formatDecimalCurrency('-0.05', 'USD').replace(/[^\d.-]/g, '')).toBe('-0.05');
    expect(formatValue('0.10000001', { type: 'currency' })).toContain('0.10000001');
    expect(formatDecimalCurrency('1.2e3').replace(/[^\d.-]/g, '')).toBe('1200.00');
    expect(formatDecimalCurrency('1e-3').replace(/[^\d.-]/g, '')).toBe('0.001');
  });
  it('keeps typed decimal exports importable while neutralizing textual spreadsheet formulas', () => {
    const exported = csvText(
      [{ amount: '-42.50', name: '-unsafe command' }],
      [
        { key: 'amount', type: 'currency' },
        { key: 'name', type: 'text' },
      ],
    );
    expect(exported).toContain('"-42.50","\'-unsafe command"');
  });
  it('calculates per-deal weighted forecasts using decimal coefficients', () => {
    expect(decimalPercent('9007199254740993.12', 50)).toBe('4503599627370496.56');
    expect(decimalPercent('0.1', 12.5)).toBe('0.0125');
    expect(decimalPercent('0', 100)).toBe('0');
    expect(decimalPercent('1.2e3', 25)).toBe('300');
  });
});
