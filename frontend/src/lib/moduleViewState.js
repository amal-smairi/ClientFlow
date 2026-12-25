import { localDateTimeInput, utcDateTime } from './dates';

const structured = (field) =>
  field.key === 'lineItems' || ['json', 'lineitems'].includes(String(field.type).toLowerCase());
const typeOf = (field) => String(field.type || 'text').toLowerCase();
const references = ['user', 'account', 'contact', 'pipeline', 'lookup', 'reference'];
const numbers = ['number', 'integer', 'decimal', 'currency', 'money', ...references];
const emptyOperators = ['IS_EMPTY', 'IS_NOT_EMPTY'];
const fail = (message) => {
  throw new Error(message);
};

export function moduleTableFields(fields) {
  const result = fields.filter((field) => field.key !== 'lineItems');
  for (const field of [
    { key: 'id', label: 'Record ID', type: 'integer' },
    { key: 'createdAt', label: 'Created time', type: 'datetime' },
    { key: 'updatedAt', label: 'Modified time', type: 'datetime' },
  ])
    if (!result.some((item) => item.key === field.key))
      result.push({ ...field, readOnly: true, timeZone: fields[0]?.timeZone });
  return result;
}

export const defaultModuleColumns = (fields) => {
  const result = fields
    .filter((field) => !structured(field) && !['textarea', 'richtext'].includes(typeOf(field)))
    .slice(0, 6)
    .map((field) => field.key);
  return result.length ? result : ['id'];
};
export const moduleFilterFields = (fields) => fields.filter((field) => !structured(field));
export const moduleSortFields = (fields) =>
  moduleTableFields(fields).filter((field) => !structured(field));
export const moduleFilterOperators = (field) => {
  if (!field || structured(field)) return [];
  const type = typeOf(field);
  if (type === 'boolean' || type === 'select') return ['EQ', 'NE', ...emptyOperators];
  return numbers.includes(type) || ['date', 'datetime'].includes(type)
    ? ['EQ', 'NE', 'GT', 'GTE', 'LT', 'LTE', ...emptyOperators]
    : ['EQ', 'NE', 'CONTAINS', ...emptyOperators];
};

function decimal(value, field) {
  const text = String(value).trim();
  const match = /^([+-]?)(\d*)(?:\.(\d*))?(?:[eE]([+-]?\d+))?$/.exec(text);
  if (!match || !(match[2] || match[3]) || text.length > 128)
    fail(field.label + ' needs a valid number.');
  const exponent = Number(match[4] || 0);
  const precision = ((match[2] || '') + (match[3] || '')).replace(/^0+/, '').length || 1;
  const scale = (match[3] || '').length - exponent;
  if (!Number.isSafeInteger(exponent) || precision > 28 || scale > 8 || precision - scale > 20)
    fail(field.label + ' exceeds the supported numeric precision.');
  if (references.includes(typeOf(field)) || typeOf(field) === 'integer') {
    if (!/^[+-]?\d+$/.test(text)) fail(field.label + ' needs a whole number.');
    const integer = BigInt(text);
    if (integer > 9223372036854775807n || integer < -9223372036854775808n)
      fail(field.label + ' is outside the supported range.');
  }
  return text;
}

function date(value, field) {
  if (typeof value !== 'string') fail(field.label + ' needs a valid date.');
  const day = value.slice(0, 10);
  if (
    !/^\d{4}-\d{2}-\d{2}$/.test(day) ||
    Number(day.slice(0, 4)) < 1000 ||
    !Number.isFinite(Date.parse(day + 'T00:00:00Z')) ||
    new Date(day + 'T00:00:00Z').toISOString().slice(0, 10) !== day
  )
    fail(field.label + ' needs a valid calendar date.');
  if (typeOf(field) === 'date') {
    if (value !== day) fail(field.label + ' needs a date without a time.');
  } else if (
    !/^\d{4}-\d{2}-\d{2}T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?(?:Z|[+-](?:0\d|1[0-8]):[0-5]\d)?$/.test(
      value,
    ) ||
    !Number.isFinite(Date.parse(/(?:Z|[+-]\d{2}:\d{2})$/.test(value) ? value : value + 'Z'))
  )
    fail(field.label + ' needs a valid date and time.');
  return value;
}

