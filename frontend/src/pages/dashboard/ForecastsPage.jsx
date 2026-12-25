import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Download, RefreshCw } from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { decimalPercent } from '../../lib/decimal';
import { CRM_API, apiError } from '../../services/api';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  PageHeader,
} from '../../components/ui/Primitives';
import {
  csvText,
  downloadText,
  formatValue,
  modulePath,
  normalizePage,
  recordName,
  titleCase,
} from '../../lib/crm';
const localDate = (date) =>
  date.getFullYear() +
  '-' +
  String(date.getMonth() + 1).padStart(2, '0') +
  '-' +
  String(date.getDate()).padStart(2, '0');
export default function ForecastsPage() {
  const { modules, organization } = useWorkspace();
  const module = modules.find((item) => item.key === 'deals');
  const [rows, setRows] = useState([]);
  const [summaries, setSummaries] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [pipelines, setPipelines] = useState([]);
  const [pipelineId, setPipelineId] = useState('');
  const [currency, setCurrency] = useState(organization?.currency || 'INR');
  const [from, setFrom] = useState(() =>
    localDate(new Date(new Date().getFullYear(), Math.floor(new Date().getMonth() / 3) * 3, 1)),
  );
  const [to, setTo] = useState(() =>
    localDate(new Date(new Date().getFullYear(), Math.floor(new Date().getMonth() / 3) * 3 + 3, 0)),
  );
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    if (!module) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    try {
      const conditions = [
        ...(from
          ? [{ field: 'expectedCloseDate', operator: 'GTE', type: 'DATE', value: from }]
          : []),
        ...(to ? [{ field: 'expectedCloseDate', operator: 'LTE', type: 'DATE', value: to }] : []),
        ...(pipelineId
          ? [{ field: 'pipelineId', operator: 'EQ', type: 'NUMBER', value: Number(pipelineId) }]
          : []),
        { field: 'currency', operator: 'EQ', type: 'STRING', value: currency },
      ];
      const params = {
        page,
        size: 50,
        sort: 'expectedCloseDate,asc',
        filter: JSON.stringify({ operator: 'AND', conditions }),
      };
      const [response, pipelineResponse, forecastResponse] = await Promise.all([
        CRM_API.get(modulePath(module), { params }),
        CRM_API.get('/pipelines'),
        CRM_API.get('/forecasts', {
          params: {
            from: from || undefined,
            to: to || undefined,
            pipelineId: pipelineId || undefined,
          },
        }),
      ]);
      const records = normalizePage(response.data, page, 50);
      setRows(records.content);
      setTotalPages(records.totalPages);
      setSummaries(
        Array.isArray(forecastResponse.data)
          ? forecastResponse.data
          : forecastResponse.data.content || [],
      );
      setPipelines(
        Array.isArray(pipelineResponse.data)
          ? pipelineResponse.data
          : pipelineResponse.data.content || [],
      );
    } catch (failure) {
      setRows([]);
      setError(failure.response ? apiError(failure) : failure.message);
    } finally {
      setLoading(false);
    }
  }, [module, from, to, pipelineId, currency, page]);
  useEffect(() => {
    load();
  }, [load]);
  const deals = useMemo(
    () =>
      rows
        .filter(
          (row) =>
            (!pipelineId || String(row.pipelineId) === pipelineId) &&
            (row.currency || organization?.currency || 'INR') === currency,
        )
        .map((row) => {
          const stage = pipelines
            .find((item) => String(item.id) === String(row.pipelineId))
            ?.stages?.find((item) => item.code === row.stage);
          const probability = Math.min(
            100,
            Math.max(
              0,
              Number(
                row.probability ?? stage?.probability ?? (row.stage === 'CLOSED_WON' ? 100 : 0),
              ),
            ),
          );
          const won = stage?.won || row.stage === 'CLOSED_WON';
          const closed = stage?.closed || ['CLOSED_WON', 'CLOSED_LOST'].includes(row.stage);
          return {
            ...row,
            probability,
            weightedValue: decimalPercent(row.value || '0', probability),
            won,
            closed,
          };
        }),
    [rows, pipelineId, currency, organization?.currency, pipelines],
  );
  const selectedSummary = summaries.find((item) => item.currency === currency);
  const totals = {
    pipeline: selectedSummary?.openAmount ?? 0,
    weighted: selectedSummary?.weightedAmount ?? 0,
    won: selectedSummary?.wonAmount ?? 0,
  };
  const money = (value) => formatValue(value, { type: 'currency' }, currency);
  const currencies = Array.from(
    new Set([organization?.currency || 'INR', ...summaries.map((row) => row.currency)]),
  );
  return (
    <div className="crm-page">
      <PageHeader
        title="Forecasts"
        description="Expected close dates and saved probabilities, grouped in one currency at a time."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button
          onClick={() =>
            downloadText(
              csvText(deals, [
                { key: 'title', label: 'Deal' },
                { key: 'stage', label: 'Stage' },
                { key: 'expectedCloseDate', label: 'Closing date' },
                { key: 'value', label: 'Value' },
                { key: 'probability', label: 'Probability (%)' },
                { key: 'weightedValue', label: 'Weighted value' },
              ]),
              'forecast-' + currency + '.csv',
            )
          }
          disabled={loading || !deals.length}
        >
          <Download size={15} />
          Export displayed deals
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      <div className="crm-card crm-panel crm-toolbar mb-6">
        <label className="text-xs crm-muted">
          From
          <input
            className="crm-input mt-1"
            type="date"
            value={from}
            onChange={(event) => {
              setFrom(event.target.value);
              setPage(0);
            }}
          />
        </label>
        <label className="text-xs crm-muted">
          Through
          <input
            className="crm-input mt-1"
            type="date"
            min={from}
            value={to}
            onChange={(event) => {
              setTo(event.target.value);
              setPage(0);
            }}
          />
        </label>
        <label className="text-xs crm-muted">
          Pipeline
          <select
            className="crm-select block mt-1"
            value={pipelineId}
            onChange={(event) => {
              setPipelineId(event.target.value);
              setPage(0);
            }}
          >
            <option value="">All pipelines</option>
            {pipelines.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name}
              </option>
            ))}
          </select>
        </label>
        <label className="text-xs crm-muted">
          Currency
          <select
            className="crm-select block mt-1"
            value={currency}
            onChange={(event) => {
              setCurrency(event.target.value);
              setPage(0);
            }}
          >
            {currencies.map((value) => (
              <option key={value}>{value}</option>
            ))}
          </select>
        </label>
      </div>
      {loading ? (
        <Loading label="Calculating forecast…" />
      ) : (
        !error && (
          <>
            <div className="crm-stat-grid">
              {[
                ['Open pipeline', totals.pipeline],
                ['Weighted open pipeline', totals.weighted],
                ['Won value', totals.won],
              ].map(([label, value]) => (
                <section key={label} className="crm-card crm-panel">
                  <p className="crm-muted text-sm">{label}</p>
                  <p className="crm-stat-value">{money(value)}</p>
                </section>
              ))}
              <section className="crm-card crm-panel">
                <p className="crm-muted text-sm">Deals in period</p>
                <p className="crm-stat-value">{selectedSummary?.count ?? 0}</p>
              </section>
            </div>
            <p className="crm-muted text-xs">
              Weighted value = deal amount × probability ÷ 100. This is a calculation of saved data,
              not a prediction. Closed deals are excluded from the open pipeline totals.
            </p>
            <section className="crm-card overflow-hidden">
              {deals.length ? (
                <div className="crm-table-scroll">
                  <table className="crm-table">
                    <thead>
                      <tr>
                        <th>Deal</th>
                        <th>Stage</th>
                        <th>Closing date</th>
                        <th>Amount</th>
                        <th>Probability</th>
                        <th>Weighted amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {deals.map((row) => (
                        <tr key={row.id}>
                          <td>
                            <Link to={'/dashboard/deals/' + row.id}>{recordName(row)}</Link>
                          </td>
                          <td>
                            <Badge>{titleCase(row.stage)}</Badge>
                          </td>
                          <td>{row.expectedCloseDate || '—'}</td>
                          <td>{money(row.value)}</td>
                          <td>{row.probability}%</td>
                          <td>{money(row.weightedValue)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <EmptyState
                  title="No deals in this period"
                  description="Adjust the close dates, pipeline, or currency."
                />
              )}
              <div className="crm-pagination">
                <span className="crm-muted text-xs">
                  Page {page + 1} of {totalPages} · up to 50 deals per page
                </span>
                <div className="crm-toolbar">
                  <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
                    Previous
                  </Button>
                  <Button
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((value) => value + 1)}
                  >
                    Next
                  </Button>
                </div>
              </div>
            </section>
          </>
        )
      )}
    </div>
  );
}
