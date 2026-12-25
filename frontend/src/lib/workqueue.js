import { isAdmin } from './crm';
import { dateKeyInZone, utcDateTime } from './dates';

export const ACTIVITY_KEYS = ['tasks', 'meetings', 'calls'];
export const RECORD_QUEUE_KEYS = ['leads', 'contacts', 'deals', 'campaigns'];
export const QUEUE_PREFIX = 'Workqueue · ';
export const WORKQUEUE_PERIODS = {
  today: 'Today & Overdue',
  todayOnly: 'Today',
  tomorrow: 'Tomorrow',
  overdue: 'Overdue',
  thisWeek: 'This Week',
  nextWeek: 'Next Week',
  thisMonth: 'This Month',
  nextMonth: 'Next Month',
  specific: 'On a Specific Date',
  week: 'Next seven days',
  all: 'All open activities',
};
const closed = new Set(['COMPLETED', 'COMPLETE', 'DONE', 'CANCELLED', 'CANCELED', 'CLOSED']);
export const optionValue = (option) => (typeof option === 'object' ? option.value : option);
export const isOpenActivity = (row) => !closed.has(String(row.status || '').toUpperCase());

export function canReadQueue(user, module) {
  if (!module || module.capabilities?.read === false) return false;
  if (isAdmin(user)) return true;
  const permission =
    module.readPermission ||
    'READ_' +
      (module.permission ||
        (module.key === 'deals'
          ? 'DEALS'
          : module.key === 'campaigns'
            ? 'CAMPAIGNS'
            : 'CUSTOMERS'));
  return Boolean(user?.permissions?.includes(permission));
}

export function ownerConstraint(module, userId) {
  if (!Number.isSafeInteger(Number(userId)) || Number(userId) < 1)
    throw new Error('Your user identity is unavailable. Sign in again.');
  const key = module.key === 'campaigns' ? 'createdBy' : 'assignedTo';
  if (!module.fields?.some((field) => field.key === key))
    throw new Error('The owner field is unavailable under your current field permissions.');
  return { field: key, operator: 'EQ', value: Number(userId) };
}

export function combineConditions(...nodes) {
  const conditions = nodes.filter(Boolean);
  return conditions.length === 1 ? conditions[0] : { operator: 'AND', conditions };
}

export function withoutOwnerConstraint(node, module, userId) {
  if (!node) return null;
  const own = ownerConstraint(module, userId);
  const same = (value) =>
    value?.field === own.field && value.operator === 'EQ' && String(value.value) === String(userId);
  if (same(node)) return null;
  if (node.operator !== 'AND') return node;
  const remaining = node.conditions.filter((child) => !same(child));
  return remaining.length === 0
    ? null
    : remaining.length === 1
      ? remaining[0]
      : { ...node, conditions: remaining };
}

export function addQueueDays(date, days) {
  const value = new Date(date + 'T00:00:00Z');
  value.setUTCDate(value.getUTCDate() + days);
  return value.toISOString().slice(0, 10);
}

/** Calendar weeks explicitly run Monday through Sunday. End dates are exclusive. */
export function calendarPeriodBounds(period, timeZone, now = new Date(), specificDate = '') {
  const today = dateKeyInZone(now, timeZone);
  if (period === 'all') return {};
  if (period === 'today') return { end: addQueueDays(today, 1) };
  if (period === 'overdue') return { end: today };
  if (period === 'todayOnly') return { start: today, end: addQueueDays(today, 1) };
  if (period === 'tomorrow') return { start: addQueueDays(today, 1), end: addQueueDays(today, 2) };
  if (period === 'week') return { start: today, end: addQueueDays(today, 7) };
  if (period === 'thisWeek' || period === 'nextWeek') {
    const weekday = new Date(today + 'T00:00:00Z').getUTCDay();
    const monday = addQueueDays(today, -((weekday + 6) % 7));
    const start = addQueueDays(monday, period === 'nextWeek' ? 7 : 0);
    return { start, end: addQueueDays(start, 7) };
  }
  if (period === 'thisMonth' || period === 'nextMonth') {
    const first = new Date(today.slice(0, 7) + '-01T00:00:00Z');
    first.setUTCMonth(first.getUTCMonth() + (period === 'nextMonth' ? 1 : 0));
    const start = first.toISOString().slice(0, 10);
    first.setUTCMonth(first.getUTCMonth() + 1);
    return { start, end: first.toISOString().slice(0, 10) };
  }
  if (period === 'specific') {
    if (
      !/^\d{4}-\d{2}-\d{2}$/.test(specificDate) ||
      Number.isNaN(Date.parse(specificDate + 'T00:00:00Z')) ||
      new Date(specificDate + 'T00:00:00Z').toISOString().slice(0, 10) !== specificDate
    )
      throw new Error('Choose a valid date for this activity queue.');
    return { start: specificDate, end: addQueueDays(specificDate, 1) };
  }
  throw new Error('Choose a supported Workqueue period.');
}

