import { Link } from 'react-router-dom';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { ArrowRight } from 'lucide-react';
import { formatValue, titleCase } from '../../lib/crm';
import { EmptyState } from '../ui/Primitives';

function monthLabel(value) {
  const match = /^(\d{4})-(\d{2})$/.exec(String(value));
  if (!match) return value;
  return new Intl.DateTimeFormat('en', { month: 'short', timeZone: 'UTC' }).format(
    new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, 1)),
  );
}

export default function HomeOverviewCharts({
  salesTrend,
  hasSalesTrend,
  dealDistribution,
  currency,
}) {
  const stages = Array.isArray(dealDistribution)
    ? dealDistribution
        .filter((point) => point && typeof point.name === 'string' && Number.isFinite(Number(point.value)))
        .map((point) => ({ name: titleCase(point.name), value: Number(point.value) }))
    : [];

  return (
    <div className="crm-overview-charts">
      <section className="crm-overview-chart" aria-label="Won revenue over time">
        <div className="crm-overview-chart-heading">
          <div>
            <h3>Won revenue</h3>
            <p>Monthly performance over the last 12 months</p>
          </div>
          <Link to="/dashboard/reports" className="crm-overview-chart-link">
            Reports <ArrowRight size={14} />
          </Link>
        </div>
        {hasSalesTrend ? (
          <div className="crm-overview-chart-canvas">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={salesTrend} margin={{ top: 8, right: 8, bottom: 0, left: 0 }}>
                <CartesianGrid stroke="var(--crm-border)" vertical={false} />
                <XAxis
                  dataKey="name"
                  axisLine={false}
                  tickLine={false}
                  tick={{ fill: 'var(--crm-muted)', fontSize: 11 }}
                  tickFormatter={monthLabel}
                  minTickGap={18}
                />
                <YAxis hide />
                <Tooltip
                  formatter={(value) =>
                    value == null
                      ? ['Unavailable', 'Won revenue']
                      : [formatValue(value, { type: 'currency' }, currency), 'Won revenue']
                  }
                  labelFormatter={monthLabel}
                  contentStyle={{
                    border: '1px solid var(--crm-border)',
                    borderRadius: 12,
                    background: 'var(--crm-surface)',
                  }}
                />
                <Area
                  type="monotone"
                  dataKey="sales"
                  name="Won revenue"
                  stroke="#10281f"
                  strokeWidth={2.5}
                  fill="#D5F2E4"
                  connectNulls={false}
                  activeDot={{ r: 4, fill: '#059669', stroke: '#10281f', strokeWidth: 1.5 }}
                />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <EmptyState
            title="Revenue trend unavailable"
            description="Won deal activity will appear here when the sales source is available."
          />
        )}
      </section>
      <section className="crm-overview-chart" aria-label="Deals by stage">
        <div className="crm-overview-chart-heading">
          <div>
            <h3>Pipeline by stage</h3>
            <p>Deals currently recorded at each stage</p>
          </div>
          <Link to="/dashboard/pipelines" className="crm-overview-chart-link">
            Pipeline <ArrowRight size={14} />
          </Link>
        </div>
        {stages.length ? (
          <div className="crm-overview-chart-canvas crm-overview-pipeline-canvas">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart
                data={stages}
                layout="vertical"
                margin={{ top: 3, right: 12, bottom: 3, left: 4 }}
              >
                <CartesianGrid stroke="var(--crm-border)" horizontal={false} />
                <XAxis type="number" hide allowDecimals={false} />
                <YAxis
                  type="category"
                  dataKey="name"
                  axisLine={false}
                  tickLine={false}
                  tick={{ fill: 'var(--crm-muted)', fontSize: 11 }}
                  width={106}
                />
                <Tooltip
                  formatter={(value) => [Number(value).toLocaleString(), 'Deals']}
                  contentStyle={{
                    border: '1px solid var(--crm-border)',
                    borderRadius: 12,
                    background: 'var(--crm-surface)',
                  }}
                />
                <Bar dataKey="value" name="Deals" fill="#059669" radius={[0, 5, 5, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <EmptyState
            title="No stage breakdown available"
            description="Deal stages will appear here when the sales source is available."
          />
        )}
      </section>
    </div>
  );
}
