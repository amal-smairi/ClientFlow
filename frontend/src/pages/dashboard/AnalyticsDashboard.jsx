import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Legend,
} from 'recharts';
import { RefreshCw, ArrowRight } from 'lucide-react';
import { getDashboardAnalytics, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  PageHeader,
} from '../../components/ui/Primitives';
import { formatValue, titleCase } from '../../lib/crm';
const colors = ['#d3a38c', '#7c8880', '#b6afa4', '#81758a', '#b09b74', '#626671'];
export default function AnalyticsDashboard() {
  const { organization } = useWorkspace();
  const [metrics, setMetrics] = useState(null);
  const [currency, setCurrency] = useState(organization?.currency || 'INR');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setMetrics(await getDashboardAnalytics({ currency }));
    } catch (failure) {
      setMetrics(null);
      setError(apiError(failure, 'Analytics could not be loaded.'));
    } finally {
      setLoading(false);
    }
  }, [currency]);
  useEffect(() => {
    load();
  }, [load]);
  const sourceErrors = Array.isArray(metrics?.errors)
    ? metrics.errors.map((item) =>
        typeof item === 'string'
          ? item
          : (item.module ? titleCase(item.module) + ': ' : '') +
            (item.message || 'Source unavailable.'),
      )
    : [];
  const stats = [
    ['Leads', metrics?.totalLeads, 'leads'],
    ['Contacts', metrics?.totalContacts ?? metrics?.totalCustomers, 'contacts'],
    ['Deals', metrics?.totalDeals, 'deals'],
    ['Won revenue', metrics?.totalRevenue, 'forecasts', 'currency'],
    ['Open cases', metrics?.openTickets, 'cases'],
    ['Activities', metrics?.totalActivities, 'workqueue'],
  ];
  const distribution = Array.isArray(metrics?.dealDistribution) ? metrics.dealDistribution : [];
  const trend = Array.isArray(metrics?.salesTrend) ? metrics.salesTrend : [];
  return (
    <div className="crm-page">
      <PageHeader
        title="Analytics"
        description={
          'An overview of the records your role can access · ' +
          (metrics?.currency || organization?.currency || 'INR')
        }
      >
        <label>
          <span className="sr-only">Analytics currency</span>
          <select
            className="crm-select"
            value={currency}
            onChange={(event) => setCurrency(event.target.value)}
          >
            {Array.from(
              new Set([
                organization?.currency || 'INR',
                currency,
                ...Object.keys(metrics?.revenueByCurrency || {}),
              ]),
            ).map((value) => (
              <option key={value}>{value}</option>
            ))}
          </select>
        </label>
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button to="/dashboard/reports" variant="primary">
          Build a report
          <ArrowRight size={15} />
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {sourceErrors.length > 0 && (
        <ErrorMessage retry={load}>{sourceErrors.join(' ')}</ErrorMessage>
      )}
      {loading ? (
        <Loading label="Loading analytics…" />
      ) : (
        metrics && (
          <>
            <div className="crm-stat-grid">
              {stats.map(([label, value, path, type]) => (
                <Link key={label} to={'/dashboard/' + path} className="crm-card crm-panel">
                  <p className="crm-muted text-sm">{label}</p>
                  <p className="crm-stat-value">
                    {value === undefined || value === null
                      ? '—'
                      : type === 'currency'
                        ? formatValue(value, { type }, metrics.currency || organization?.currency)
                        : Number(value).toLocaleString()}
                  </p>
                  <span className="crm-muted text-xs">View {label.toLowerCase()}</span>
                </Link>
              ))}
            </div>
            <div className="crm-two-columns">
              <section className="crm-card crm-panel">
                <h2 className="font-medium text-base mb-2">Won sales over time</h2>
                <p className="crm-muted text-xs mb-5">
                  {metrics.dateRange?.from && metrics.dateRange?.to
                    ? metrics.dateRange.from + ' – ' + metrics.dateRange.to
                    : 'Recorded sales by month'}{' '}
                  ·{' '}
                  {metrics.timeZone || metrics.timezone || organization?.timeZone || 'Asia/Kolkata'}
                </p>
                {trend.length ? (
                  <div className="h-72">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={trend}>
                        <CartesianGrid stroke="var(--crm-border)" vertical={false} />
                        <XAxis dataKey="name" tick={{ fill: 'var(--crm-muted)', fontSize: 11 }} />
                        <YAxis tick={{ fill: 'var(--crm-muted)', fontSize: 11 }} />
                        <Tooltip
                          formatter={(value) =>
                            formatValue(
                              value,
                              { type: 'currency' },
                              metrics.currency || organization?.currency,
                            )
                          }
                        />
                        <Bar
                          dataKey="sales"
                          name="Won value"
                          fill="#d3a38c"
                          radius={[6, 6, 0, 0]}
                        />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                ) : (
                  <EmptyState
                    title="No sales trend available"
                    description="Recorded wins will appear when the sales source is available."
                  />
                )}
              </section>
              <section className="crm-card crm-panel">
                <h2 className="font-medium text-base mb-2">Deals by stage</h2>
                <p className="crm-muted text-xs mb-5">
                  Select a stage below to view the deal list.
                </p>
                {distribution.length ? (
                  <>
                    <div className="h-64">
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={distribution}
                            dataKey="value"
                            nameKey="name"
                            innerRadius={55}
                            outerRadius={85}
                            paddingAngle={2}
                          >
                            {distribution.map((entry, index) => (
                              <Cell key={entry.name} fill={colors[index % colors.length]} />
                            ))}
                          </Pie>
                          <Tooltip />
                          <Legend formatter={titleCase} />
                        </PieChart>
                      </ResponsiveContainer>
                    </div>
                    <div className="crm-toolbar mt-3">
                      {distribution.map((entry) => (
                        <Button
                          key={entry.name}
                          to={'/dashboard/deals?stage=' + encodeURIComponent(entry.name)}
                        >
                          {titleCase(entry.name)} · {entry.value}
                        </Button>
                      ))}
                    </div>
                  </>
                ) : (
                  <EmptyState
                    title="No stage breakdown available"
                    description="Add deals or check the sales connection."
                  />
                )}
              </section>
            </div>
            <section className="crm-card crm-panel">
              <h2 className="font-serif text-2xl mb-3">Explore the question behind the number.</h2>
              <p className="crm-muted mb-5">
                Choose the fields, conditions, grouping, and calculation in a saved report. Results
                reconcile with the current records available to your user.
              </p>
              <Button to="/dashboard/reports">
                Open reports
                <ArrowRight size={15} />
              </Button>
            </section>
          </>
        )
      )}
    </div>
  );
}
