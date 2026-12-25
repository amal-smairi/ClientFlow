import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  Plus,
  RefreshCw,
  Search,
  ChevronLeft,
  ChevronRight,
  Download,
  Upload,
  SlidersHorizontal,
  Trash2,
  ArrowLeft,
  Pencil,
  FileText,
  Send,
  Paperclip,
  Clock3,
  ArrowRight,
  X,
  CheckCircle2,
  ArrowUpDown,
} from 'lucide-react';
import { Popover, PopoverButton, PopoverPanel } from '@headlessui/react';
import Papa from 'papaparse';
import CampaignCommunication from '../../components/CampaignCommunication';
import CaseConversation from '../../components/CaseConversation';
import RecordSharing from '../../components/RecordSharing';
import ImportJobDetails from '../../components/ImportJobDetails';
import RecordTags from '../../components/RecordTags';
import RecordSummary from '../../components/RecordSummary';
import WebformDesigner from '../../components/WebformDesigner';
import WebformPublication from '../../components/WebformPublication';
import SegmentCriteriaEditor from '../../components/SegmentCriteriaEditor';
import SegmentMembers from '../../components/SegmentMembers';
import ModuleAdvancedFilters from '../../components/ModuleAdvancedFilters';
import ModuleSortMenu from '../../components/ModuleSortMenu';
import UnsavedRecordDialog from '../../components/UnsavedRecordDialog';
import useUnsavedRecordGuard from '../../hooks/useUnsavedRecordGuard';
import {
  countModuleConditions,
  defaultModuleColumns,
  isDefaultModuleView,
  moduleSortFields,
  moduleTableFields,
  moduleViewQuery,
  readModuleQuery,
  resetModuleQuery,
  savedModuleView,
  simpleModuleStatus,
} from '../../lib/moduleViewState';
import { displayDateTime, localDateTimeInput, utcDateTime } from '../../lib/dates';
import { decimalInput } from '../../lib/decimal';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API, apiError, convertLead, getAllUsers } from '../../services/api';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  IconButton,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import {
  canWriteModule,
  csvText,
  downloadText,
  formatValue,
  modulePath,
  normalizePage,
  recordData,
  recordName,
  titleCase,
} from '../../lib/crm';

