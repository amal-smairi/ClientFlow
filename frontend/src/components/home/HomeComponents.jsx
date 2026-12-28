import { lazy, Suspense, useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Briefcase,
  ArrowRight,
  CalendarDays,
  ListTodo,
  Maximize2,
  Phone,
  Plus,
  RefreshCw,
  X,
} from 'lucide-react';
import { apiError, getDashboardAnalytics } from '../../services/api';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  IconButton,
  Loading,
  Modal,
} from '../ui/Primitives';
import { canWriteModule, formatValue, recordName, titleCase } from '../../lib/crm';
import { dateKeyInZone, displayDateTime } from '../../lib/dates';
import { HOME_COMPONENTS, loadPersonalRecords } from './homeModel';

const HomeOverviewCharts = lazy(() => import('./HomeOverviewCharts'));

function useHomeLoad(loader, refresh) {
  const [state, setState] = useState({ loading: true, data: null, error: '', updatedAt: null });
  const generation = useRef(0);
  const [localRefresh, setLocalRefresh] = useState(0);
  useEffect(() => {
    const request = ++generation.current;
    const controller = new AbortController();
    let active = true;
    setState((previous) => ({ ...previous, loading: true, error: '' }));
    Promise.resolve()
      .then(() => loader(controller.signal))
      .then((data) => {
        if (active && request === generation.current)
          setState({ loading: false, data, error: '', updatedAt: new Date().toISOString() });
      })
      .catch((failure) => {
        if (active && request === generation.current)
          setState({ loading: false, data: null, error: apiError(failure), updatedAt: null });
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [loader, refresh, localRefresh]);
  return { ...state, retry: () => setLocalRefresh((value) => value + 1) };
}
function ComponentHeader({ title, Icon, loading, onRefresh, onExpand, onRemove, removing }) {
  return (
    <div className="crm-panel pb-4">
      <div className="crm-toolbar justify-between">
        <h2 className="text-base font-medium m-0 flex items-center gap-2">
          {Icon && <Icon size={18} />}
          {title}
        </h2>
        <div className="flex items-center gap-1">
          <IconButton label={'Refresh ' + title} onClick={onRefresh}>
            <RefreshCw size={15} className={loading ? 'animate-spin' : ''} />
          </IconButton>
          <IconButton label={'Expand ' + title} onClick={onExpand}>
            <Maximize2 size={15} />
          </IconButton>
          {onRemove && (
            <IconButton
              label={'Remove ' + title + ' from Home'}
              disabled={removing}
              onClick={onRemove}
            >
              <X size={15} />
            </IconButton>
          )}
        </div>
      </div>
    </div>
  );
}
export function HomeOverview({ organization, refresh, onRemove, removing }) {
  const [expanded, setExpanded] = useState(false);
  const loader = useCallback(async () => {
    const data = await getDashboardAnalytics({
      currency: organization?.currency,
      timezone: organization?.timeZone,
    });
    if (!data || typeof data !== 'object' || Array.isArray(data))
      throw new Error('The company overview returned an invalid response. Refresh to retry.');
    return data;
  }, [organization?.currency, organization?.timeZone]);
  const state = useHomeLoad(loader, refresh);
  const data = state.data;
  const errors = [
    state.error,
    ...(Array.isArray(data?.errors)
      ? data.errors.map((item) => (typeof item === 'string' ? item : item.message))
      : []),
  ].filter(Boolean);
  const hasOpenDeals = data?.openDeals !== undefined && data?.openDeals !== null;
  const stats = [
    { label: 'Leads', value: data?.totalLeads, to: 'leads' },
    {
      label: 'Contacts',
      value:
        data && Object.hasOwn(data, 'totalContacts') ? data.totalContacts : data?.totalCustomers,
      to: 'contacts',
    },
    {
      label: hasOpenDeals ? 'Open deals' : 'Deals',
      value: hasOpenDeals ? data.openDeals : data?.totalDeals,
      to: 'deals',
    },
    { label: 'Revenue', value: data?.totalRevenue, to: 'reports', money: true },
  ];
  const salesTrend = Array.isArray(data?.salesTrend)
    ? data.salesTrend.map((point) => ({
        ...point,
        sales: point.sales == null ? null : Number(point.sales),
      }))
    : [];
  const hasSalesTrend = salesTrend.some((point) => Number.isFinite(point.sales));
  const body = (
    <>
      <div className="crm-overview-context">
        <span>Company-wide activity visible to your role</span>
        <span className="crm-overview-currency">
          Reporting currency <strong>{data?.currency || organization?.currency || 'INR'}</strong>
        </span>
      </div>
      {errors.length > 0 && (
        <div className="crm-overview-errors">
          <ErrorMessage retry={state.retry}>
            {[...new Set(errors.map((item) => (typeof item === 'string' ? item : item.message)))].join(
              ' ',
            )}
          </ErrorMessage>
        </div>
      )}
      {state.loading ? (
        <Loading label="Refreshing company overview…" />
      ) : (
        <>
          <div className="crm-stat-grid crm-overview-metrics">
            {stats.map((metric) => (
              <Link
                key={metric.label}
                to={'/dashboard/' + metric.to}
                className="crm-overview-metric"
                aria-label={`View ${metric.label.toLowerCase()}`}
              >
                <span className="crm-overview-metric-label">{metric.label}</span>
                <span className="crm-stat-value">
                  {metric.value == null
                    ? '—'
                    : metric.money
                      ? formatValue(
                          metric.value,
                          { type: 'currency' },
                          data?.currency || organization?.currency,
                        )
                      : Number(metric.value).toLocaleString()}
                </span>
                <span className="crm-overview-metric-link">
                  View {metric.label.toLowerCase()}
                  <ArrowRight size={13} />
                </span>
              </Link>
            ))}
          </div>
          <Suspense
            fallback={
              <div className="crm-overview-charts" role="status">
                <div className="crm-overview-chart crm-overview-chart-loading">Loading revenue trend…</div>
                <div className="crm-overview-chart crm-overview-chart-loading">Loading pipeline…</div>
              </div>
            }
          >
            <HomeOverviewCharts
              salesTrend={salesTrend}
              hasSalesTrend={hasSalesTrend}
              dealDistribution={data?.dealDistribution}
              currency={data?.currency || organization?.currency || 'INR'}
            />
          </Suspense>
        </>
      )}
      {state.updatedAt && (
        <p className="crm-muted text-xs px-6 pb-5 mb-0">
          Updated {displayDateTime(state.updatedAt, organization?.timeZone)}
        </p>
      )}
    </>
  );
  return (
    <section
      className="crm-card overflow-hidden xl:col-span-2"
      aria-label="Company overview component"
    >
      <ComponentHeader
        title="Company overview"
        loading={state.loading}
        onRefresh={state.retry}
        onExpand={() => setExpanded(true)}
        onRemove={onRemove}
        removing={removing}
      />
      {body}
      <Modal
        open={expanded}
        onClose={() => setExpanded(false)}
        title="Expanded company overview"
        wide
      >
        {body}
      </Modal>
    </section>
  );
}
const icons = { tasks: ListTodo, meetings: CalendarDays, calls: Phone, deals: Briefcase };
export function HomeRecordComponent({
  type,
  module,
  user,
  organization,
  refresh,
  onRemove,
  removing,
}) {
  const definition = HOME_COMPONENTS.find((component) => component.id === type);
  const [expanded, setExpanded] = useState(false);
  const [page, setPage] = useState(0);
  const size = expanded ? 20 : 5;
  const loader = useCallback(
    (signal) =>
      loadPersonalRecords({
        type,
        module,
        userId: user?.id,
        timeZone: organization?.timeZone || 'Asia/Kolkata',
        page,
        size,
        signal,
      }),
    [type, module, user?.id, organization?.timeZone, page, size],
  );
  const state = useHomeLoad(loader, refresh);
  const dateField =
    type === 'deals' ? 'expectedCloseDate' : type === 'tasks' ? 'dueDate' : 'startTime';
  const dateVisible = module?.fields?.some((field) => field.key === dateField);
  const canCreate = module && canWriteModule(user, module);
  const closeExpanded = () => {
    setExpanded(false);
    setPage(0);
  };
  const rows = (limit) =>
    state.loading ? (
      <Loading label={'Loading ' + definition.title.toLowerCase() + '…'} />
    ) : state.error ? (
      <div className="px-6 pb-5">
        <ErrorMessage retry={state.retry}>{state.error}</ErrorMessage>
      </div>
    ) : state.data?.content.length ? (
      <ul className="px-6 pb-3">
        {state.data.content.slice(0, limit).map((record) => {
          const overdue =
            type === 'tasks' &&
            record.dueDate &&
            String(record.dueDate).slice(0, 10) < dateKeyInZone(new Date(), organization?.timeZone);
          return (
            <li
              key={record.id}
              className="py-4 border-t"
              style={{ borderColor: 'var(--crm-border)' }}
            >
              <Link
                className="flex items-start justify-between gap-4 text-inherit"
                to={'/dashboard/' + type + '/' + record.id}
              >
                <div className="min-w-0">
                  <p className="font-medium text-sm mb-1 break-words">{recordName(record)}</p>
                  <p className="crm-muted text-xs mb-0">
                    {dateVisible
                      ? record[dateField]
                        ? displayDateTime(record[dateField], organization?.timeZone)
                        : 'No ' +
                          (type === 'deals'
                            ? 'close date'
                            : type === 'tasks'
                              ? 'due date'
                              : 'scheduled time')
                      : 'Date is restricted by your field access'}
                  </p>
                  {overdue && (
                    <span
                      className="text-xs font-medium"
                      style={{ color: 'var(--crm-accent-text)' }}
                    >
                      Overdue
                    </span>
                  )}
                </div>
                <div className="flex flex-col items-end gap-2">
                  {(record.status || record.stage) && (
                    <Badge>{titleCase(record.status || record.stage)}</Badge>
                  )}
                  {type === 'deals' && record.value != null && (
                    <span className="text-sm">
                      {formatValue(
                        record.value,
                        { type: 'currency' },
                        record.currency || organization?.currency,
                      )}
                    </span>
                  )}
                </div>
              </Link>
            </li>
          );
        })}
      </ul>
    ) : (
      <EmptyState
        title={
          type === 'tasks'
            ? 'No open tasks assigned to you'
            : 'No upcoming ' + type + ' assigned to you'
        }
        description={
          type === 'deals'
            ? 'Only open pipeline stages and upcoming close dates are included.'
            : type === 'tasks'
              ? 'Completed and cancelled tasks are excluded.'
              : 'Past, completed, and cancelled activities are excluded.'
        }
      />
    );
  const actions = (
    <div className="crm-toolbar justify-between px-6 pb-5">
      {canCreate && (
        <Button to={'/dashboard/' + type + '/create'}>
          <Plus size={14} />
          Create {definition.singular}
        </Button>
      )}
      {module && (
        <Button to={'/dashboard/' + type} variant="ghost">
          Open {module.label || titleCase(type)} module
        </Button>
      )}
    </div>
  );
  return (
    <section className="crm-card overflow-hidden" aria-label={definition.title + ' component'}>
      <ComponentHeader
        title={definition.title}
        Icon={icons[type]}
        loading={state.loading}
        onRefresh={state.retry}
        onExpand={() => {
          setPage(0);
          setExpanded(true);
        }}
        onRemove={onRemove}
        removing={removing}
      />
      <p className="crm-muted text-xs px-6 mb-3">
        Assigned to you ·{' '}
        {type === 'tasks'
          ? 'unfinished work'
          : type === 'deals'
            ? 'open stages, upcoming close dates'
            : 'upcoming scheduled activities'}
      </p>
      {rows(5)}
      {actions}
      {state.updatedAt && (
        <p className="crm-muted text-xs px-6 pb-4 mb-0">
          Updated {displayDateTime(state.updatedAt, organization?.timeZone)}
        </p>
      )}
      <Modal open={expanded} onClose={closeExpanded} title={definition.title} wide>
        <p className="crm-muted text-sm">
          These results are filtered to your owner ID and current access. Opening the module uses
          its normal module view.
        </p>
        {rows(size)}
        {actions}
        {state.data && !state.error && (
          <div className="crm-pagination">
            <span className="crm-muted text-xs">
              {state.data.totalElements} matching records · Page {page + 1} of{' '}
              {state.data.totalPages}
            </span>
            <div className="crm-toolbar">
              <Button
                disabled={state.loading || page === 0}
                onClick={() => setPage((value) => value - 1)}
              >
                Previous
              </Button>
              <Button
                disabled={state.loading || page + 1 >= state.data.totalPages}
                onClick={() => setPage((value) => value + 1)}
              >
                Next
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </section>
  );
}