export function activityConstraint(module, period, timeZone, now = new Date(), specificDate = '') {
  const status = module.fields?.find((field) => field.key === 'status');
  const options = (status?.options || [])
    .map(optionValue)
    .filter((value) => !closed.has(String(value).toUpperCase()));
  if (!status || !options.length)
    throw new Error('Open activity statuses are unavailable under your current field permissions.');
  const open =
    options.length === 1
      ? { field: 'status', operator: 'EQ', value: options[0] }
      : {
          operator: 'OR',
          conditions: options.map((value) => ({ field: 'status', operator: 'EQ', value })),
        };
  if (period === 'all') return open;
  const dateField = module.key === 'tasks' ? 'dueDate' : 'startTime';
  if (!module.fields?.some((field) => field.key === dateField))
    throw new Error('The activity date is unavailable under your current field permissions.');
  const bounds = calendarPeriodBounds(period, timeZone, now, specificDate);
  const atStart = (day) => (dateField === 'dueDate' ? day : utcDateTime(day + 'T00:00', timeZone));
  const dates = [];
  if (bounds.start) dates.push({ field: dateField, operator: 'GTE', value: atStart(bounds.start) });
  if (bounds.end) dates.push({ field: dateField, operator: 'LT', value: atStart(bounds.end) });
  return combineConditions(open, ...dates);
}

export function queueFilter(
  module,
  userId,
  {
    activity = false,
    period = 'today',
    timeZone = 'Asia/Kolkata',
    filter = null,
    now,
    date = '',
  } = {},
) {
  return combineConditions(
    ownerConstraint(module, userId),
    activity ? activityConstraint(module, period, timeZone, now, date) : null,
    prepareQueueCondition(filter, module, timeZone),
  );
}

export function prepareQueueCondition(node, module, timeZone, depth = 0, count = { value: 0 }) {
  if (!node && depth === 0) return null;
  if (!node || typeof node !== 'object' || Array.isArray(node) || depth > 8 || ++count.value > 100)
    throw new Error('Choose a valid filter with at most 100 conditions.');
  if (['AND', 'OR'].includes(node.operator)) {
    if (!Array.isArray(node.conditions) || !node.conditions.length)
      throw new Error('Filter groups need at least one condition.');
    return {
      operator: node.operator,
      conditions: node.conditions.map((child) =>
        prepareQueueCondition(child, module, timeZone, depth + 1, count),
      ),
    };
  }
  const field = module.fields?.find((item) => item.key === node.field);
  if (!field || ['json', 'lineItems'].includes(field.type))
    throw new Error(
      'A saved filter refers to an unavailable field. Customize this queue to repair it.',
    );
  if (
    !['EQ', 'NE', 'CONTAINS', 'GT', 'GTE', 'LT', 'LTE', 'IS_EMPTY', 'IS_NOT_EMPTY'].includes(
      node.operator,
    )
  )
    throw new Error('Choose a supported filter comparison.');
  const out = { field: node.field, operator: node.operator };
  if (node.operator.startsWith('IS_')) return out;
  if (
    node.value === null ||
    node.value === undefined ||
    node.value === '' ||
    typeof node.value === 'object'
  )
    throw new Error('Enter a value for each filter condition.');
  if (
    node.operator === 'CONTAINS' &&
    ['number', 'currency', 'user', 'account', 'contact', 'boolean', 'date', 'datetime'].includes(
      field.type,
    )
  )
    throw new Error('Contains requires a text field.');
  out.value = field.type === 'datetime' ? utcDateTime(String(node.value), timeZone) : node.value;
  return out;
}

export function parseQueuePage(data) {
  if (
    !data ||
    !Array.isArray(data.content) ||
    !Number.isSafeInteger(data.totalElements) ||
    data.totalElements < 0
  )
    throw new Error('The service returned an invalid page. Refresh to retry.');
  return { ...data, totalPages: Math.max(1, Number(data.totalPages) || 1) };
}

export function savedQueueConfiguration(view) {
  let config = view?.configuration || {};
  if (typeof config === 'string') {
    try {
      config = JSON.parse(config);
    } catch {
      throw new Error('This saved queue has an invalid configuration.');
    }
  }
  if (!config || typeof config !== 'object' || Array.isArray(config))
    throw new Error('This saved queue has an invalid configuration.');
  if (
    config.columns !== undefined &&
    (!Array.isArray(config.columns) ||
      !config.columns.length ||
      config.columns.some((key) => typeof key !== 'string'))
  )
    throw new Error('This saved queue has invalid columns. Customize it to repair the view.');
  if (
    config.filter !== undefined &&
    config.filter !== null &&
    (typeof config.filter !== 'object' || Array.isArray(config.filter))
  )
    throw new Error('This saved queue has an invalid filter. Customize it to repair the view.');
  return config;
}

export function defaultQueueColumns(module) {
  const candidates = ACTIVITY_KEYS.includes(module.key)
    ? [
        module.key === 'tasks' ? 'dueDate' : 'startTime',
        'status',
        'priority',
        'customerId',
        'leadId',
      ]
    : module.key === 'deals'
      ? ['stage', 'value', 'expectedCloseDate', 'accountId']
      : module.key === 'campaigns'
        ? ['status', 'type', 'startDate', 'endDate']
        : ['status', 'email', 'company', 'accountId', 'phone'];
  const keys = candidates.filter((key) => module.fields?.some((field) => field.key === key));
  return keys.length ? keys : ['id'];
}