const numericTypes = ['number', 'integer', 'decimal', 'currency', 'money'];
const referencesByType = { user: 'users', account: 'accounts', contact: 'contacts' };
const inventoryDocuments = ['quotes', 'sales-orders', 'purchase-orders', 'invoices'];
const unwrap = (data) => (Array.isArray(data) ? data : data?.content || data?.records || []);
const fieldType = (field) => String(field.type || 'text').toLowerCase();
const referenceModules = {
  customerId: 'contacts',
  contactId: 'contacts',
  accountId: 'accounts',
  parentAccountId: 'accounts',
  leadId: 'leads',
  dealId: 'deals',
  productId: 'products',
  requiredProductId: 'products',
  incompatibleProductId: 'products',
  vendorId: 'vendors',
  priceBookId: 'price-books',
  serviceId: 'services',
  pipelineId: 'pipelines',
};
const valueToDraft = (value, field) => {
  if (fieldType(field) === 'boolean') return value === true || value === 'true';
  if (fieldType(field) === 'datetime') return localDateTimeInput(value, field.timeZone);
  if (fieldType(field) === 'date') return value ? String(value).slice(0, 10) : '';
  if (field.key === 'lineItems') return Array.isArray(value) ? value : [];
  if (fieldType(field) === 'json')
    return value == null ? '' : typeof value === 'string' ? value : JSON.stringify(value, null, 2);
  return value ?? '';
};
function preparePayload(fields, draft) {
  return Object.fromEntries(
    fields
      .filter((field) => !field.readOnly)
      .map((field) => {
        let value = draft[field.key];
        if (field.key === 'lineItems')
          value = (value || []).map((item) => ({
            productId: item.productId ? Number(item.productId) : null,
            description: item.description || '',
            quantity: decimalInput(item.quantity, 'Quantity', true),
            listPrice: decimalInput(item.listPrice, 'List price', true),
            discountPercent: decimalInput(item.discountPercent || 0, 'Discount percentage', true),
            taxPercent: decimalInput(item.taxPercent || 0, 'Tax percentage', true),
          }));
        else if (fieldType(field) === 'json') value = value ? JSON.parse(value) : null;
        else if (fieldType(field) === 'datetime') value = utcDateTime(value, field.timeZone);
        else if (fieldType(field) === 'boolean') value = value === true || value === 'true';
        else if (['currency', 'money', 'decimal'].includes(fieldType(field)))
          value = decimalInput(value, field.label);
        else if (
          numericTypes.includes(fieldType(field)) ||
          referenceModules[field.key] ||
          field.referenceModule ||
          referencesByType[fieldType(field)] ||
          field.key === 'assignedTo' ||
          field.key === 'ownerId'
        )
          value = value === '' || value === undefined || value === null ? null : Number(value);
        else value = value === '' ? null : value;
        if (typeof value === 'number' && !Number.isFinite(value))
          throw new Error(field.label + ' must be numeric.');
        if (field.key === 'lineItems' && field.required && !value.length)
          throw new Error('Add at least one line item.');
        return [field.key, value];
      }),
  );
}
function LookupField({ field, value, onChange, required = false }) {
  const { modules, user } = useWorkspace();
  const [options, setOptions] = useState([]);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const reference =
    field.lookupModule ||
    field.relatedModule ||
    field.referenceModule ||
    referenceModules[field.key] ||
    referencesByType[fieldType(field)];
  const isOwner = ['assignedTo', 'ownerId'].includes(field.key);
  const isUser = isOwner || reference === 'users' || fieldType(field) === 'user';
  const referenced = modules.find((item) => item.key === reference);
  useEffect(() => {
    let active = true;
    const timer = setTimeout(
      async () => {
        setLoading(true);
        setError('');
        try {
          const rows = isUser
            ? await getAllUsers(user?.companyId)
            : reference === 'pipelines'
              ? unwrap((await CRM_API.get('/pipelines')).data)
              : referenced
                ? unwrap(
                    (
                      await CRM_API.get(modulePath(referenced), {
                        params: { page: 0, size: 100, search: query },
                      })
                    ).data,
                  )
                : [];
          if (active) setOptions(rows.map(recordData));
        } catch (failure) {
          if (active) setError(apiError(failure, 'Choices could not be loaded.'));
        } finally {
          if (active) setLoading(false);
        }
      },
      query ? 250 : 0,
    );
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [referenced, reference, isUser, query, user?.companyId]);
  return (
    <div>
      {!isUser && (
        <input
          className="crm-input mb-2 text-xs"
          aria-label={'Search ' + field.label + ' choices'}
          placeholder="Search choices…"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
        />
      )}
      <select
        id={'field-' + field.key}
        className="crm-input"
        value={value || ''}
        onChange={(event) => onChange(event.target.value)}
        required={required}
        disabled={isOwner && !user?.roles?.includes('ROLE_ADMIN')}
      >
        <option value="">{loading ? 'Loading choices…' : 'Select ' + field.label}</option>
        {value && !options.some((option) => String(option.id) === String(value)) && (
          <option value={value}>Current record #{value}</option>
        )}
        {options.map((option) => (
          <option key={option.id} value={option.id}>
            {isUser ? option.fullName || option.username || option.email : recordName(option)}
          </option>
        ))}
      </select>
      {error && (
        <p className="text-xs mt-2 crm-muted" role="status">
          {error}
        </p>
      )}
    </div>
  );
}
function LineItemsField({ value = [], onChange }) {
  const { modules } = useWorkspace();
  const productModule = modules.find((module) => module.key === 'products');
  const [products, setProducts] = useState([]);
  const [query, setQuery] = useState('');
  const [productError, setProductError] = useState('');
  useEffect(() => {
    if (!productModule) return;
    let active = true;
    const timer = setTimeout(
      async () => {
        try {
          const result = normalizePage(
            (
              await CRM_API.get(modulePath(productModule), {
                params: { page: 0, size: 100, search: query },
              })
            ).data,
          );
          if (active) {
            setProducts(result.content);
            setProductError('');
          }
        } catch (failure) {
          if (active) setProductError(apiError(failure, 'Products could not be loaded.'));
        }
      },
      query ? 250 : 0,
    );
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [productModule, query]);
  const chooseProduct = (index, id) => {
    const product = products.find((product) => String(product.id) === String(id));
    onChange(
      value.map((item, itemIndex) =>
        itemIndex === index
          ? {
              ...item,
              productId: id,
              description: product?.name || item.description,
              listPrice: product?.unitPrice ?? item.listPrice,
              taxPercent: product?.taxPercent ?? item.taxPercent,
            }
          : item,
      ),
    );
  };
  const set = (index, key, next) =>
    onChange(
      value.map((item, itemIndex) => (itemIndex === index ? { ...item, [key]: next } : item)),
    );
  return (
    <div className="crm-span-all">
      <label className="crm-label">Product line items</label>
      <label className="block max-w-sm mb-3">
        <span className="sr-only">Search products for line items</span>
        <input
          className="crm-input"
          placeholder="Search the product catalog"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
        />
      </label>
      <ErrorMessage>{productError}</ErrorMessage>
      <div
        className="crm-table-scroll rounded-2xl border"
        style={{ borderColor: 'var(--crm-border)' }}
      >
        <table className="crm-table">
          <thead>
            <tr>
              <th>Product</th>
              <th>Description</th>
              <th>Quantity</th>
              <th>List price</th>
              <th>Discount %</th>
              <th>Tax %</th>
              <th>
                <span className="sr-only">Actions</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {value.map((item, index) => (
              <tr key={index}>
                <td>
                  <select
                    aria-label={'Product row ' + (index + 1)}
                    className="crm-input min-w-[180px]"
                    required
                    value={item.productId || ''}
                    onChange={(event) => chooseProduct(index, event.target.value)}
                  >
                    <option value="">Select a product</option>
                    {item.productId &&
                      !products.some(
                        (product) => String(product.id) === String(item.productId),
                      ) && <option value={item.productId}>Product #{item.productId}</option>}
                    {products.map((product) => (
                      <option key={product.id} value={product.id}>
                        {recordName(product)}
                        {product.code ? ' · ' + product.code : ''}
                      </option>
                    ))}
                  </select>
                </td>
                <td>
                  <input
                    aria-label={'Description row ' + (index + 1)}
                    className="crm-input min-w-[170px]"
                    value={item.description || ''}
                    onChange={(event) => set(index, 'description', event.target.value)}
                  />
                </td>
                {[
                  ['quantity', 'Quantity', '0.0001'],
                  ['listPrice', 'List price', 'any'],
                  ['discountPercent', 'Discount percentage', 'any'],
                  ['taxPercent', 'Tax percentage', 'any'],
                ].map(([key, label, step]) => (
                  <td key={key}>
                    <input
                      aria-label={label + ' row ' + (index + 1)}
                      type="number"
                      className="crm-input min-w-[100px]"
                      min={key === 'quantity' ? '0.0001' : '0'}
                      max={key.includes('Percent') ? '100' : undefined}
                      step={step}
                      required
                      value={item[key] ?? 0}
                      onChange={(event) => set(index, key, event.target.value)}
                    />
                  </td>
                ))}
                <td>
                  <IconButton
                    label={'Remove line ' + (index + 1)}
                    onClick={() => onChange(value.filter((_, itemIndex) => itemIndex !== index))}
                  >
                    <X size={16} />
                  </IconButton>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Button
        className="mt-3"
        onClick={() =>
          onChange([
            ...value,
            {
              productId: '',
              description: '',
              quantity: 1,
              listPrice: 0,
              discountPercent: 0,
              taxPercent: 0,
            },
          ])
        }
      >
        <Plus size={15} />
        Add line item
      </Button>
      <p className="crm-muted text-xs mt-2">
        Final discounts, taxes, and totals are calculated by the server when saved.
      </p>
    </div>
  );
}
function RecordField({ field, value, onChange }) {
  const type = fieldType(field);
  if (field.key === 'lineItems' || type === 'lineitems')
    return <LineItemsField value={value} onChange={onChange} />;
  const options = field.options || [];
  const inputType = ['email', 'tel', 'url', 'date', 'datetime-local', 'time', 'password'].includes(
    type,
  )
    ? type
    : type === 'datetime'
      ? 'datetime-local'
      : numericTypes.includes(type)
        ? 'number'
        : 'text';
  return (
    <div
      className={
        'crm-field' + (['textarea', 'json', 'richtext'].includes(type) ? ' crm-span-all' : '')
      }
    >
      <label className="crm-label" htmlFor={'field-' + field.key}>
        {field.label}
        {field.required && <span aria-label="required"> *</span>}
      </label>
      {type === 'boolean' ? (
        <label className="flex items-center gap-2">
          <input
            id={'field-' + field.key}
            type="checkbox"
            checked={Boolean(value)}
            onChange={(event) => onChange(event.target.checked)}
          />
          <span className="crm-muted text-sm">{field.description || field.label}</span>
        </label>
      ) : referenceModules[field.key] ||
        field.referenceModule ||
        referencesByType[type] ||
        ['assignedTo', 'ownerId'].includes(field.key) ||
        type === 'lookup' ||
        type === 'reference' ? (
        <LookupField field={field} value={value} onChange={onChange} required={field.required} />
      ) : options.length ? (
        <select
          id={'field-' + field.key}
          className="crm-input"
          required={field.required}
          value={value ?? ''}
          onChange={(event) => onChange(event.target.value)}
        >
          <option value="">Select {field.label.toLowerCase()}</option>
          {options.map((option) => (
            <option
              key={typeof option === 'object' ? option.value : option}
              value={typeof option === 'object' ? option.value : option}
            >
              {typeof option === 'object' ? option.label : titleCase(option)}
            </option>
          ))}
        </select>
      ) : ['textarea', 'json', 'richtext'].includes(type) ? (
        <textarea
          id={'field-' + field.key}
          className="crm-input"
          rows={type === 'json' ? 6 : 3}
          required={field.required}
          value={value ?? ''}
          onChange={(event) => onChange(event.target.value)}
          spellCheck={type !== 'json'}
        />
      ) : (
        <input
          id={'field-' + field.key}
          className="crm-input"
          type={inputType}
          required={field.required}
          readOnly={field.readOnly}
          value={value ?? ''}
          onChange={(event) => onChange(event.target.value)}
          min={field.min}
          max={field.max}
          step={numericTypes.includes(type) ? (type === 'integer' ? '1' : 'any') : undefined}
          maxLength={field.maxLength}
          minLength={field.minLength}
        />
      )}{' '}
      {field.description && type !== 'boolean' && (
        <p className="crm-muted text-xs mt-1">{field.description}</p>
      )}
    </div>
  );
}
function RelatedInformation({ module, record, canWrite }) {
  const { organization } = useWorkspace();
  const [tab, setTab] = useState('timeline');
  const [data, setData] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [note, setNote] = useState('');
  const [saving, setSaving] = useState(false);
  const [refresh, setRefresh] = useState(0);
  const path = '/platform/records/' + module.key + '/' + record.id;
  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    CRM_API.get(path + '/' + tab)
      .then((response) => {
        if (active) setData(unwrap(response.data));
      })
      .catch((failure) => {
        if (active) setError(apiError(failure, 'Related information could not be loaded.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [path, tab, refresh]);
  const addNote = async (event) => {
    event.preventDefault();
    if (!note.trim()) return;
    setSaving(true);
    setError('');
    try {
      await CRM_API.post(path + '/notes', { content: note.trim() });
      setNote('');
      setRefresh((value) => value + 1);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const upload = async (event) => {
    const file = event.target.files?.[0];
    if (!file) return;
    setSaving(true);
    setError('');
    const body = new FormData();
    body.append('file', file);
    try {
      await CRM_API.post(path + '/attachments', body, { headers: { 'Content-Type': undefined } });
      setRefresh((value) => value + 1);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
      event.target.value = '';
    }
  };
  const download = async (attachment) => {
    try {
      const response = await CRM_API.get(path + '/attachments/' + attachment.id + '/content', {
        responseType: 'blob',
      });
      downloadText(
        response.data,
        attachment.fileName || attachment.filename || attachment.name || 'attachment',
        'application/octet-stream',
      );
    } catch (failure) {
      setError(apiError(failure));
    }
  };
  return (
    <section className="crm-card">
      <div className="px-6">
        <div className="crm-tabs" role="tablist" aria-label="Related information">
          {[
            ['timeline', 'Timeline', Clock3],
            ['notes', 'Notes', FileText],
            ['attachments', 'Attachments', Paperclip],
          ].map(([key, label, Icon], index) => (
            <button
              type="button"
              key={key}
              id={'related-tab-' + key}
              role="tab"
              aria-controls="related-panel"
              className="crm-tab flex items-center gap-2"
              aria-selected={tab === key}
              tabIndex={tab === key ? 0 : -1}
              onKeyDown={(event) => {
                if (['ArrowRight', 'ArrowLeft'].includes(event.key)) {
                  event.preventDefault();
                  const keys = ['timeline', 'notes', 'attachments'];
                  const next = keys[(index + (event.key === 'ArrowRight' ? 1 : 2)) % 3];
                  setTab(next);
                  document.getElementById('related-tab-' + next)?.focus();
                }
              }}
              onClick={() => setTab(key)}
            >
              <Icon size={15} />
              {label}
            </button>
          ))}
        </div>
      </div>
      <div
        className="crm-panel"
        role="tabpanel"
        id="related-panel"
        aria-labelledby={'related-tab-' + tab}
      >
        <ErrorMessage>{error}</ErrorMessage>
        {tab === 'notes' && canWrite && (
          <form onSubmit={addNote} className="flex gap-3 mb-5">
            <textarea
              className="crm-input"
              aria-label="Add a note"
              placeholder="Add a note about this record…"
              value={note}
              onChange={(event) => setNote(event.target.value)}
              required
            />
            <Button type="submit" variant="primary" disabled={saving || !note.trim()}>
              <Send size={15} />
              Add note
            </Button>
          </form>
        )}
        {tab === 'attachments' && canWrite && (
          <label className="crm-button crm-button-secondary mb-5 cursor-pointer">
            <Upload size={15} />
            {saving ? 'Uploading…' : 'Attach file'}
            <input
              type="file"
              className="sr-only"
              onChange={upload}
              disabled={saving}
              aria-label="Attach file"
            />
          </label>
        )}
        {loading ? (
          <Loading label="Loading related information…" />
        ) : !data.length && !error ? (
          <p className="crm-muted py-5">No {tab === 'timeline' ? 'record changes' : tab} yet.</p>
        ) : (
          <div className="space-y-4">
            {data.map((item) => (
              <div
                key={item.id}
                className="flex items-start gap-3 py-3 border-b last:border-0"
                style={{ borderColor: 'var(--crm-border)' }}
              >
                {tab === 'attachments' ? (
                  <>
                    <Paperclip size={17} />
                    <button
                      type="button"
                      onClick={() => download(item)}
                      className="text-left underline"
                    >
                      {item.fileName || item.filename || item.name || 'Attachment'}
                    </button>
                    <span className="crm-muted text-xs ml-auto">
                      {item.size ? Math.ceil(item.size / 1024) + ' KB' : ''}
                    </span>
                  </>
                ) : (
                  <>
                    <span
                      className="mt-1 w-2 h-2 rounded-full"
                      style={{ background: 'var(--crm-accent-text)' }}
                    />
                    <div className="flex-1">
                      <p className="mb-1 whitespace-pre-wrap">
                        {item.content || item.description || titleCase(item.action)}
                      </p>
                      <p className="crm-muted text-xs mb-0">
                        {displayDateTime(item.createdAt, organization?.timeZone)}
                        {item.actorId || item.createdBy
                          ? ' · User #' + (item.actorId || item.createdBy)
                          : ''}
                      </p>
                    </div>
                  </>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
function RelatedRecords({ module, record }) {
  const { modules } = useWorkspace();
  const [rows, setRows] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const relationships = useMemo(
    () =>
      ({
        accounts: [
          ['contacts', 'accountId'],
          ['deals', 'accountId'],
        ],
        contacts: [
          ['deals', 'customerId'],
          ['tasks', 'customerId'],
          ['meetings', 'customerId'],
          ['calls', 'customerId'],
        ],
        leads: [
          ['tasks', 'leadId'],
          ['meetings', 'leadId'],
          ['calls', 'leadId'],
        ],
        deals: [['quotes', 'dealId']],
      })[module.key] || [],
    [module.key],
  );
  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    Promise.allSettled(
      relationships.map(async ([key, field]) => {
        const related = modules.find((item) => item.key === key);
        if (!related) return null;
        const data = normalizePage(
          (
            await CRM_API.get(modulePath(related), {
              params: {
                page: 0,
                size: 10,
                filter: JSON.stringify({ field, operator: 'EQ', type: 'NUMBER', value: record.id }),
              },
            })
          ).data,
        );
        return { key, label: related.label, ...data };
      }),
    ).then((results) => {
      if (!active) return;
      setRows(
        results.flatMap((result) =>
          result.status === 'fulfilled' && result.value ? [result.value] : [],
        ),
      );
      if (results.some((result) => result.status === 'rejected'))
        setError('Some related records could not be loaded.');
      setLoading(false);
    });
    return () => {
      active = false;
    };
  }, [relationships, record.id, modules]);
  if (!relationships.length) return null;
  return (
    <section className="crm-card crm-panel">
      <h2 className="font-medium text-base mb-5">Related records</h2>
      <ErrorMessage>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Loading related records…" />
      ) : (
        <div className="grid lg:grid-cols-2 gap-6">
          {rows.map((group) => (
            <div key={group.key}>
              <h3 className="font-medium text-sm mb-3">
                {group.label} <span className="crm-muted">({group.totalElements})</span>
              </h3>
              {group.content.length ? (
                <ul className="space-y-2">
                  {group.content.map((item) => (
                    <li key={item.id}>
                      <Link
                        className="underline text-sm"
                        to={'/dashboard/' + group.key + '/' + item.id}
                      >
                        {recordName(item)}
                      </Link>
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="crm-muted text-xs">No related {group.label.toLowerCase()}.</p>
              )}
              {group.totalElements > 10 && (
                <p className="crm-muted text-xs mt-3">Showing the first 10 records.</p>
              )}
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

function ConversionDialog({ open, onClose, record, onConverted }) {
  const [accountId, setAccountId] = useState('');
  const [contactId, setContactId] = useState('');
  const [createDeal, setCreateDeal] = useState(false);
  const [deal, setDeal] = useState({ title: '', value: '', stage: 'NEW', expectedCloseDate: '' });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const requestKey = useRef('');
  useEffect(() => {
    if (open) {
      requestKey.current = crypto.randomUUID();
      setError('');
      setAccountId('');
      setContactId('');
      setCreateDeal(false);
      setDeal({
        title: record?.company ? record.company + ' opportunity' : '',
        value: '',
        stage: 'NEW',
        expectedCloseDate: '',
      });
    }
  }, [open, record]);
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const result = await convertLead(
        record.id,
        {
          accountId: accountId ? Number(accountId) : null,
          contactId: contactId ? Number(contactId) : null,
          createDeal,
          deal: createDeal
            ? { ...deal, value: decimalInput(deal.value, 'Deal value', true) }
            : null,
        },
        requestKey.current,
      );
      if (result.status !== 'COMPLETE') {
        setError(
          result.error ||
            result.message ||
            'Conversion ' +
              (result.status === 'IN_PROGRESS'
                ? 'is still processing. Retry to check the same operation.'
                : 'could not complete. Retry uses the same operation and will not duplicate records.'),
        );
        return;
      }
      onConverted(result);
      onClose();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal open={open} onClose={() => !saving && onClose()} title="Convert lead">
      <form onSubmit={submit} className="space-y-5">
        <ErrorMessage>{error}</ErrorMessage>
        <p className="crm-muted">
          Convert {recordName(record)} into linked company and contact records. Leave a selection
          empty to create it from this lead.
        </p>
        <div>
          <label className="crm-label">Existing account (optional)</label>
          <LookupField
            field={{ key: 'accountId', label: 'Account' }}
            value={accountId}
            onChange={setAccountId}
          />
        </div>
        <div>
          <label className="crm-label">Existing contact (optional)</label>
          <LookupField
            field={{ key: 'contactId', label: 'Contact' }}
            value={contactId}
            onChange={setContactId}
          />
        </div>
        <label className="flex items-center gap-2">
          <input
            type="checkbox"
            checked={createDeal}
            onChange={(event) => setCreateDeal(event.target.checked)}
          />
          Create a deal for this account
        </label>
        {createDeal && (
          <div className="crm-form-grid">
            <RecordField
              field={{ key: 'title', label: 'Deal name', required: true }}
              value={deal.title}
              onChange={(value) => setDeal((previous) => ({ ...previous, title: value }))}
            />
            <RecordField
              field={{ key: 'value', label: 'Amount', type: 'currency', required: true, min: 0 }}
              value={deal.value}
              onChange={(value) => setDeal((previous) => ({ ...previous, value }))}
            />
            <RecordField
              field={{
                key: 'expectedCloseDate',
                label: 'Closing date',
                type: 'date',
                required: true,
              }}
              value={deal.expectedCloseDate}
              onChange={(value) =>
                setDeal((previous) => ({ ...previous, expectedCloseDate: value }))
              }
            />
          </div>
        )}
        <div className="flex justify-end gap-3 pt-2">
          <Button onClick={onClose} disabled={saving}>
            Cancel
          </Button>
          <Button type="submit" variant="primary" disabled={saving}>
            {saving ? 'Converting…' : 'Convert lead'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
export function CsvImportDialog({ open, onClose, module, fields, onComplete }) {
  const { user, organization } = useWorkspace();
  const [rows, setRows] = useState([]);
  const [headers, setHeaders] = useState([]);
  const [mapping, setMapping] = useState({});
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [job, setJob] = useState(null);
  const [duplicateMode, setDuplicateMode] = useState('CREATE');
  const [matchFields, setMatchFields] = useState([]);
  const requestKey = useRef('');
  const defaultValue = (field) =>
    field.defaultValue ??
    field.default ??
    (field.key === 'assignedTo'
      ? user.id
      : field.key === 'currency'
        ? organization?.currency
        : field.required && field.options?.length
          ? typeof field.options[0] === 'object'
            ? field.options[0].value
            : field.options[0]
          : '');
  useEffect(() => {
    if (open) {
      setRows([]);
      setHeaders([]);
      setMapping({});
      setError('');
      setJob(null);
      setDuplicateMode('CREATE');
      setMatchFields([]);
      requestKey.current = crypto.randomUUID();
    }
  }, [open]);
  const parse = (event) => {
    const file = event.target.files?.[0];
    if (!file) return;
    setError('');
    if (file.size > 1048576) {
      setError('Use a CSV of at most 1 MB.');
      return;
    }
    Papa.parse(file, {
      header: true,
      skipEmptyLines: 'greedy',
      complete: (parsed) => {
        if (parsed.errors.length) {
          setError(parsed.errors[0].message);
          return;
        }
        if (parsed.data.length > 1000) {
          setError('Use a CSV with at most 1,000 rows per durable import job.');
          return;
        }
        const names = parsed.meta.fields || [];
        setHeaders(names);
        setRows(parsed.data);
        setMapping(
          Object.fromEntries(
            fields.map((field) => [
              field.key,
              names.find(
                (name) =>
                  name.toLowerCase().replace(/[ _-]/g, '') === field.key.toLowerCase() ||
                  name.toLowerCase() === field.label.toLowerCase(),
              ) || '',
            ]),
          ),
        );
        requestKey.current = crypto.randomUUID();
      },
      error: (failure) => setError(failure.message),
    });
  };
  const queue = async () => {
    setSaving(true);
    setError('');
    try {
      const payloadRows = rows.map((row, index) => {
        try {
          return preparePayload(
            fields,
            Object.fromEntries(
              fields
                .filter((field) => !field.readOnly)
                .map((field) => [
                  field.key,
                  mapping[field.key] ? row[mapping[field.key]] : defaultValue(field),
                ]),
            ),
          );
        } catch (failure) {
          throw new Error('Data row ' + (index + 1) + ': ' + failure.message);
        }
      });
      const payload = {
        module: module.key === 'cases' ? 'tickets' : module.key,
        rows: payloadRows,
        duplicateMode,
        matchFields: duplicateMode === 'SKIP' ? matchFields : [],
      };
      if (new Blob([JSON.stringify(payload)]).size > 1048576)
        throw new Error('The mapped import exceeds 1 MB. Split it into smaller CSV files.');
      setJob(
        (
          await CRM_API.post('/platform/imports', payload, {
            headers: { 'Idempotency-Key': requestKey.current },
          })
        ).data,
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const changeMapping = (key, value) => {
    setMapping((previous) => ({ ...previous, [key]: value }));
    requestKey.current = crypto.randomUUID();
  };
  return (
    <Modal open={open} onClose={() => !saving && onClose()} title={'Import ' + module.label} wide>
      <div className="space-y-5">
        <ErrorMessage>{error}</ErrorMessage>
        {job ? (
          <>
            <p className="crm-muted text-sm">
              This import is saved as a background job. You can close this dialog and return to its
              receipts from Imports.
            </p>
            <ImportJobDetails jobId={job.id} onChanged={onComplete} />
            <div className="flex justify-end">
              <Button onClick={onClose}>Close</Button>
            </div>
          </>
        ) : (
          <>
            <p className="crm-muted text-sm">
              Upload up to 1,000 CSV rows (1 MB), map fields, and queue a durable import. Your
              current permissions are checked as each row is processed.
            </p>
            <input
              type="file"
              accept=".csv,text/csv"
              onChange={parse}
              disabled={saving}
              aria-label="CSV file"
            />
            {headers.length > 0 && (
              <>
                <p className="font-medium">{rows.length} rows found</p>
                <div className="crm-form-grid">
                  {fields
                    .filter((field) => !field.readOnly && field.key !== 'lineItems')
                    .map((field) => (
                      <div key={field.key}>
                        <label className="crm-label" htmlFor={'map-' + field.key}>
                          {field.label}
                          {field.required ? ' *' : ''}
                        </label>
                        <select
                          id={'map-' + field.key}
                          className="crm-input"
                          value={mapping[field.key] || ''}
                          onChange={(event) => changeMapping(field.key, event.target.value)}
                          disabled={saving}
                        >
                          <option value="">
                            {defaultValue(field) !== ''
                              ? 'Use default: ' + String(defaultValue(field))
                              : 'Ignore column'}
                          </option>
                          {headers.map((header) => (
                            <option key={header} value={header}>
                              {header}
                            </option>
                          ))}
                        </select>
                      </div>
                    ))}
                </div>
                <div>
                  <label className="crm-label" htmlFor="duplicate-mode">
                    Duplicate handling
                  </label>
                  <select
                    id="duplicate-mode"
                    className="crm-input"
                    value={duplicateMode}
                    onChange={(event) => {
                      setDuplicateMode(event.target.value);
                      requestKey.current = crypto.randomUUID();
                    }}
                    disabled={saving}
                  >
                    <option value="CREATE">Create records</option>
                    <option value="SKIP">Skip matching existing records</option>
                  </select>
                </div>
                {duplicateMode === 'SKIP' && (
                  <fieldset>
                    <legend className="crm-label">Match these fields exactly</legend>
                    <div className="grid sm:grid-cols-2 gap-3">
                      {fields
                        .filter(
                          (field) =>
                            !field.readOnly &&
                            mapping[field.key] &&
                            !['json', 'lineitems', 'textarea', 'richtext', 'boolean'].includes(
                              fieldType(field),
                            ),
                        )
                        .map((field) => (
                          <label key={field.key} className="flex items-center gap-2 text-sm">
                            <input
                              type="checkbox"
                              checked={matchFields.includes(field.key)}
                              onChange={(event) => {
                                setMatchFields((previous) =>
                                  event.target.checked
                                    ? [...previous, field.key]
                                    : previous.filter((key) => key !== field.key),
                                );
                                requestKey.current = crypto.randomUUID();
                              }}
                            />
                            {field.label}
                          </label>
                        ))}
                    </div>
                    <p className="crm-muted text-xs mt-2">
                      Every row must have values for the selected match fields. Matching records are
                      skipped; records are never silently merged.
                    </p>
                  </fieldset>
                )}
              </>
            )}
            <div className="flex justify-end gap-3">
              <Button onClick={onClose} disabled={saving}>
                Cancel
              </Button>
              <Button
                variant="primary"
                onClick={queue}
                disabled={
                  saving ||
                  !rows.length ||
                  fields.some(
                    (field) =>
                      !field.readOnly &&
                      field.required &&
                      !mapping[field.key] &&
                      defaultValue(field) === '',
                  ) ||
                  (duplicateMode === 'SKIP' && !matchFields.length)
                }
              >
                {saving ? 'Queuing…' : 'Queue ' + rows.length + ' rows'}
              </Button>
            </div>
          </>
        )}
      </div>
    </Modal>
  );
}
export default function ModuleWorkspace({ moduleKey }) {
  const params = useParams();
  const key = moduleKey || params.module;
  const {
    modules,
    user,
    organization,
    loading: workspaceLoading,
    error: workspaceError,
    loadWorkspace,
  } = useWorkspace();
  const module = modules.find((item) => item.key === key);
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const recordId = params.recordId;
  const isCreate = recordId === 'create';
  const isEdit = params.action === 'edit';
  const isDetail = Boolean(recordId && !isCreate && !isEdit);
  const isForm = isCreate || isEdit;
  const [page, setPage] = useState({
    content: [],
    number: 0,
    size: 30,
    totalElements: 0,
    totalPages: 1,
  });
  const [record, setRecord] = useState(null);
  const [recordKey, setRecordKey] = useState('');
  const [pageReadyKey, setPageReadyKey] = useState('');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [draft, setDraft] = useState({});
  const [refresh, setRefresh] = useState(0);
  const [selected, setSelected] = useState([]);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [importOpen, setImportOpen] = useState(false);
  const [conversionOpen, setConversionOpen] = useState(false);
  const [views, setViews] = useState([]);
  const [viewsLoading, setViewsLoading] = useState(true);
  const [viewsKey, setViewsKey] = useState('');
  const [viewsError, setViewsError] = useState('');
  const [viewName, setViewName] = useState('');
  const [saveViewOpen, setSaveViewOpen] = useState(false);
  const [deleteViewOpen, setDeleteViewOpen] = useState(false);
  const [showFilters, setShowFilters] = useState(false);
  const [recordLoadFailed, setRecordLoadFailed] = useState(false);
  const draftRoute = useRef('');
  const searchTimer = useRef(null);
  const [search, setSearch] = useState(searchParams.get('search') || '');
  const searchDraft = useRef(search);
  const [pipelines, setPipelines] = useState([]);
  const [pipelineError, setPipelineError] = useState('');
  const [recordAccess, setRecordAccess] = useState(null);
  const [accessError, setAccessError] = useState('');
  const [conversionOperation, setConversionOperation] = useState(null);
  const [conversionCheckError, setConversionCheckError] = useState('');
  const fields = useMemo(
    () =>
      (module?.fields || []).map((field) => ({
        ...field,
        label: field.label || titleCase(field.key),
        timeZone: organization?.timeZone || 'Asia/Kolkata',
      })),
    [module, organization?.timeZone],
  );
  const queryString = searchParams.toString();
  const rawViewId = searchParams.get('view') || '';
  const viewScope = user?.id + '/' + key;
  const currentViews = useMemo(
    () => (viewsKey === viewScope ? views : []),
    [viewsKey, viewScope, views],
  );
  const routeView = useMemo(() => {
    try {
      return { value: readModuleQuery(new URLSearchParams(queryString), fields), error: '' };
    } catch (failure) {
      return { value: readModuleQuery(new URLSearchParams(), fields), error: failure.message };
    }
  }, [queryString, fields]);
  const {
    size,
    page: pageNumber,
    sort,
    search: searchValue,
    columns,
    compact,
    wrap,
    filter,
  } = routeView.value;
  const filterQuery = filter ? JSON.stringify(filter) : '';
  const viewHydration = useMemo(() => {
    if (!rawViewId || routeView.value.snapshot)
      return { pending: false, error: '', configuration: null };
    if (viewsKey !== viewScope || viewsLoading)
      return { pending: true, error: '', configuration: null };
    if (viewsError)
      return {
        pending: false,
        error: 'This saved view could not be loaded. Retry saved views or choose All records.',
        configuration: null,
      };
    const view = currentViews.find((item) => String(item.id) === rawViewId);
    if (!view)
      return {
        pending: false,
        error: 'This saved view is unavailable. Choose another view or All records.',
        configuration: null,
      };
    try {
      return {
        pending: false,
        error: '',
        configuration: savedModuleView(view.configuration, fields),
      };
    } catch (failure) {
      return { pending: false, error: failure.message, configuration: null };
    }
  }, [
    rawViewId,
    routeView.value.snapshot,
    viewsKey,
    viewScope,
    viewsLoading,
    viewsError,
    currentViews,
    fields,
  ]);
  const listError = routeView.error || viewHydration.error;
  const awaitingView = Boolean(rawViewId && !routeView.value.snapshot);
  const recordReady = Boolean(
    record &&
      String(record.id) === String(recordId) &&
      recordKey === user?.id + '/' + key + '/' + recordId &&
      !recordLoadFailed,
  );
  const writable = Boolean(
    module &&
      (recordId && !isCreate
        ? recordReady && recordAccess?.canWrite === true
        : canWriteModule(user, module)),
  );
  const deletable = Boolean(
    module &&
      module.capabilities?.delete !== false &&
      (recordId && !isCreate
        ? recordReady && recordAccess?.canDelete === true
        : user?.roles?.includes('ROLE_ADMIN') ||
          user?.permissions?.includes(module.deletePermission || 'DELETE_' + module.permission)),
  );
  const path = module ? modulePath(module) : '';
  const pageQueryKey = JSON.stringify([
    user?.id,
    key,
    path,
    pageNumber,
    size,
    searchValue,
    sort,
    filterQuery,
    refresh,
  ]);
  const editableFields = fields.filter(
    (field) =>
      !field.readOnly &&
      (isCreate ||
        !Array.isArray(record?.editableFields) ||
        record.editableFields.includes(field.key)),
  );
  const contentWritable =
    writable &&
    !(key === 'leads' && (record?.isConverted || record?.status === 'CONVERTED')) &&
    (isCreate || !Array.isArray(record?.editableFields) || record.editableFields.length > 0);
  const formIdentity =
    user?.id +
    '/' +
    key +
    '/' +
    recordId +
    '/' +
    (isEdit ? 'edit' : isCreate ? 'create' : 'detail');
  const unsaved = useUnsavedRecordGuard({
    active: isForm && Boolean(module),
    formKey: formIdentity,
    draft,
    locked: saving,
  });
  const initializeDraftBaseline = unsaved.initialize;
  useEffect(() => {
    if (!path || !recordId || isCreate) {
      setRecordAccess(null);
      setAccessError('');
      return;
    }
    if (module.capabilities?.update === false && module.capabilities?.delete === false) {
      setRecordAccess({ canWrite: false, canDelete: false });
      return;
    }
    let active = true;
    setRecordAccess(null);
    setAccessError('');
    CRM_API.get(path + '/' + encodeURIComponent(recordId) + '/access')
      .then((response) => {
        if (active) setRecordAccess(response.data);
      })
      .catch((failure) => {
        if (active)
          setAccessError(
            apiError(
              failure,
              'Record access could not be verified. Editing is unavailable until it is checked.',
            ),
          );
      });
    return () => {
      active = false;
    };
  }, [
    path,
    recordId,
    isCreate,
    refresh,
    module?.capabilities?.update,
    module?.capabilities?.delete,
  ]);
  const statusField = fields.find(
    (field) => ['status', 'stage'].includes(field.key) && field.options?.length,
  );
  const filterValue = simpleModuleStatus(filter, statusField);
  useEffect(() => {
    if (key !== 'leads' || !recordId || isCreate || !writable) {
      setConversionOperation(null);
      setConversionCheckError('');
      return;
    }
    let active = true;
    setConversionOperation(null);
    setConversionCheckError('');
    CRM_API.get('/leads/' + recordId + '/conversion')
      .then((response) => {
        if (active && response.data.operationId) setConversionOperation(response.data);
      })
      .catch((failure) => {
        if (active && failure.response?.status !== 404)
          setConversionCheckError(
            apiError(
              failure,
              'Conversion status could not be checked. Refresh before starting another operation.',
            ),
          );
      });
    return () => {
      active = false;
    };
  }, [key, recordId, isCreate, writable, refresh]);
  const updateQuery = useCallback(
    (values, { replace = false, keepView = false } = {}) => {
      clearTimeout(searchTimer.current);
      setSearchParams(
        (previous) => {
          const next = new URLSearchParams(previous);
          const change = { ...values };
          const pendingSearch =
            !Object.hasOwn(change, 'search') &&
            searchDraft.current !== (previous.get('search') || '');
          if (pendingSearch) {
            change.search = searchDraft.current;
            change.page = 0;
          }
          if ((!keepView || pendingSearch) && !Object.hasOwn(change, 'view')) next.delete('view');
          Object.entries(change).forEach(([name, value]) => {
            if (value === '' || value === null || value === undefined) next.delete(name);
            else next.set(name, String(value));
          });
          return next;
        },
        { replace },
      );
    },
    [setSearchParams],
  );
  const updateQueryRef = useRef(updateQuery);
  useEffect(() => {
    updateQueryRef.current = updateQuery;
  }, [updateQuery]);
  useEffect(() => {
    clearTimeout(searchTimer.current);
    searchDraft.current = searchValue;
    setSearch(searchValue);
    return () => clearTimeout(searchTimer.current);
  }, [key, recordId, isEdit, queryString, searchValue]);
  useEffect(() => {
    setSelected([]);
    setNotice('');
    setShowFilters(false);
  }, [key]);
  useEffect(() => {
    setDeleteOpen(false);
    setDeleteViewOpen(false);
    setImportOpen(false);
    setConversionOpen(false);
    setSaveViewOpen(false);
  }, [key, recordId, isEdit]);
  useEffect(() => {
    if (!viewHydration.configuration || routeView.error) return;
    updateQuery(moduleViewQuery(viewHydration.configuration, rawViewId, pageNumber), {
      replace: true,
      keepView: true,
    });
  }, [viewHydration.configuration, routeView.error, rawViewId, pageNumber, updateQuery]);
  useEffect(() => {
    if (key !== 'deals') return;
    let active = true;
    CRM_API.get('/pipelines')
      .then((response) => {
        if (active) setPipelines(unwrap(response.data));
      })
      .catch((failure) => {
        if (active) setPipelineError(apiError(failure, 'Pipeline stages could not be loaded.'));
      });
    return () => {
      active = false;
    };
  }, [key]);
  useEffect(() => {
    if (!path || workspaceLoading) return;
    if (!recordId && (listError || awaitingView)) {
      setLoading(false);
      setError('');
      setPage({ content: [], number: 0, size, totalElements: 0, totalPages: 1 });
      setRecord(null);
      return;
    }
    let active = true;
    setLoading(true);
    setError('');
    setSelected([]);
    setRecord(null);
    setRecordKey('');
    setRecordLoadFailed(false);
    if (!recordId) draftRoute.current = '';
    const initializeDraft = (initial) => {
      const sameRoute = draftRoute.current === formIdentity;
      draftRoute.current = formIdentity;
      initializeDraftBaseline(initial, sameRoute && isForm);
      setDraft((previous) => (sameRoute && isForm ? { ...initial, ...previous } : initial));
    };
    const request = isCreate
      ? Promise.resolve(null)
      : recordId
        ? CRM_API.get(path + '/' + encodeURIComponent(recordId))
        : CRM_API.get(path, {
            params: {
              page: pageNumber,
              size,
              search: searchValue,
              sort,
              ...(filterQuery ? { filter: filterQuery } : {}),
            },
          });
    request
      .then((response) => {
        if (!active) return;
        if (isCreate) {
          setRecord(null);
          initializeDraft(
            Object.fromEntries(
              fields
                .filter((field) => !field.readOnly)
                .map((field) => [
                  field.key,
                  valueToDraft(
                    field.defaultValue ??
                      field.default ??
                      (field.key === 'assignedTo'
                        ? user.id
                        : field.key === 'currency'
                          ? organization?.currency
                          : field.required && field.options?.length
                            ? typeof field.options[0] === 'object'
                              ? field.options[0].value
                              : field.options[0]
                            : undefined),
                    field,
                  ),
                ]),
            ),
          );
        } else if (recordId) {
          const value = recordData(response.data);
          setRecord(value);
          setRecordKey(user.id + '/' + key + '/' + recordId);
          initializeDraft(
            Object.fromEntries(
              fields
                .filter((field) => !field.readOnly)
                .map((field) => [field.key, valueToDraft(value[field.key], field)]),
            ),
          );
        } else {
          const result = normalizePage(response.data, pageNumber, size);
          setPage(result);
          if (pageNumber >= Math.max(1, result.totalPages))
            updateQueryRef.current(
              { page: Math.max(0, result.totalPages - 1) },
              { replace: true, keepView: true },
            );
        }
      })
      .catch((failure) => {
        if (active) {
          setError(apiError(failure, 'Records could not be loaded.'));
          setRecordLoadFailed(Boolean(recordId && !isCreate));
        }
      })
      .finally(() => {
        if (active) {
          if (!recordId) setPageReadyKey(pageQueryKey);
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [
    path,
    recordId,
    isCreate,
    isEdit,
    isForm,
    key,
    pageNumber,
    size,
    searchValue,
    sort,
    filterQuery,
    listError,
    awaitingView,
    fields,
    refresh,
    workspaceLoading,
    organization?.currency,
    user.id,
    pageQueryKey,
    formIdentity,
    initializeDraftBaseline,
  ]);
  useEffect(() => {
    if (!key) return;
    let active = true;
    setViewsLoading(true);
    setViewsError('');
    setViews([]);
    CRM_API.get('/platform/views/' + key)
      .then((response) => {
        if (active) {
          setViews(unwrap(response.data));
          setViewsKey(viewScope);
        }
      })
      .catch((failure) => {
        if (active) {
          setViews([]);
          setViewsKey(viewScope);
          setViewsError(apiError(failure, 'Saved views could not be loaded.'));
        }
      })
      .finally(() => {
        if (active) setViewsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [key, viewScope, refresh]);
  const save = async (event) => {
    event.preventDefault();
    if (saving || !contentWritable) return;
    const saveAndNew = isCreate && event.nativeEvent?.submitter?.value === 'save-and-new';
    setSaving(true);
    setError('');
    try {
      const payload = preparePayload(editableFields, draft);
      const response = isEdit
        ? await CRM_API.put(path + '/' + recordId, payload)
        : await CRM_API.post(path, payload);
      const saved = recordData(response.data);
      unsaved.markSaved();
      setNotice(isEdit ? 'Record updated.' : 'Record created.');
      if (saveAndNew) draftRoute.current = '';
      else
        navigate('/dashboard/' + key + '/' + saved.id + (queryString ? '?' + queryString : ''), {
          replace: true,
        });
      setRefresh((value) => value + 1);
    } catch (failure) {
      setError(
        failure instanceof SyntaxError
          ? 'Enter valid JSON in the structured fields.'
          : apiError(failure),
      );
    } finally {
      setSaving(false);
    }
  };
  const deleteRecords = async () => {
    if (saving) return;
    const ids = recordId ? (recordReady ? [record.id] : []) : selected;
    if (!ids.length) return;
    setSaving(true);
    setError('');
    const results = await Promise.allSettled(ids.map((id) => CRM_API.delete(path + '/' + id)));
    const failed = results.flatMap((result, index) =>
      result.status === 'rejected' ? [ids[index]] : [],
    );
    setSaving(false);
    setDeleteOpen(false);
    setNotice(
      ids.length -
        failed.length +
        ' record(s) moved to the recycle bin.' +
        (failed.length
          ? ' ' + failed.length + ' record(s) could not be deleted; review them and retry.'
          : ''),
    );
    if (recordId && !failed.length)
      navigate('/dashboard/' + key + (queryString ? '?' + queryString : ''));
    setSelected([]);
    setRefresh((value) => value + 1);
  };
  const saveView = async (event) => {
    event.preventDefault();
    if (saving || listError || awaitingView) return;
    setSaving(true);
    setError('');
    try {
      const configuration = savedModuleView(
        { search, sort, columns, compact, wrap, filter, size },
        fields,
      );
      const response = await CRM_API.post('/platform/views/' + key, {
        name: viewName.trim(),
        configuration,
      });
      if (response.data?.id) updateQuery(moduleViewQuery(configuration, String(response.data.id)));
      setSaveViewOpen(false);
      setViewName('');
      setRefresh((value) => value + 1);
      setNotice('View saved.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const applyView = (value) => {
    if (!value) {
      updateQuery(resetModuleQuery);
      return;
    }
    const view = currentViews.find((item) => String(item.id) === value);
    if (!view) {
      setError('This saved view is unavailable.');
      return;
    }
    try {
      const configuration = savedModuleView(view.configuration, fields);
      updateQuery(moduleViewQuery(configuration, value));
      setError('');
    } catch (failure) {
      setError(failure.message);
    }
  };
  const deleteView = async () => {
    if (!rawViewId || saving) return;
    setSaving(true);
    try {
      await CRM_API.delete('/platform/views/' + key + '/' + encodeURIComponent(rawViewId));
      setViews((previous) => previous.filter((view) => String(view.id) !== rawViewId));
      updateQuery({ view: null }, { keepView: true });
      setDeleteViewOpen(false);
      setNotice('Saved view deleted.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const convertDocument = async (target) => {
    setSaving(true);
    setError('');
    try {
      const response = await CRM_API.post(path + '/' + record.id + '/convert', {
        targetModule: target,
      });
      const targetRecord = recordData(response.data);
      navigate('/dashboard/' + target + '/' + targetRecord.id);
      setNotice('Document converted.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const downloadDocument = async () => {
    setSaving(true);
    setError('');
    try {
      const response = await CRM_API.get(path + '/' + record.id + '/print', {
        responseType: 'blob',
      });
      const disposition = response.headers?.['content-disposition'] || '';
      const filename =
        /filename="?([^";]+)"?/.exec(disposition)?.[1] ||
        key + '-' + (record.documentNumber || record.id) + '.html';
      downloadText(response.data, filename, 'text/html;charset=utf-8');
    } catch (failure) {
      setError(apiError(failure, 'The document could not be downloaded.'));
    } finally {
      setSaving(false);
    }
  };
  const resumeConversion = async () => {
    if (!conversionOperation?.operationId) return;
    setSaving(true);
    setError('');
    try {
      const result = (
        await CRM_API.post('/lead-conversions/' + conversionOperation.operationId + '/retry')
      ).data;
      setConversionOperation(result);
      if (result.status === 'COMPLETE') {
        setNotice('Lead conversion completed.');
        setRefresh((value) => value + 1);
      } else
        setError(
          result.error ||
            'The conversion is still pending. Check or retry the same saved operation.',
        );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  if (workspaceLoading) return <Loading label="Loading your workspace…" />;
  if (!module)
    return (
      <div className="crm-page">
        <PageHeader title={titleCase(key)} />
        <ErrorMessage retry={loadWorkspace}>
          {workspaceError || 'This module is not available in the current workspace configuration.'}
        </ErrorMessage>
        <Button to="/dashboard">Return home</Button>
      </div>
    );
  const configuredPipeline = pipelines.find((item) => String(item.id) === String(draft.pipelineId));
  const formFields = fields.map((field) =>
    key === 'leads' && field.key === 'status'
      ? {
          ...field,
          options: (field.options || []).filter(
            (option) => (typeof option === 'object' ? option.value : option) !== 'CONVERTED',
          ),
        }
      : key === 'deals' && field.key === 'stage' && configuredPipeline?.stages?.length
        ? {
            ...field,
            options: configuredPipeline.stages.map((stage) => ({
              value: stage.code,
              label: stage.label,
            })),
          }
        : field,
  );
  const changeField = (field, value) =>
    setDraft((previous) => {
      const next = { ...previous, [field.key]: value };
      if (key === 'deals' && field.key === 'pipelineId') {
        const pipeline = pipelines.find((item) => String(item.id) === String(value));
        const stage =
          pipeline?.stages?.find((item) => item.code === previous.stage) || pipeline?.stages?.[0];
        if (stage) {
          next.stage = stage.code;
          next.probability = stage.probability;
        }
      }
      if (key === 'deals' && field.key === 'stage') {
        const stage = configuredPipeline?.stages?.find((item) => item.code === value);
        if (stage) next.probability = stage.probability;
      }
      return next;
    });
  const tableFields = moduleTableFields(fields);
  const visibleFields = columns
    .map((column) => tableFields.find((field) => field.key === column))
    .filter(Boolean);
  const sortableKeys = new Set(moduleSortFields(fields).map((field) => field.key));
  const linkQuery = new URLSearchParams(queryString);
  if (search !== searchValue) {
    if (search) linkQuery.set('search', search);
    else linkQuery.delete('search');
    linkQuery.set('page', '0');
    linkQuery.delete('view');
  }
  const querySuffix = linkQuery.size ? '?' + linkQuery.toString() : '';
  const moduleUrl = (suffix = '') => '/dashboard/' + key + suffix + querySuffix;
  const selectedView = currentViews.find((view) => String(view.id) === rawViewId);
  const customView = !rawViewId && !isDefaultModuleView(routeView.value, fields);
  const displayedError = error || (!recordId ? listError || viewsError : '');
  const moveColumn = (index, direction) => {
    const target = index + direction;
    if (target < 0 || target >= columns.length) return;
    const next = [...columns];
    [next[index], next[target]] = [next[target], next[index]];
    updateQuery({ columns: next.join(',') });
  };
  const hasAllSelected =
    page.content.length > 0 && page.content.every((item) => selected.includes(item.id));
  const singular = module.singularLabel || module.label.replace(/ies$/, 'y').replace(/s$/, '');
  return (
    <div className="crm-page">
      <PageHeader
        title={
          isForm
            ? (isEdit ? 'Edit ' : 'Create ') + singular
            : isDetail
              ? recordReady
                ? recordName(record)
                : singular
              : module.label
        }
        description={
          isForm
            ? 'Complete the record information below. Times use ' +
              (organization?.timeZone || 'Asia/Kolkata') +
              '.'
            : isDetail
              ? module.label + ' / Record #' + recordId
              : module.description ||
                'Manage and follow up on your ' + module.label.toLowerCase() + '.'
        }
      >
        {recordId ? (
          <>
            <Button to={moduleUrl()}>
              <ArrowLeft size={15} />
              All {module.label}
            </Button>
            {isDetail && recordReady && record?.sample && <Badge>Sample</Badge>}
            {isDetail && recordReady && <RecordSummary module={key} recordId={recordId} />}
            {isDetail && inventoryDocuments.includes(key) && (
              <Button disabled={saving || !record} onClick={downloadDocument}>
                <Download size={15} />
                Download document
              </Button>
            )}
            {isDetail &&
              recordReady &&
              record?.email &&
              fields.some((field) => field.key === 'email') && (
                <Button
                  to={
                    '/dashboard/emails?referenceModule=' +
                    encodeURIComponent(key) +
                    '&referenceId=' +
                    record.id
                  }
                >
                  Email history
                </Button>
              )}
            {isDetail && contentWritable && module.capabilities?.update !== false && (
              <Button to={moduleUrl('/' + recordId + '/edit')}>
                <Pencil size={15} />
                {record?.editableFields?.length === 1 && record.editableFields[0] === 'status'
                  ? 'Edit status'
                  : 'Edit'}
              </Button>
            )}
            {isDetail &&
              key === 'leads' &&
              writable &&
              !record?.isConverted &&
              record?.status !== 'CONVERTED' &&
              !conversionOperation && (
                <Button
                  variant="primary"
                  disabled={Boolean(conversionCheckError)}
                  onClick={() => setConversionOpen(true)}
                >
                  <ArrowRight size={15} />
                  Convert
                </Button>
              )}
            {isDetail && ['quotes', 'sales-orders'].includes(key) && writable && (
              <Button
                variant="primary"
                disabled={saving}
                onClick={() => convertDocument(key === 'quotes' ? 'sales-orders' : 'invoices')}
              >
                Convert to {key === 'quotes' ? 'sales order' : 'invoice'}
              </Button>
            )}
            {isDetail && deletable && (
              <IconButton label="Delete record" onClick={() => setDeleteOpen(true)}>
                <Trash2 size={16} />
              </IconButton>
            )}
          </>
        ) : (
          <>
            <IconButton label="Refresh records" onClick={() => setRefresh((value) => value + 1)}>
              <RefreshCw size={17} />
            </IconButton>
            {writable && module.capabilities?.create !== false && (
              <Button to={moduleUrl('/create')} variant="primary">
                <Plus size={16} />
                Create {singular}
              </Button>
            )}
          </>
        )}
      </PageHeader>
      <ErrorMessage retry={listError ? undefined : () => setRefresh((value) => value + 1)}>
        {displayedError}
      </ErrorMessage>
      {!recordId && listError && (
        <Button className="mb-4" onClick={() => updateQuery(resetModuleQuery)}>
          Reset list settings
        </Button>
      )}
      <ErrorMessage retry={() => setRefresh((value) => value + 1)}>{accessError}</ErrorMessage>
      <ErrorMessage retry={() => setRefresh((value) => value + 1)}>
        {conversionCheckError}
      </ErrorMessage>
      {conversionOperation && isDetail && (
        <div className="crm-notice">
          <div className="crm-toolbar justify-between">
            <span>
              Lead conversion: {titleCase(conversionOperation.status)}
              {conversionOperation.error ? ' · ' + conversionOperation.error : ''}
            </span>
            {writable && ['FAILED', 'IN_PROGRESS'].includes(conversionOperation.status) && (
              <Button disabled={saving} onClick={resumeConversion}>
                {saving ? 'Resuming…' : 'Resume saved conversion'}
              </Button>
            )}
            {conversionOperation.status === 'COMPLETE' && conversionOperation.contactId && (
              <Button to={'/dashboard/contacts/' + conversionOperation.contactId}>
                View contact
              </Button>
            )}
          </div>
        </div>
      )}
      {notice && (
        <div className="crm-notice flex items-center gap-2" role="status">
          <CheckCircle2 size={17} />
          <span className="flex-1">{notice}</span>
          <button type="button" onClick={() => setNotice('')} aria-label="Dismiss notification">
            <X size={15} />
          </button>
        </div>
      )}
      {module.status === 'CONFIGURATION_ONLY' && (
        <div className="crm-notice">
          <strong>Configuration records only.</strong> These definitions can be saved and reviewed.
          Execution of this capability is not implemented yet.
        </div>
      )}
      {loading || (!recordId && !listError && (awaitingView || pageReadyKey !== pageQueryKey)) ? (
        <Loading label={viewHydration.pending ? 'Applying saved view…' : undefined} />
      ) : recordLoadFailed && recordId && !isCreate ? null : isForm ? (
        <form onSubmit={save} className="crm-card">
          {!contentWritable ? (
            <div className="crm-panel">
              {isEdit && !recordAccess && !accessError ? (
                <Loading label="Checking record access…" />
              ) : (
                <ErrorMessage>
                  {Array.isArray(record?.editableFields) && record.editableFields.length === 0
                    ? 'This final document is read-only. You can still download it.'
                    : key === 'leads' && (record?.isConverted || record?.status === 'CONVERTED')
                      ? 'This lead has been converted and is read-only. Continue from its linked Contact or Deal.'
                      : 'You do not have permission to create or edit records in this module.'}
                </ErrorMessage>
              )}
            </div>
          ) : (
            <>
              <div className="crm-panel">
                {Array.isArray(record?.editableFields) && record.editableFields.length === 1 && (
                  <p className="crm-notice text-sm mb-5">
                    Document prices and content are frozen after draft. Only the permitted lifecycle
                    status can be changed.
                  </p>
                )}
                <fieldset className="crm-form-grid min-w-0" disabled={saving}>
                  {pipelineError && (
                    <div className="crm-span-all">
                      <ErrorMessage>{pipelineError}</ErrorMessage>
                    </div>
                  )}
                  {formFields
                    .filter((field) =>
                      editableFields.some((editable) => editable.key === field.key),
                    )
                    .map((field) =>
                      key === 'webforms' && field.key === 'fields' ? (
                        <WebformDesigner
                          key={field.key}
                          value={draft[field.key]}
                          sourceModule={draft.module}
                          onChange={(value) => changeField(field, value)}
                        />
                      ) : key === 'segments' && field.key === 'criteria' ? (
                        <SegmentCriteriaEditor
                          key={field.key}
                          value={draft[field.key]}
                          sourceModule={draft.module}
                          onChange={(value) => changeField(field, value)}
                        />
                      ) : (
                        <RecordField
                          key={field.key}
                          field={field}
                          value={draft[field.key]}
                          onChange={(value) => changeField(field, value)}
                        />
                      ),
                    )}
                </fieldset>
              </div>
              <div className="crm-modal-footer">
                <Button
                  to={moduleUrl(isEdit ? '/' + recordId : '')}
                  aria-disabled={saving}
                  onClick={(event) => {
                    if (saving) event.preventDefault();
                  }}
                >
                  Cancel
                </Button>
                {isCreate && (
                  <Button type="submit" name="saveAction" value="save-and-new" disabled={saving}>
                    Save and New
                  </Button>
                )}
                <Button
                  type="submit"
                  name="saveAction"
                  value="save"
                  variant="primary"
                  disabled={saving}
                >
                  {saving ? 'Saving…' : 'Save record'}
                </Button>
              </div>
            </>
          )}
        </form>
      ) : isDetail ? (
        recordReady ? (
          <>
            <section className="crm-card crm-panel">
              <div className="flex justify-between items-start gap-4 mb-6">
                <div>
                  <h2 className="font-medium text-base mb-1">Record information</h2>
                  <p className="crm-muted text-xs mb-0">
                    Created {displayDateTime(record.createdAt, organization?.timeZone)}
                  </p>
                </div>
                {(record.status || record.stage) && (
                  <Badge accent>{titleCase(record.status || record.stage)}</Badge>
                )}
              </div>
              <dl className="crm-form-grid">
                {fields
                  .filter((field) => field.key !== 'lineItems')
                  .map((field) => (
                    <div
                      key={field.key}
                      className={
                        ['textarea', 'richtext', 'json'].includes(fieldType(field))
                          ? 'crm-span-all'
                          : ''
                      }
                    >
                      <dt className="crm-muted text-xs mb-1">{field.label}</dt>
                      <dd className="m-0 whitespace-pre-wrap break-words">
                        {referenceModules[field.key] && record[field.key] ? (
                          <Link
                            className="underline"
                            to={
                              '/dashboard/' + referenceModules[field.key] + '/' + record[field.key]
                            }
                          >
                            Record #{record[field.key]}
                          </Link>
                        ) : (
                          formatValue(
                            record[field.key],
                            field,
                            record.currency || organization?.currency,
                          )
                        )}
                      </dd>
                    </div>
                  ))}
              </dl>
              {Array.isArray(record.lineItems) && (
                <div className="mt-6">
                  <h3 className="font-medium mb-3">Product line items</h3>
                  <div className="crm-table-scroll">
                    <table className="crm-table">
                      <thead>
                        <tr>
                          <th>Description</th>
                          <th>Quantity</th>
                          <th>List price</th>
                          <th>Discount %</th>
                          <th>Tax %</th>
                        </tr>
                      </thead>
                      <tbody>
                        {record.lineItems.map((item, index) => (
                          <tr key={index}>
                            <td>{item.description || 'Product #' + item.productId}</td>
                            <td>{item.quantity}</td>
                            <td>
                              {formatValue(item.listPrice, { type: 'currency' }, record.currency)}
                            </td>
                            <td>{item.discountPercent || 0}%</td>
                            <td>{item.taxPercent || 0}%</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                  <div className="flex flex-col items-end gap-2 mt-4">
                    {Object.entries(record.totals || {}).map(([name, value]) => (
                      <div className="flex gap-12 text-sm" key={name}>
                        <span className="crm-muted">
                          {titleCase(name.replace(/([a-z])([A-Z])/g, '$1 $2'))}
                        </span>
                        <strong>{formatValue(value, { type: 'currency' }, record.currency)}</strong>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </section>
            <RelatedInformation module={module} record={record} canWrite={writable} />
            <RelatedRecords module={module} record={record} />
            <RecordTags module={module} record={record} canWrite={writable} />
            {user?.roles?.includes('ROLE_ADMIN') && module.capabilities?.update !== false && (
              <RecordSharing
                module={module}
                record={record}
                onChanged={() => setRefresh((value) => value + 1)}
              />
            )}
            {key === 'campaigns' && <CampaignCommunication record={record} canWrite={writable} />}
            {key === 'cases' && <CaseConversation record={record} canWrite={writable} />}
            {key === 'webforms' && user?.roles?.includes('ROLE_ADMIN') && (
              <WebformPublication
                record={record}
                onChanged={() => setRefresh((value) => value + 1)}
              />
            )}
            {key === 'segments' && <SegmentMembers record={record} />}
          </>
        ) : (
          !error && (
            <EmptyState
              title="Record not found"
              description="This record may have been removed or is no longer accessible."
            />
          )
        )
      ) : (
        <section className="crm-card overflow-hidden">
          <div className="p-4 space-y-3 border-b" style={{ borderColor: 'var(--crm-border)' }}>
            <div className="crm-toolbar justify-between">
              <div className="crm-toolbar">
                <select
                  className="crm-input w-auto min-w-[150px]"
                  aria-label="Saved views"
                  onChange={(event) => applyView(event.target.value)}
                  value={rawViewId || (customView ? '__custom__' : '')}
                >
                  <option value="">All {module.label}</option>
                  {customView && (
                    <option value="__custom__" disabled>
                      Custom view
                    </option>
                  )}
                  {rawViewId && !selectedView && (
                    <option value={rawViewId} disabled>
                      {viewsLoading ? 'Loading saved view…' : 'Unavailable saved view'}
                    </option>
                  )}
                  {currentViews.map((view) => (
                    <option key={view.id} value={view.id}>
                      {view.name}
                    </option>
                  ))}
                </select>
                <div className="relative">
                  <Search size={15} className="absolute left-3 top-3 crm-muted" />
                  <input
                    className="crm-input pl-9 max-w-[260px]"
                    aria-label={'Search ' + module.label.toLowerCase()}
                    placeholder={'Search ' + module.label.toLowerCase() + '…'}
                    value={search}
                    onChange={(event) => {
                      const value = event.target.value;
                      setSearch(value);
                      searchDraft.current = value;
                      clearTimeout(searchTimer.current);
                      searchTimer.current = setTimeout(
                        () => updateQuery({ search: value, page: 0 }),
                        300,
                      );
                    }}
                  />
                </div>
                {statusField && (!filter || filterValue) && (
                  <select
                    className="crm-input w-auto"
                    aria-label={'Filter by ' + statusField.label}
                    value={filterValue}
                    onChange={(event) => {
                      updateQuery({
                        filter: event.target.value
                          ? JSON.stringify({
                              field: statusField.key,
                              operator: 'EQ',
                              value: event.target.value,
                            })
                          : null,
                        status: null,
                        stage: null,
                        page: 0,
                      });
                    }}
                  >
                    <option value="">All {statusField.label.toLowerCase()}</option>
                    {statusField.options.map((option) => (
                      <option
                        key={typeof option === 'object' ? option.value : option}
                        value={typeof option === 'object' ? option.value : option}
                      >
                        {typeof option === 'object' ? option.label : titleCase(option)}
                      </option>
                    ))}
                  </select>
                )}
                <Button
                  aria-expanded={showFilters}
                  aria-controls="module-advanced-filters"
                  onClick={() => setShowFilters((value) => !value)}
                >
                  <SlidersHorizontal size={15} />
                  Filters{filter && <Badge>{countModuleConditions(filter)}</Badge>}
                </Button>
                {filter && (
                  <Button
                    variant="ghost"
                    onClick={() =>
                      updateQuery({ filter: null, status: null, stage: null, page: 0 })
                    }
                  >
                    Clear filters
                  </Button>
                )}
                <ModuleSortMenu
                  fields={fields}
                  sort={sort}
                  onApply={(value) => updateQuery({ sort: value, page: 0 })}
                />
              </div>
              <div className="crm-toolbar">
                <Button
                  onClick={() => {
                    if (search !== searchValue) updateQuery({ search, page: 0 });
                    setViewName('');
                    setSaveViewOpen(true);
                  }}
                  disabled={saving || Boolean(listError) || awaitingView}
                >
                  Save view
                </Button>
                {selectedView && (
                  <IconButton
                    label="Delete saved view"
                    disabled={saving}
                    onClick={() => setDeleteViewOpen(true)}
                  >
                    <Trash2 size={15} />
                  </IconButton>
                )}
                <Button
                  onClick={() =>
                    downloadText(
                      csvText(page.content, visibleFields),
                      key + '-page-' + (pageNumber + 1) + '.csv',
                    )
                  }
                  disabled={!page.content.length}
                >
                  <Download size={15} />
                  Export page
                </Button>
                {writable && !inventoryDocuments.includes(key) && (
                  <Button onClick={() => setImportOpen(true)}>
                    <Upload size={15} />
                    Import
                  </Button>
                )}
                <Popover>
                  <PopoverButton className="crm-icon-button" aria-label="View settings">
                    <SlidersHorizontal size={17} />
                  </PopoverButton>
                  <PopoverPanel anchor="bottom end" className="crm-dropdown p-4 z-[70]">
                    <h3 className="font-medium text-sm mb-3">View settings</h3>
                    <div className="space-y-2 max-h-64 overflow-y-auto">
                      {tableFields.map((field) => (
                        <label key={field.key} className="flex items-center gap-2 text-sm">
                          <input
                            type="checkbox"
                            checked={columns.includes(field.key)}
                            disabled={columns.includes(field.key) && columns.length === 1}
                            onChange={(event) =>
                              updateQuery({
                                columns: (event.target.checked
                                  ? [...columns, field.key]
                                  : columns.filter((value) => value !== field.key)
                                ).join(','),
                              })
                            }
                          />
                          {field.label}
                        </label>
                      ))}
                    </div>
                    <div
                      className="space-y-2 mt-4 border-t pt-3"
                      style={{ borderColor: 'var(--crm-border)' }}
                    >
                      <p className="text-xs crm-muted">Column order</p>
                      {columns.map((column, index) => (
                        <div className="flex items-center gap-2 text-sm" key={column}>
                          <span className="flex-1">
                            {tableFields.find((field) => field.key === column)?.label}
                          </span>
                          <IconButton
                            label={
                              'Move ' +
                              tableFields.find((field) => field.key === column)?.label +
                              ' column left'
                            }
                            disabled={index === 0}
                            onClick={() => moveColumn(index, -1)}
                          >
                            <ChevronLeft size={14} />
                          </IconButton>
                          <IconButton
                            label={
                              'Move ' +
                              tableFields.find((field) => field.key === column)?.label +
                              ' column right'
                            }
                            disabled={index === columns.length - 1}
                            onClick={() => moveColumn(index, 1)}
                          >
                            <ChevronRight size={14} />
                          </IconButton>
                        </div>
                      ))}
                      <Button
                        onClick={() =>
                          updateQuery({ columns: defaultModuleColumns(fields).join(',') })
                        }
                      >
                        Reset columns
                      </Button>
                    </div>
                    <div
                      className="space-y-3 border-t mt-4 pt-4"
                      style={{ borderColor: 'var(--crm-border)' }}
                    >
                      <label className="flex items-center gap-2 text-sm">
                        <input
                          type="checkbox"
                          checked={compact}
                          onChange={(event) =>
                            updateQuery({ compact: event.target.checked ? '1' : null })
                          }
                        />
                        Compact rows
                      </label>
                      <label className="flex items-center gap-2 text-sm">
                        <input
                          type="checkbox"
                          checked={wrap}
                          onChange={(event) =>
                            updateQuery({ wrap: event.target.checked ? '1' : null })
                          }
                        />
                        Wrap text
                      </label>
                    </div>
                  </PopoverPanel>
                </Popover>
              </div>
            </div>
            {selected.length > 0 && (
              <div className="crm-toolbar">
                <Badge>{selected.length} selected</Badge>
                <Button variant="ghost" onClick={() => setSelected([])}>
                  Clear selection
                </Button>
                {deletable && (
                  <Button variant="danger" onClick={() => setDeleteOpen(true)}>
                    <Trash2 size={14} />
                    Delete selected
                  </Button>
                )}
              </div>
            )}
          </div>
          {showFilters && (
            <ModuleAdvancedFilters
              key={key + ':' + filterQuery}
              fields={fields}
              filter={filter}
              timeZone={organization?.timeZone || 'Asia/Kolkata'}
              onClose={() => setShowFilters(false)}
              onApply={(value) => {
                updateQuery({
                  filter: value ? JSON.stringify(value) : null,
                  status: null,
                  stage: null,
                  page: 0,
                });
                setShowFilters(false);
              }}
            />
          )}
          {!listError && page.content.length ? (
            <div className="crm-table-scroll">
              <table className={'crm-table' + (compact ? ' crm-table-compact' : '')}>
                <thead>
                  <tr>
                    <th className="w-10">
                      <input
                        type="checkbox"
                        aria-label="Select all records on this page"
                        checked={hasAllSelected}
                        onChange={(event) =>
                          setSelected(
                            event.target.checked ? page.content.map((item) => item.id) : [],
                          )
                        }
                      />
                    </th>
                    {visibleFields.map((field) => (
                      <th
                        key={field.key}
                        aria-sort={
                          sort.startsWith(field.key + ',')
                            ? sort.endsWith('asc')
                              ? 'ascending'
                              : 'descending'
                            : undefined
                        }
                      >
                        {sortableKeys.has(field.key) ? (
                          <button
                            type="button"
                            className="flex items-center gap-2"
                            onClick={() =>
                              updateQuery({
                                sort:
                                  field.key + ',' + (sort === field.key + ',asc' ? 'desc' : 'asc'),
                                page: 0,
                              })
                            }
                          >
                            {field.label}
                            <ArrowUpDown size={12} />
                            {sort.startsWith(field.key + ',') && (
                              <span className="sr-only">
                                sorted {sort.endsWith('asc') ? 'ascending' : 'descending'}
                              </span>
                            )}
                          </button>
                        ) : (
                          field.label
                        )}
                      </th>
                    ))}
                    <th>
                      <span className="sr-only">Record actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {page.content.map((item) => (
                    <tr
                      key={item.id}
                      className={selected.includes(item.id) ? 'crm-table-row-selected' : undefined}
                    >
                      <td>
                        <input
                          type="checkbox"
                          aria-label={'Select ' + recordName(item)}
                          checked={selected.includes(item.id)}
                          onChange={(event) =>
                            setSelected((previous) =>
                              event.target.checked
                                ? [...previous, item.id]
                                : previous.filter((id) => id !== item.id),
                            )
                          }
                        />
                      </td>
                      {visibleFields.map((field, index) => (
                        <td
                          key={field.key}
                          className={wrap ? 'whitespace-normal' : 'whitespace-nowrap'}
                        >
                          {index === 0 ? (
                            <span className="inline-flex items-center gap-2">
                              <Link to={moduleUrl('/' + item.id)}>
                                {formatValue(
                                  item[field.key],
                                  field,
                                  item.currency || organization?.currency,
                                )}
                              </Link>
                              {item.sample && <Badge>Sample</Badge>}
                            </span>
                          ) : ['status', 'stage'].includes(field.key) ? (
                            <Badge
                              accent={['ACTIVE', 'CLOSED_WON', 'COMPLETE', 'APPROVED'].includes(
                                item[field.key],
                              )}
                            >
                              {titleCase(item[field.key] || '—')}
                            </Badge>
                          ) : (
                            formatValue(
                              item[field.key],
                              field,
                              item.currency || organization?.currency,
                            )
                          )}
                        </td>
                      ))}
                      <td>
                        <Link
                          to={moduleUrl('/' + item.id)}
                          className="crm-icon-button"
                          aria-label={'View ' + recordName(item)}
                        >
                          <ChevronRight size={16} />
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            !error &&
            !listError &&
            !awaitingView && (
              <EmptyState
                title={'No ' + module.label.toLowerCase() + ' found'}
                description={
                  searchValue || filter
                    ? 'Try changing your search or filters.'
                    : 'Create your first ' + singular.toLowerCase() + ' to get started.'
                }
                action={
                  writable &&
                  module.capabilities?.create !== false && (
                    <Button to={moduleUrl('/create')} variant="primary">
                      <Plus size={15} />
                      Create {singular}
                    </Button>
                  )
                }
              />
            )
          )}
          <div className="crm-pagination">
            <span className="crm-muted text-xs">
              {page.totalElements} records
              {page.totalElements ? ' · Page ' + (pageNumber + 1) + ' of ' + page.totalPages : ''}
            </span>
            <div className="crm-toolbar">
              <select
                className="crm-input w-auto text-xs"
                aria-label="Records per page"
                value={size}
                onChange={(event) => updateQuery({ size: event.target.value, page: 0 })}
              >
                {[...new Set([10, 20, 30, 50, 100, size])]
                  .sort((a, b) => a - b)
                  .map((value) => (
                    <option key={value} value={value}>
                      {value} / page
                    </option>
                  ))}
              </select>
              <IconButton
                label="Previous page"
                disabled={pageNumber === 0}
                onClick={() => updateQuery({ page: pageNumber - 1 }, { keepView: true })}
              >
                <ChevronLeft size={16} />
              </IconButton>
              <IconButton
                label="Next page"
                disabled={pageNumber + 1 >= page.totalPages}
                onClick={() => updateQuery({ page: pageNumber + 1 }, { keepView: true })}
              >
                <ChevronRight size={16} />
              </IconButton>
            </div>
          </div>
        </section>
      )}
      <Modal
        open={deleteOpen}
        onClose={() => !saving && setDeleteOpen(false)}
        title="Delete records"
        footer={
          <>
            <Button onClick={() => setDeleteOpen(false)} disabled={saving}>
              Cancel
            </Button>
            <Button
              variant="danger"
              disabled={saving || (!recordId && !selected.length)}
              onClick={deleteRecords}
            >
              {saving ? 'Deleting…' : 'Delete ' + (recordId ? 1 : selected.length) + ' record(s)'}
            </Button>
          </>
        }
      >
        <p>
          Selected records will be moved to the recycle bin. Related information is retained
          according to the workspace’s record policies.
        </p>
      </Modal>
      <UnsavedRecordDialog guard={unsaved} saving={saving} />
      <Modal
        open={deleteViewOpen}
        onClose={() => !saving && setDeleteViewOpen(false)}
        title="Delete saved view"
        footer={
          <>
            <Button disabled={saving} onClick={() => setDeleteViewOpen(false)}>
              Cancel
            </Button>
            <Button variant="danger" disabled={saving} onClick={deleteView}>
              {saving ? 'Deleting…' : 'Delete view'}
            </Button>
          </>
        }
      >
        <p>
          Delete {selectedView?.name || 'this saved view'}? The CRM records will remain available.
        </p>
      </Modal>
      <Modal open={saveViewOpen} onClose={() => setSaveViewOpen(false)} title="Save current view">
        <form onSubmit={saveView} className="space-y-5">
          <label className="crm-label" htmlFor="view-name">
            View name
            <input
              className="crm-input mt-2"
              id="view-name"
              value={viewName}
              onChange={(event) => setViewName(event.target.value)}
              maxLength={100}
              required
            />
          </label>
          <div className="flex justify-end">
            <Button type="submit" variant="primary" disabled={saving || !viewName.trim()}>
              {saving ? 'Saving…' : 'Save view'}
            </Button>
          </div>
        </form>
      </Modal>
      <CsvImportDialog
        open={importOpen}
        onClose={() => setImportOpen(false)}
        module={module}
        fields={fields}
        onComplete={() => setRefresh((value) => value + 1)}
      />
      <ConversionDialog
        open={conversionOpen}
        onClose={() => setConversionOpen(false)}
        record={record || {}}
        onConverted={(result) => {
          setNotice(
            'Lead converted successfully. Account #' +
              result.accountId +
              ' · Contact #' +
              result.contactId,
          );
          setRefresh((value) => value + 1);
        }}
      />
    </div>
  );
}