export function validateModuleFilter(raw, fields) {
  if (raw === null || raw === undefined || raw === '') return null;
  let source = raw;
  if (typeof raw === 'string') {
    if (raw.length > 16000) fail('The filter is too large. Use fewer conditions.');
    try {
      source = JSON.parse(raw);
    } catch {
      fail('The filter must contain valid conditions.');
    }
  }
  const available = new Map(moduleFilterFields(fields).map((field) => [field.key, field]));
  let count = 0;
  const visit = (node, depth) => {
    if (!node || typeof node !== 'object' || Array.isArray(node) || depth > 8 || ++count > 100)
      fail('The filter is invalid or has too many nested conditions.');
    const operator = node.operator;
    if (operator === 'AND' || operator === 'OR') {
      if (
        Object.keys(node).some((key) => !['operator', 'conditions'].includes(key)) ||
        !Array.isArray(node.conditions) ||
        !node.conditions.length
      )
        fail('Each filter group needs at least one condition.');
      const conditions = node.conditions.map((child) => visit(child, depth + 1));
      return conditions.length === 1 ? conditions[0] : { operator, conditions };
    }
    const field = available.get(node.field);
    if (!field) fail('The filter uses a field that is unavailable in this module.');
    if (
      Object.keys(node).some((key) => !['field', 'operator', 'value', 'type'].includes(key)) ||
      !moduleFilterOperators(field).includes(operator)
    )
      fail('Choose a supported condition for ' + field.label + '.');
    const result = { field: field.key, operator };
    if (emptyOperators.includes(operator)) return result;
    const value = node.value;
    if (
      value === null ||
      value === undefined ||
      typeof value === 'object' ||
      (typeof value === 'string' && !value.trim())
    )
      fail('Enter a value for ' + field.label + '.');
    const type = typeOf(field);
    if (numbers.includes(type)) result.value = decimal(value, field);
    else if (type === 'date' || type === 'datetime') result.value = date(value, field);
    else if (type === 'boolean') {
      if (![true, false, 'true', 'false'].includes(value))
        fail('Choose true or false for ' + field.label + '.');
      result.value = value === true || value === 'true';
    } else {
      if (typeof value !== 'string' || value.length > 1000)
        fail(field.label + ' needs text of at most 1000 characters.');
      const choices = (field.options || []).map((option) =>
        String(typeof option === 'object' ? option.value : option),
      );
      if (type === 'select' && choices.length && !choices.includes(value))
        fail('Choose a listed value for ' + field.label + '.');
      result.value = value;
    }
    return result;
  };
  const filter = visit(source, 0);
  if (encodeURIComponent(JSON.stringify(filter)).length > 6000)
    fail('The filter is too large. Use shorter values or fewer conditions.');
  return filter;
}

export const countModuleConditions = (filter) =>
  !filter
    ? 0
    : filter.conditions
      ? filter.conditions.reduce((count, child) => count + countModuleConditions(child), 0)
      : 1;

export const newModuleCondition = (fields) => ({
  field: moduleFilterFields(fields)[0]?.key || '',
  operator: 'EQ',
  value: '',
});
export function moduleFilterDraft(filter, fields, timeZone) {
  const visit = (node) =>
    node.conditions
      ? { ...node, conditions: node.conditions.map(visit) }
      : typeOf(fields.find((field) => field.key === node.field) || {}) === 'datetime' && node.value
        ? {
            ...node,
            value: localDateTimeInput(node.value, timeZone),
            originalDateValue: node.value,
            originalDateDisplay: localDateTimeInput(node.value, timeZone),
          }
        : { ...node, value: node.value ?? '' };
  return filter
    ? filter.conditions
      ? visit(filter)
      : { operator: 'AND', conditions: [visit(filter)] }
    : { operator: 'AND', conditions: [newModuleCondition(fields)] };
}
export function compileModuleFilterDraft(draft, fields, timeZone) {
  const visit = (node) => {
    if (node.conditions) return { ...node, conditions: node.conditions.map(visit) };
    const field = fields.find((item) => item.key === node.field);
    return {
      field: node.field,
      operator: node.operator,
      value: node.value,
      ...(!emptyOperators.includes(node.operator) && field && typeOf(field) === 'datetime'
        ? {
            value:
              node.originalDateValue && node.value === node.originalDateDisplay
                ? node.originalDateValue
                : utcDateTime(node.value, timeZone),
          }
        : {}),
    };
  };
  return validateModuleFilter(visit(draft), fields);
}