export function visibleRecordName(row, module) {
  const fields = new Set(module.fields?.map((field) => field.key));
  for (const key of ['name', 'title', 'subject']) if (fields.has(key) && row[key]) return row[key];
  const person = ['firstName', 'lastName']
    .filter((key) => fields.has(key))
    .map((key) => row[key])
    .filter(Boolean)
    .join(' ');
  return person || (fields.has('email') && row.email) || 'Record #' + row.id;
}

export function completionStatus(module, user) {
  if (!canReadQueue(user, module) || module.capabilities?.update === false) return null;
  if (
    !isAdmin(user) &&
    !user?.permissions?.includes(
      module.writePermission || 'WRITE_' + (module.permission || 'CUSTOMERS'),
    )
  )
    return null;
  const field = module.fields?.find((item) => item.key === 'status');
  if (!field || field.readOnly) return null;
  return (
    (field.options || [])
      .map(optionValue)
      .find((value) => ['COMPLETED', 'COMPLETE', 'DONE'].includes(value)) || null
  );
}

export function suggestedWorkqueues(modules, timeZone, now = new Date()) {
  const get = (key) => modules.find((module) => module.key === key);
  const has = (module, ...keys) =>
    keys.every((key) => module?.fields?.some((field) => field.key === key));
  const catalog = [
    {
      key: 'missed-leads',
      module: 'leads',
      label: 'Leads missed last week',
      pending: 'Requires a queryable missed-activity history for each lead.',
    },
    {
      key: 'contacts-followup',
      module: 'contacts',
      label: 'Contacts without followup for >week',
      pending: 'Requires a queryable latest follow-up date for each contact.',
    },
    {
      key: 'untouched-deals',
      module: 'deals',
      label: 'Untouched Deals week',
      pending: 'Requires deal touch history. An updated timestamp does not establish a follow-up.',
    },
    { key: 'closing-deals', module: 'deals', label: 'Deals closing next week' },
    {
      key: 'hot-deals',
      module: 'deals',
      label: 'Hot Deals next week',
      pending: 'Requires a defined, queryable Hot classification.',
    },
    { key: 'my-tasks', module: 'tasks', label: 'My Tasks' },
    { key: 'scheduled-calls', module: 'calls', label: 'My Scheduled Calls' },
    { key: 'my-meetings', module: 'meetings', label: 'My Meetings' },
  ];
  return catalog
    .filter((entry) => get(entry.module))
    .map((entry) => {
      if (entry.pending) return entry;
      const module = get(entry.module);
      if (entry.key === 'closing-deals') {
        const options = (module.fields?.find((field) => field.key === 'stage')?.options || [])
          .map(optionValue)
          .filter((value) => !['CLOSED_WON', 'CLOSED_LOST'].includes(value));
        if (!has(module, 'assignedTo', 'expectedCloseDate', 'stage') || !options.length)
          return {
            ...entry,
            pending: 'Requires visible owner, closing date and open deal-stage fields.',
          };
        const range = calendarPeriodBounds('nextWeek', timeZone, now);
        return {
          ...entry,
          name: 'Deals closing ' + range.start + ' to ' + addQueueDays(range.end, -1),
          description:
            'Date range: ' +
            range.start +
            ' to ' +
            addQueueDays(range.end, -1) +
            '. Save this interval or adjust the dates.',
          filter: combineConditions(
            { field: 'expectedCloseDate', operator: 'GTE', value: range.start },
            { field: 'expectedCloseDate', operator: 'LT', value: range.end },
            {
              operator: 'OR',
              conditions: options.map((value) => ({ field: 'stage', operator: 'EQ', value })),
            },
          ),
        };
      }
      if (!has(module, 'assignedTo', 'status', module.key === 'tasks' ? 'dueDate' : 'startTime'))
        return {
          ...entry,
          pending: 'Requires visible owner, activity date and open-status fields.',
        };
      try {
        const open = activityConstraint(module, 'all', timeZone, now);
        if (entry.key === 'scheduled-calls') {
          const options = (module.fields.find((field) => field.key === 'status').options || []).map(
            optionValue,
          );
          if (!options.includes('NOT_STARTED'))
            return { ...entry, pending: 'Requires a configured Not Started call status.' };
          return {
            ...entry,
            filter: combineConditions(
              { field: 'status', operator: 'EQ', value: 'NOT_STARTED' },
              { field: 'startTime', operator: 'IS_NOT_EMPTY' },
            ),
            description:
              'Your unstarted calls with a scheduled start. The activity period remains applied.',
          };
        }
        return {
          ...entry,
          filter: open,
          description:
            'Your open ' +
            (module.label || module.key).toLowerCase() +
            '. The activity period remains applied.',
        };
      } catch (failure) {
        return { ...entry, pending: failure.message };
      }
    });
}
