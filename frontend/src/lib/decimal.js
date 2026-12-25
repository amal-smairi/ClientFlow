export const isDecimal = (value) =>
  /^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?$/.test(String(value).trim()) &&
  String(value).length <= 128 &&
  Number.isFinite(Number(value));

// Validation may inspect the magnitude, but the original decimal text is sent to BigDecimal.
export const decimalInput = (value, label = 'Amount', required = false) => {
  if (value === null || value === undefined || String(value).trim() === '') {
    if (required) throw new Error(label + ' is required.');
    return null;
  }
  if (!isDecimal(value)) throw new Error(label + ' must be numeric.');
  return String(value).trim();
};

export const formatDecimalCurrency = (value, currency = 'INR') => {
  const text = decimalInput(value, 'Amount', true);
  const match = /^([+-]?)(\d*)(?:\.(\d*))?(?:[eE]([+-]?\d+))?$/.exec(text);
  const integer = match[2] || '0';
  const digits = integer + (match[3] || '');
  const point = integer.length + Number(match[4] || 0);
  if (Math.abs(point) > 100) throw new Error('Amount is outside the display range.');
  const whole = point <= 0 ? '0' : digits.slice(0, point).padEnd(point, '0');
  const fraction = (
    point < 0 ? '0'.repeat(-point) + digits : digits.slice(Math.max(0, point))
  ).replace(/0+$/, '');
  if (fraction.length > 20) throw new Error('Amount exceeds the supported decimal precision.');
  const wholeNumber = BigInt(whole || '0');
  const negative = match[1] === '-' && (wholeNumber !== 0n || /[1-9]/.test(fraction));
  const defaults = new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
  }).resolvedOptions();
  const precision = Math.max(defaults.maximumFractionDigits, fraction.length);
  const formatter = new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: precision,
    maximumFractionDigits: precision,
  });
  const negativeZero = negative && wholeNumber === 0n;
  const formattedInteger = negative ? -(wholeNumber || 1n) : wholeNumber;
  return formatter
    .formatToParts(formattedInteger)
    .map((part) =>
      part.type === 'fraction'
        ? fraction.padEnd(precision, '0')
        : part.type === 'integer' && negativeZero
          ? '0'
          : part.value,
    )
    .join('');
};

export const decimalPercent = (value, percentage) => {
  const parts = (input) => {
    const text = decimalInput(input, 'Forecast amount', true);
    const match = /^([+-]?)(\d*)(?:\.(\d*))?(?:[eE]([+-]?\d+))?$/.exec(text);
    const fraction = match[3] || '';
    const exponent = Number(match[4] || 0);
    if (Math.abs(exponent) > 30) throw new Error('Forecast amount exceeds supported precision.');
    let coefficient = BigInt((match[2] || '0') + fraction);
    let scale = fraction.length - exponent;
    if (scale < 0) {
      coefficient *= 10n ** BigInt(-scale);
      scale = 0;
    }
    return { coefficient: match[1] === '-' ? -coefficient : coefficient, scale };
  };
  const amount = parts(value);
  const rate = parts(percentage);
  const product = amount.coefficient * rate.coefficient;
  const scale = amount.scale + rate.scale + 2;
  const digits = (product < 0n ? -product : product).toString().padStart(scale + 1, '0');
  const fraction = digits.slice(-scale).replace(/0+$/, '');
  return (product < 0n ? '-' : '') + digits.slice(0, -scale) + (fraction ? '.' + fraction : '');
};