const integerControl = (raw, fallback, min, max, label) => {
  if (raw === undefined || raw === null) return fallback;
  if (!/^\d+$/.test(String(raw)) || Number(raw) < min || Number(raw) > max)
    fail('Choose a valid ' + label + '.');
  return Number(raw);
};
const flag = (value, label) => {
  if (value === undefined || value === null || value === false || value === '0') return false;
  if (value === true || value === '1') return true;
  return fail('Choose a valid ' + label + ' option.');
};
function configuration(raw, fields) {
  const table = moduleTableFields(fields);
  const columns = raw.columns ?? defaultModuleColumns(fields);
  if (
    !Array.isArray(columns) ||
    !columns.length ||
    columns.length > 100 ||
    new Set(columns).size !== columns.length ||
    columns.some((key) => !table.some((field) => field.key === key))
  )
    fail('Choose at least one available column, without duplicates.');
  const sort = raw.sort ?? 'createdAt,desc';
  const [sortKey, direction, extra] = typeof sort === 'string' ? sort.split(',') : [];
  if (
    extra !== undefined ||
    !['asc', 'desc'].includes(direction) ||
    !moduleSortFields(fields).some((field) => field.key === sortKey)
  )
    fail('Choose an available sort field and direction.');
  if (raw.search !== undefined && (typeof raw.search !== 'string' || raw.search.length > 1000))
    fail('Search supports at most 1000 characters.');
  let filter = validateModuleFilter(raw.filter, fields);
  if (raw.filterValue) {
    const status = fields.find(
      (field) => ['status', 'stage'].includes(field.key) && field.options?.length,
    );
    const legacy = validateModuleFilter(
      { field: status?.key, operator: 'EQ', value: raw.filterValue },
      fields,
    );
    if (filter && JSON.stringify(filter) !== JSON.stringify(legacy))
      fail('This view has conflicting status and advanced filters.');
    filter = legacy;
  }
  return {
    search: raw.search || '',
    sort,
    columns: [...columns],
    filter,
    size: integerControl(raw.size, 30, 1, 100, 'page size'),
    compact: flag(raw.compact, 'compact rows'),
    wrap: flag(raw.wrap, 'wrap text'),
  };
}

export function savedModuleView(raw, fields) {
  let value = raw;
  if (typeof raw === 'string') {
    try {
      value = JSON.parse(raw);
    } catch {
      fail('This saved view contains invalid settings.');
    }
  }
  if (
    !value ||
    typeof value !== 'object' ||
    Array.isArray(value) ||
    Object.keys(value).some(
      (key) =>
        !['search', 'sort', 'columns', 'filter', 'filterValue', 'size', 'compact', 'wrap'].includes(
          key,
        ),
    )
  )
    fail('This saved view contains unsupported settings.');
  return configuration(value, fields);
}

export function readModuleQuery(params, fields) {
  const raw = {};
  for (const key of ['search', 'sort', 'size', 'compact', 'wrap', 'filter'])
    if (params.has(key)) raw[key] = params.get(key);
  if (params.has('columns')) raw.columns = params.get('columns').split(',');
  const legacy = params.get('stage') || params.get('status');
  if (legacy) raw.filterValue = legacy;
  return {
    ...configuration(raw, fields),
    page: integerControl(params.get('page'), 0, 0, 100000, 'page'),
    view: params.get('view') || '',
    snapshot: params.get('listState') === '1',
  };
}

export const moduleViewQuery = (view, id = null, page = 0) => ({
  search: view.search || null,
  sort: view.sort,
  size: view.size,
  columns: view.columns.join(','),
  compact: view.compact ? '1' : null,
  wrap: view.wrap ? '1' : null,
  filter: view.filter ? JSON.stringify(view.filter) : null,
  status: null,
  stage: null,
  view: id,
  listState: '1',
  page,
});
export const resetModuleQuery = {
  search: null,
  sort: null,
  size: null,
  columns: null,
  compact: null,
  wrap: null,
  filter: null,
  status: null,
  stage: null,
  view: null,
  listState: null,
  page: 0,
};
export const simpleModuleStatus = (filter, field) =>
  filter && !filter.conditions && filter.field === field?.key && filter.operator === 'EQ'
    ? filter.value
    : '';
export const isDefaultModuleView = (view, fields) =>
  !view.search &&
  !view.filter &&
  view.sort === 'createdAt,desc' &&
  view.size === 30 &&
  !view.compact &&
  !view.wrap &&
  JSON.stringify(view.columns) === JSON.stringify(defaultModuleColumns(fields));
