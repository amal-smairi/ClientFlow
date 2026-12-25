const partsInZone = (value, timeZone) => {
  const date = value instanceof Date ? value : recordDate(value);
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(date);
  return Object.fromEntries(
    parts.filter((part) => part.type !== 'literal').map((part) => [part.type, part.value]),
  );
};
export const recordDate = (value) => {
  if (value instanceof Date) return value;
  if (typeof value === 'number') return new Date(value);
  let text = String(value).replace(/^(\d{4}-\d{2}-\d{2}) (\d{2}:\d{2})/, '$1T$2');
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/.test(text) && !/(Z|[+-]\d{2}:?\d{2})$/i.test(text))
    text += 'Z';
  return new Date(text);
};
export const dateInputValue = (date) =>
  date.getFullYear() +
  '-' +
  String(date.getMonth() + 1).padStart(2, '0') +
  '-' +
  String(date.getDate()).padStart(2, '0');
export const dateKeyInZone = (value, timeZone = 'Asia/Kolkata') => {
  if (typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value)) return value;
  const parts = partsInZone(value, timeZone);
  return parts.year + '-' + parts.month + '-' + parts.day;
};
export const localDateTimeInput = (value, timeZone = 'Asia/Kolkata') => {
  if (!value) return '';
  const parts = partsInZone(value, timeZone);
  return parts.year + '-' + parts.month + '-' + parts.day + 'T' + parts.hour + ':' + parts.minute;
};
export const utcDateTime = (value, timeZone = 'Asia/Kolkata') => {
  if (!value) return null;
  if (/(Z|[+-]\d{2}:?\d{2})$/i.test(value)) return recordDate(value).toISOString();
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?$/.exec(value);
  if (!match) throw new Error('Enter a valid date and time.');
  const [, year, month, day, hour, minute, second = '0'] = match;
  const naive = Date.UTC(
    Number(year),
    Number(month) - 1,
    Number(day),
    Number(hour),
    Number(minute),
    Number(second),
  );
  let result = naive;
  for (let attempt = 0; attempt < 3; attempt++) {
    const parts = partsInZone(new Date(result), timeZone);
    const shown = Date.UTC(
      Number(parts.year),
      Number(parts.month) - 1,
      Number(parts.day),
      Number(parts.hour),
      Number(parts.minute),
      Number(parts.second),
    );
    result += naive - shown;
  }
  const date = new Date(result);
  if (localDateTimeInput(date, timeZone) !== value.slice(0, 16))
    throw new Error(
      'That local time does not exist in the company time zone. Choose another time.',
    );
  return date.toISOString();
};
export const displayDateTime = (value, timeZone = 'Asia/Kolkata') => {
  if (!value) return '—';
  try {
    const dateOnly = typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value);
    return new Intl.DateTimeFormat(
      'en-IN',
      dateOnly
        ? { dateStyle: 'medium', timeZone: 'UTC' }
        : { dateStyle: 'medium', timeStyle: 'short', timeZone },
    ).format(recordDate(value));
  } catch {
    return 'Invalid date';
  }
};
