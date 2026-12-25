import { displayDateTime } from './dates';
import { formatDecimalCurrency, isDecimal } from './decimal';

export const titleCase = (value = '') =>
  String(value)
    .replace(/[_-]/g, ' ')
    .replace(/\b\w/g, (letter) => letter.toUpperCase());
export const recordData = (record) => {
  if (!record) return {};
  let data = record.data;
  if (typeof data === 'string') {
    try {
      data = JSON.parse(data);
    } catch {
      data = {};
    }
  }
  return {
    ...(data && typeof data === 'object' && !Array.isArray(data) ? data : {}),
    ...Object.fromEntries(Object.entries(record).filter(([key]) => key !== 'data')),
  };
};
export const recordName = (input) => {
  const record = recordData(input);
  return (
    record.name ||
    record.title ||
    record.subject ||
    [record.firstName, record.lastName].filter(Boolean).join(' ') ||
    record.email ||
    'Record #' + record.id
  );
};
export const normalizePage = (data, page = 0, size = 30) => {
  if (Array.isArray(data))
    return {
      content: data.map(recordData),
      number: page,
      size,
      totalElements: data.length,
      totalPages: Math.max(1, Math.ceil(data.length / size)),
    };
  return {
    content: (data?.content || data?.records || []).map(recordData),
    number: data?.number ?? page,
    size: data?.size || size,
    totalElements: data?.totalElements || 0,
    totalPages: Math.max(1, data?.totalPages || 1),
  };
};
export const modulePath = (module) => {
  const path = module.apiPath || '/api/v1/platform/records/' + encodeURIComponent(module.key);
  if (!path.startsWith('/api/v1/')) throw new Error('Unsupported module API path.');
  return path.slice('/api/v1'.length);
};
export const formatValue = (value, field = {}, currency = 'INR') => {
  if (value === null || value === undefined || value === '') return '—';
  const type = String(field.type || '').toLowerCase();
  if (['date', 'datetime', 'datetime-local'].includes(type))
    return displayDateTime(value, field.timeZone);
  if (type === 'boolean' || typeof value === 'boolean')
    return value === true || value === 'true' ? 'Yes' : 'No';
  if (type === 'currency' || type === 'money') {
    if (!isDecimal(value)) return 'Invalid amount';
    try {
      return formatDecimalCurrency(value, currency);
    } catch {
      return String(value) + ' ' + currency;
    }
  }
  if (Array.isArray(value))
    return value.map((item) => (typeof item === 'object' ? JSON.stringify(item) : item)).join(', ');
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
};
export const csvText = (rows, fields) => {
  const escape = (value, field = {}) => {
    let text = value === null || value === undefined ? '' : String(value);
    const typedDecimal =
      ['number', 'integer', 'decimal', 'currency', 'money'].includes(field.type) &&
      isDecimal(value);
    if (typeof value === 'string' && /^[=+@\-\t\r]/.test(text) && !typedDecimal) text = "'" + text;
    return '"' + text.replace(/"/g, '""') + '"';
  };
  return (
    '\uFEFF' +
    [
      fields.map((field) => escape(field.label || field.key)).join(','),
      ...rows.map((row) =>
        fields
          .map((field) => {
            const value = row[field.key];
            return escape(
              value && typeof value === 'object' ? JSON.stringify(value) : value,
              field,
            );
          })
          .join(','),
      ),
    ].join('\r\n')
  );
};
export const downloadText = (text, name, type = 'text/csv;charset=utf-8') => {
  const url = URL.createObjectURL(new Blob([text], { type }));
  const link = document.createElement('a');
  link.href = url;
  link.download = name;
  link.click();
  URL.revokeObjectURL(url);
};
export const canManage = (user) => Boolean(user?.roles?.includes('ROLE_ADMIN'));
export const isAdmin = (user) => Boolean(user?.roles?.includes('ROLE_ADMIN'));
export const applyFieldPolicy = (module, user) => {
  if (isAdmin(user)) return module;
  const key = module.key === 'cases' ? 'tickets' : module.key;
  const policies = user?.fieldPermissions || {};
  const policy =
    policies[key] ||
    (['tasks', 'meetings', 'calls'].includes(key) ? policies.activities : null) ||
    {};
  return {
    ...module,
    fields: (module.fields || [])
      .filter((field) => policy[field.key]?.read !== false)
      .map((field) => ({
        ...field,
        readOnly: field.readOnly || policy[field.key]?.write === false,
      })),
  };
};
export const canAccessOwnedRecord = (user, module, record) => {
  if (isAdmin(user)) return true;
  const owner = record?.assignedTo ?? record?.ownerId ?? record?.ownerUserId ?? record?.createdBy;
  if (owner === null || owner === undefined) return true;
  if (String(owner) === String(user?.id)) return true;
  const key = module.key === 'cases' ? 'tickets' : module.key;
  const sharing =
    user?.moduleSharing?.[key] ||
    (['tasks', 'meetings', 'calls'].includes(key) ? user?.moduleSharing?.activities : null);
  return (
    sharing?.write === 'HIERARCHY' &&
    Boolean(user?.managedUserIds?.some((id) => String(id) === String(owner)))
  );
};
export const canWriteModule = (user, module) => {
  if (module.capabilities?.write === false || module.capabilities?.create === false) return false;
  if (isAdmin(user)) return true;
  const permissions = user?.permissions || [];
  if (module.writePermission) return permissions.includes(module.writePermission);
  if (module.permission && permissions.includes('WRITE_' + module.permission)) return true;
  const sales = [
    'leads',
    'contacts',
    'accounts',
    'deals',
    'products',
    'vendors',
    'price-books',
    'quotes',
    'sales-orders',
    'purchase-orders',
    'invoices',
  ];
  const support = ['cases', 'tickets', 'solutions', 'services', 'appointments'];
  const marketing = ['campaigns', 'segments', 'templates', 'webforms'];
  const prefix =
    module.key === 'deals'
      ? 'DEALS'
      : sales.includes(module.key)
        ? 'CUSTOMERS'
        : support.includes(module.key)
          ? 'TICKETS'
          : marketing.includes(module.key)
            ? 'CAMPAIGNS'
            : null;
  return Boolean(
    (prefix && permissions.includes('WRITE_' + prefix)) ||
      (['tasks', 'meetings', 'calls', 'documents'].includes(module.key) &&
        permissions.includes('WRITE_CUSTOMERS')),
  );
};
