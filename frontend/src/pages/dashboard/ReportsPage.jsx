import { useCallback, useEffect, useMemo, useState } from 'react';
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts';
import { Plus, RefreshCw, Play, Download, Trash2, X } from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API, apiError } from '../../services/api';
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
import { canManage, downloadText, formatValue, normalizePage, titleCase } from '../../lib/crm';
const supported = [
  'leads',
  'contacts',
  'accounts',
  'deals',
  'campaigns',
  'cases',
  'tickets',
  'activities',
];
const emptyDefinition = {
  name: '',
  description: '',
  module: 'deals',
  fields: [],
  conditions: [],
  operator: 'AND',
  groupBy: [],
  operation: '',
  aggregateField: '',
};
const typeOf = (field) => String(field?.type || 'text').toLowerCase();
const numberTypes = ['number', 'integer', 'decimal', 'currency', 'money'];
export default function ReportsPage() {
  const { modules, user, organization } = useWorkspace();
  const sources = useMemo(
    () => modules.filter((module) => supported.includes(module.key)),
    [modules],
  );
  const [reports, setReports] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState(emptyDefinition);
  const [saving, setSaving] = useState(false);
  const [active, setActive] = useState(null);
  const [result, setResult] = useState(null);
  const [running, setRunning] = useState(false);
  const [deleting, setDeleting] = useState(null);
  const [chart, setChart] = useState(false);
  const [refresh, setRefresh] = useState(0);
  const source = sources.find((module) => module.key === form.module) || sources[0];
  const fields = useMemo(
    () =>
      source?.fields?.filter(
        (field) => !['json', 'lineitems', 'textarea', 'richtext'].includes(typeOf(field)),
      ) || [],
    [source],
  );
  const allowed = canManage(user) || user?.permissions?.includes('VIEW_ANALYTICS');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setReports(
        normalizePage(
          (
            await CRM_API.get('/analytics/reports', {
              params: { page, size: 20, sort: 'createdAt,desc' },
            })
          ).data,
          page,
          20,
        ),
      );
    } catch (failure) {
      setError(apiError(failure, 'Reports could not be loaded.'));
    } finally {
      setLoading(false);
    }
  }, [page]);
  useEffect(() => {
    load();
  }, [load, refresh]);
  const create = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const typed = form.conditions
        .filter((condition) => condition.field)
        .map((condition) => {
          const field = fields.find((item) => item.key === condition.field);
          return {
            ...condition,
            value: numberTypes.includes(typeOf(field))
              ? Number(condition.value)
              : typeOf(field) === 'boolean'
                ? condition.value === 'true'
                : condition.value,
          };
        });
      const definition = {
        module: source.key,
        timezone: organization?.timeZone || 'Asia/Kolkata',
        fields: form.fields.length ? form.fields : fields.slice(0, 5).map((field) => field.key),
        filter: typed.length ? { operator: form.operator, conditions: typed } : null,
        groupBy: form.operation ? [...new Set(form.groupBy)] : [],
        aggregate: form.operation
          ? {
              operation: form.operation,
              ...(form.operation === 'COUNT' ? {} : { field: form.aggregateField }),
            }
          : null,
      };
      const saved = (
        await CRM_API.post('/analytics/reports', {
          name: form.name,
          description: form.description,
          type: source.key.toUpperCase(),
          data: JSON.stringify(definition),
        })
      ).data;
      setOpen(false);
      setRefresh((value) => value + 1);
      await run(saved);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const run = async (report) => {
    setActive(report);
    setResult(null);
    setRunning(true);
    setError('');
    try {
      const data = (await CRM_API.post('/analytics/reports/' + report.id + '/run')).data;
      setResult(data);
      setChart(false);
    } catch (failure) {
      setError(apiError(failure, 'The report could not run. No result has been substituted.'));
    } finally {
      setRunning(false);
    }
  };
  const exportReport = async (report) => {
    setError('');
    try {
      const response = await CRM_API.get('/analytics/reports/' + report.id + '/export', {
        responseType: 'blob',
      });
      downloadText(
        response.data,
        (report.name || 'report').replace(/[^a-z0-9_-]/gi, '_') + '.csv',
        'text/csv;charset=utf-8',
      );
    } catch (failure) {
      setError(apiError(failure, 'The report could not be exported.'));
    }
  };
  const remove = async () => {
    setSaving(true);
    setError('');
    try {
      await CRM_API.delete('/analytics/reports/' + deleting.id);
      if (active?.id === deleting.id) {
        setActive(null);
        setResult(null);
      }
      setDeleting(null);
      setRefresh((value) => value + 1);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const changeSource = (value) => {
    const next = sources.find((module) => module.key === value);
    setForm((previous) => ({
      ...previous,
      module: value,
      fields: next?.fields?.slice(0, 5).map((field) => field.key) || [],
      conditions: [],
      groupBy: [],
      aggregateField: '',
    }));
  };
  const setCondition = (index, key, value) =>
    setForm((previous) => ({
      ...previous,
      conditions: previous.conditions.map((condition, item) =>
        item === index ? { ...condition, [key]: value } : condition,
      ),
    }));
  const numericColumn = result?.columns?.find(
    (column) =>
      result.rows?.some((row) => typeof row[column.key] === 'number') &&
      !form.groupBy.includes(column.key),
  );
  const labelColumn = result?.columns?.find((column) => column.key !== numericColumn?.key);
  return (
    <div className="crm-page">
      <PageHeader
        title="Reports"
        description="Saved definitions, calculated from the CRM records your role can access."
      >
        {canManage(user) && <Button to="/dashboard/report-schedules">Scheduled exports</Button>}
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        {allowed && (
          <Button
            variant="primary"
            disabled={!sources.length}
            onClick={() => {
              setForm({
                ...emptyDefinition,
                module: sources.find((module) => module.key === 'deals')?.key || sources[0]?.key,
                fields: [],
              });
              setError('');
              setOpen(true);
            }}
          >
            <Plus size={15} />
            Create report
          </Button>
        )}
      </PageHeader>
      <ErrorMessage retry={!open ? load : undefined}>{error}</ErrorMessage>
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading />
        ) : !reports.content.length ? (
          <EmptyState
            title="Make room for a useful answer."
            description="Create a report to choose a source, fields, filters, and optional grouping."
          />
        ) : (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Report</th>
                  <th>Source</th>
                  <th>Created</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {reports.content.map((report) => (
                  <tr key={report.id}>
                    <td>
                      <button
                        type="button"
                        onClick={() => run(report)}
                        className="text-left font-medium hover:underline"
                      >
                        {report.name}
                      </button>
                      {report.description && (
                        <p className="crm-muted text-xs mb-0 mt-1">{report.description}</p>
                      )}
                    </td>
                    <td>
                      <Badge>{titleCase(report.type)}</Badge>
                    </td>
                    <td>
                      {report.createdAt ? new Date(report.createdAt).toLocaleDateString() : '—'}
                    </td>
                    <td>
                      <div className="crm-toolbar">
                        <Button variant="ghost" onClick={() => run(report)}>
                          <Play size={14} />
                          Run
                        </Button>
                        <IconButton
                          label={'Export ' + report.name}
                          onClick={() => exportReport(report)}
                        >
                          <Download size={16} />
                        </IconButton>
                        {allowed && (
                          <IconButton
                            label={'Delete ' + report.name}
                            onClick={() => setDeleting(report)}
                          >
                            <Trash2 size={16} />
                          </IconButton>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div
          className="px-5 py-4 crm-toolbar justify-between border-t"
          style={{ borderColor: 'var(--crm-border)' }}
        >
          <span className="crm-muted text-xs">{reports.totalElements} reports</span>
          <div className="crm-toolbar">
            <Button onClick={() => setPage((value) => value - 1)} disabled={page === 0}>
              Previous
            </Button>
            <span className="text-sm">
              {page + 1} / {reports.totalPages}
            </span>
            <Button
              onClick={() => setPage((value) => value + 1)}
              disabled={page + 1 >= reports.totalPages}
            >
              Next
            </Button>
          </div>
        </div>
      </section>
      {active && (
        <section className="crm-card mt-6 overflow-hidden">
          <div className="crm-panel flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="font-serif text-2xl m-0">{active.name}</h2>
              <p className="crm-muted text-xs mt-2 mb-0">
                {running
                  ? 'Running report…'
                  : result
                    ? (result.totalRows ?? result.rows?.length ?? 0) + ' result rows'
                    : ''}
              </p>
            </div>
            <div className="crm-toolbar">
              {numericColumn && labelColumn && (
                <Button onClick={() => setChart((value) => !value)}>
                  {chart ? 'Show table' : 'Show chart'}
                </Button>
              )}
              <Button onClick={() => exportReport(active)} disabled={running || !result}>
                <Download size={15} />
                Export CSV
              </Button>
              <IconButton
                label="Close report results"
                onClick={() => {
                  setActive(null);
                  setResult(null);
                }}
              >
                <X size={17} />
              </IconButton>
            </div>
          </div>
          {running ? (
            <Loading label="Calculating report…" />
          ) : result ? (
            result.rows?.length ? (
              chart && numericColumn && labelColumn ? (
                <div className="p-5 h-80">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={result.rows}>
                      <CartesianGrid stroke="var(--crm-border)" vertical={false} />
                      <XAxis
                        dataKey={labelColumn.key}
                        tick={{ fill: 'var(--crm-muted)', fontSize: 12 }}
                      />
                      <YAxis tick={{ fill: 'var(--crm-muted)', fontSize: 12 }} />
                      <Tooltip />
                      <Bar
                        dataKey={numericColumn.key}
                        name={numericColumn.label}
                        fill="#059669"
                        radius={[6, 6, 0, 0]}
                      />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : (
                <div className="crm-table-scroll">
                  <table className="crm-table">
                    <thead>
                      <tr>
                        {result.columns?.map((column) => (
                          <th key={column.key}>{column.label}</th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {result.rows.map((row, index) => (
                        <tr key={row.id || index}>
                          {result.columns?.map((column) => (
                            <td key={column.key}>
                              {formatValue(row[column.key], column, organization?.currency)}
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )
            ) : (
              <EmptyState
                title="No matching records"
                description="Review the report’s source and conditions."
              />
            )
          ) : null}
        </section>
      )}
      <Modal open={open} onClose={() => !saving && setOpen(false)} title="Create a report" wide>
        <form onSubmit={create} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          <div className="crm-form-grid">
            <div>
              <label className="crm-label" htmlFor="report-name">
                Report name *
              </label>
              <input
                id="report-name"
                className="crm-input"
                required
                maxLength={150}
                value={form.name}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, name: event.target.value }))
                }
              />
            </div>
            <div>
              <label className="crm-label" htmlFor="report-source">
                Source module
              </label>
              <select
                id="report-source"
                className="crm-input"
                value={source?.key || ''}
                onChange={(event) => changeSource(event.target.value)}
              >
                {sources.map((module) => (
                  <option key={module.key} value={module.key}>
                    {module.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="crm-span-all">
              <label className="crm-label" htmlFor="report-description">
                Description
              </label>
              <input
                id="report-description"
                className="crm-input"
                value={form.description}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, description: event.target.value }))
                }
              />
            </div>
          </div>
          <fieldset>
            <legend className="crm-label mb-3">Visible fields</legend>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
              {fields.map((field) => (
                <label key={field.key} className="text-sm flex items-center gap-2">
                  <input
                    type="checkbox"
                    checked={
                      form.fields.length
                        ? form.fields.includes(field.key)
                        : fields.slice(0, 5).some((item) => item.key === field.key)
                    }
                    onChange={(event) =>
                      setForm((previous) => {
                        const selected = previous.fields.length
                          ? previous.fields
                          : fields.slice(0, 5).map((item) => item.key);
                        return {
                          ...previous,
                          fields: event.target.checked
                            ? [...selected, field.key]
                            : selected.filter((key) => key !== field.key),
                        };
                      })
                    }
                  />
                  {field.label}
                </label>
              ))}
            </div>
          </fieldset>
          <section>
            <div className="crm-toolbar justify-between mb-3">
              <h3 className="text-sm font-medium m-0">Filter records</h3>
              <Button
                onClick={() =>
                  setForm((previous) => ({
                    ...previous,
                    conditions: [
                      ...previous.conditions,
                      { field: fields[0]?.key || '', operator: 'EQ', value: '' },
                    ],
                  }))
                }
                disabled={form.conditions.length >= 8}
              >
                <Plus size={14} />
                Add condition
              </Button>
            </div>
            {form.conditions.length > 1 && (
              <label className="crm-label">
                Match{' '}
                <select
                  className="crm-select ml-2"
                  value={form.operator}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, operator: event.target.value }))
                  }
                >
                  <option value="AND">all conditions</option>
                  <option value="OR">any condition</option>
                </select>
              </label>
            )}
            <div className="space-y-3">
              {form.conditions.map((condition, index) => (
                <div className="flex flex-wrap gap-2" key={index}>
                  <select
                    className="crm-select flex-1"
                    aria-label={'Filter field ' + (index + 1)}
                    value={condition.field}
                    onChange={(event) => setCondition(index, 'field', event.target.value)}
                  >
                    {fields.map((field) => (
                      <option key={field.key} value={field.key}>
                        {field.label}
                      </option>
                    ))}
                  </select>
                  <select
                    className="crm-select"
                    aria-label={'Filter operator ' + (index + 1)}
                    value={condition.operator}
                    onChange={(event) => setCondition(index, 'operator', event.target.value)}
                  >
                    {['EQ', 'NE', 'GT', 'GTE', 'LT', 'LTE', 'CONTAINS'].map((operator) => (
                      <option key={operator} value={operator}>
                        {
                          {
                            EQ: 'is',
                            NE: 'is not',
                            GT: 'greater than',
                            GTE: 'at least',
                            LT: 'less than',
                            LTE: 'at most',
                            CONTAINS: 'contains',
                          }[operator]
                        }
                      </option>
                    ))}
                  </select>
                  <input
                    className="crm-input flex-1 min-w-[120px]"
                    aria-label={'Filter value ' + (index + 1)}
                    required
                    value={condition.value}
                    onChange={(event) => setCondition(index, 'value', event.target.value)}
                    type={
                      numberTypes.includes(
                        typeOf(fields.find((field) => field.key === condition.field)),
                      )
                        ? 'number'
                        : typeOf(fields.find((field) => field.key === condition.field)) === 'date'
                          ? 'date'
                          : 'text'
                    }
                  />
                  <IconButton
                    label={'Remove condition ' + (index + 1)}
                    onClick={() =>
                      setForm((previous) => ({
                        ...previous,
                        conditions: previous.conditions.filter((_, item) => item !== index),
                      }))
                    }
                  >
                    <X size={15} />
                  </IconButton>
                </div>
              ))}
            </div>
          </section>
          <div className="crm-form-grid">
            <div>
              <label className="crm-label" htmlFor="report-operation">
                Calculation
              </label>
              <select
                className="crm-input"
                id="report-operation"
                value={form.operation}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, operation: event.target.value }))
                }
              >
                <option value="">Record list</option>
                {['COUNT', 'SUM', 'AVG', 'MIN', 'MAX'].map((value) => (
                  <option key={value} value={value}>
                    {titleCase(value)}
                  </option>
                ))}
              </select>
            </div>
            {form.operation && form.operation !== 'COUNT' && (
              <div>
                <label className="crm-label" htmlFor="report-value">
                  Numeric field *
                </label>
                <select
                  className="crm-input"
                  id="report-value"
                  required
                  value={form.aggregateField}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, aggregateField: event.target.value }))
                  }
                >
                  <option value="">Select a numeric field</option>
                  {fields
                    .filter((field) => numberTypes.includes(typeOf(field)))
                    .map((field) => (
                      <option key={field.key} value={field.key}>
                        {field.label}
                      </option>
                    ))}
                </select>
              </div>
            )}
            {form.operation &&
              [0, 1].map((index) => (
                <div key={index}>
                  <label className="crm-label" htmlFor={'report-group-' + index}>
                    Group by {index + 1} (optional)
                  </label>
                  <select
                    className="crm-input"
                    id={'report-group-' + index}
                    value={form.groupBy[index] || ''}
                    onChange={(event) =>
                      setForm((previous) => {
                        const next = [...previous.groupBy];
                        next[index] = event.target.value;
                        return { ...previous, groupBy: next.filter(Boolean) };
                      })
                    }
                  >
                    <option value="">No grouping</option>
                    {fields
                      .filter((field) => !numberTypes.includes(typeOf(field)))
                      .map((field) => (
                        <option key={field.key} value={field.key}>
                          {field.label}
                        </option>
                      ))}
                  </select>
                </div>
              ))}
          </div>
          <div className="flex justify-end gap-3">
            <Button onClick={() => setOpen(false)} disabled={saving}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={saving || !source}>
              {saving ? 'Saving…' : 'Save and run'}
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => !saving && setDeleting(null)}
        title="Delete this report?"
      >
        <p className="crm-muted mb-6">
          Delete “{deleting?.name}”. Source CRM records will remain in their modules.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="flex justify-end gap-3">
          <Button onClick={() => setDeleting(null)}>Cancel</Button>
          <Button variant="danger" onClick={remove} disabled={saving}>
            {saving ? 'Deleting…' : 'Delete report'}
          </Button>
        </div>
      </Modal>
    </div>
  );
}
