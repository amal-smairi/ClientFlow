import { useCallback, useEffect, useRef, useState } from 'react';
import { CalendarClock, Download, Play, Plus, RefreshCw } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { downloadText, normalizePage, titleCase } from '../../lib/crm';
import { displayDateTime } from '../../lib/dates';
const api = '/analytics';
const activeStates = ['PENDING', 'RUNNING', 'RETRY_PENDING'];
const weekdayNames = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];
export default function ReportSchedulesPage() {
  const { organization } = useWorkspace();
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({});
  const [reports, setReports] = useState({ content: [], totalPages: 1 });
  const [reportPage, setReportPage] = useState(0);
  const [selected, setSelected] = useState(null);
  const [runPage, setRunPage] = useState(0);
  const [runs, setRuns] = useState({ content: [], totalElements: 0, totalPages: 1 });
  const [runLoading, setRunLoading] = useState(false);
  const [runError, setRunError] = useState('');
  const [detail, setDetail] = useState(null);
  const [deleting, setDeleting] = useState(null);
  const operationKeys = useRef(new Map());
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setResult(
        normalizePage(
          (await CRM_API.get(api + '/report-schedules', { params: { page, size: 20 } })).data,
          page,
          20,
        ),
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [page]);
  useEffect(() => {
    load();
  }, [load]);
  useEffect(() => {
    if (!editing) return;
    let active = true;
    CRM_API.get(api + '/reports', { params: { page: reportPage, size: 100 } })
      .then((response) => {
        if (active) setReports(normalizePage(response.data, reportPage, 100));
      })
      .catch((failure) => {
        if (active) setError(apiError(failure));
      });
    return () => {
      active = false;
    };
  }, [editing, reportPage]);
  const loadRuns = useCallback(async () => {
    if (!selected) return;
    setRunLoading(true);
    setRunError('');
    try {
      setRuns(
        normalizePage(
          (
            await CRM_API.get(api + '/report-schedules/' + selected.id + '/runs', {
              params: { page: runPage, size: 20 },
            })
          ).data,
          runPage,
          20,
        ),
      );
    } catch (failure) {
      setRunError(apiError(failure));
    } finally {
      setRunLoading(false);
    }
  }, [selected, runPage]);
  useEffect(() => {
    loadRuns();
  }, [loadRuns]);
  const hasActiveRuns = runs.content.some((run) => activeStates.includes(run.status));
  useEffect(() => {
    if (!selected || !hasActiveRuns) return;
    const timer = setInterval(loadRuns, 3500);
    return () => clearInterval(timer);
  }, [selected, hasActiveRuns, loadRuns]);
  useEffect(() => {
    if (!detail || !activeStates.includes(detail.status)) return;
    let active = true;
    const timer = setInterval(async () => {
      try {
        const response = await CRM_API.get(api + '/scheduled-report-runs/' + detail.id);
        if (active) setDetail(response.data);
      } catch (failure) {
        if (active) setRunError(apiError(failure));
      }
    }, 3500);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [detail]);
  const open = (item) => {
    setEditing(item || {});
    setReportPage(0);
    setError('');
    setForm({
      name: item?.name || '',
      reportId: item?.reportId || '',
      frequency: item?.frequency || 'DAILY',
      time: item?.time?.slice(0, 5) || '09:00',
      timezone:
        item?.timezone ||
        organization?.timeZone ||
        Intl.DateTimeFormat().resolvedOptions().timeZone,
      dayOfWeek: item?.dayOfWeek || 1,
      enabled: item?.enabled ?? true,
    });
  };
  const save = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    const body = {
      ...form,
      reportId: Number(form.reportId),
      dayOfWeek: form.frequency === 'WEEKLY' ? Number(form.dayOfWeek) : null,
    };
    try {
      if (editing.id)
        await CRM_API.put(api + '/report-schedules/' + editing.id, {
          ...body,
          rowVersion: editing.rowVersion,
        });
      else await CRM_API.post(api + '/report-schedules', body);
      setEditing(null);
      await load();
      setNotice('Report schedule saved. CSV files are generated here; no email is sent.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const runNow = async (schedule) => {
    setBusy(true);
    setError('');
    setRunError('');
    let key = operationKeys.current.get(schedule.id);
    if (!key) {
      key = crypto.randomUUID();
      operationKeys.current.set(schedule.id, key);
    }
    try {
      const response = await CRM_API.post(
        api + '/report-schedules/' + schedule.id + '/runs',
        {},
        { headers: { 'Idempotency-Key': key } },
      );
      operationKeys.current.delete(schedule.id);
      setSelected(schedule);
      setRunPage(0);
      setDetail(response.data);
      setNotice('Export queued. Its receipt will show the actual completion status.');
      if (selected?.id === schedule.id && runPage === 0) await loadRuns();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const viewRun = async (run) => {
    setRunError('');
    try {
      setDetail((await CRM_API.get(api + '/scheduled-report-runs/' + run.id)).data);
    } catch (failure) {
      setRunError(apiError(failure));
    }
  };
  const mutateRun = async (action) => {
    setBusy(true);
    setRunError('');
    try {
      setDetail(
        (await CRM_API.post(api + '/scheduled-report-runs/' + detail.id + '/' + action)).data,
      );
      await loadRuns();
    } catch (failure) {
      setRunError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const download = async (run) => {
    setBusy(true);
    setRunError('');
    try {
      const response = await CRM_API.get(api + '/scheduled-report-runs/' + run.id + '/download', {
        responseType: 'blob',
      });
      downloadText(response.data, 'report-export-' + run.id + '.csv');
    } catch (failure) {
      setRunError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const remove = async () => {
    setBusy(true);
    setError('');
    try {
      await CRM_API.delete(api + '/report-schedules/' + deleting.id);
      if (selected?.id === deleting.id) setSelected(null);
      setDeleting(null);
      await load();
      setNotice(
        'Schedule cancelled. Future and unfinished runs were cancelled; completed history is retained.',
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="Scheduled report exports"
        description="Generate saved reports as durable CSV jobs on a daily or weekly schedule."
      >
        <Button to="/dashboard/reports">Saved reports</Button>
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button variant="primary" onClick={() => open()}>
          <Plus size={15} />
          Create schedule
        </Button>
      </PageHeader>
      <ErrorMessage retry={!editing ? load : undefined}>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <section className="crm-card overflow-hidden">
        {loading ? (
          <Loading label="Loading report schedules…" />
        ) : result.content.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Schedule</th>
                  <th>Frequency</th>
                  <th>Next run</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {result.content.map((schedule) => (
                  <tr key={schedule.id}>
                    <td>
                      <button
                        type="button"
                        className="font-medium text-left underline"
                        onClick={() => {
                          setSelected(schedule);
                          setRunPage(0);
                        }}
                      >
                        {schedule.name}
                      </button>
                      <p className="crm-muted text-xs m-0 mt-1">
                        Saved report #{schedule.reportId}
                      </p>
                    </td>
                    <td>
                      {titleCase(schedule.frequency)}
                      {schedule.frequency === 'WEEKLY'
                        ? ' · ' + weekdayNames[schedule.dayOfWeek - 1]
                        : ''}
                      <p className="crm-muted text-xs m-0">
                        {schedule.time?.slice(0, 5)} · {schedule.timezone}
                      </p>
                    </td>
                    <td>
                      {schedule.enabled && !schedule.cancelled
                        ? displayDateTime(schedule.nextRunAt, schedule.timezone)
                        : 'Not scheduled'}
                    </td>
                    <td>
                      <Badge>
                        {schedule.cancelled ? 'Cancelled' : schedule.enabled ? 'Enabled' : 'Paused'}
                      </Badge>
                    </td>
                    <td>
                      <div className="crm-toolbar">
                        <Button onClick={() => open(schedule)} disabled={schedule.cancelled}>
                          Edit
                        </Button>
                        <Button
                          onClick={() => runNow(schedule)}
                          disabled={busy || schedule.cancelled}
                        >
                          <Play size={14} />
                          Run now
                        </Button>
                        <Button
                          variant="ghost"
                          onClick={() => setDeleting(schedule)}
                          disabled={schedule.cancelled}
                        >
                          Cancel schedule
                        </Button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          !error && (
            <EmptyState
              title="Make a saved report recurring"
              description="Create a schedule, or run one manually. Files remain available in the run history."
            />
          )
        )}
        <div className="crm-pagination">
          <span className="crm-muted text-xs">
            {result.totalElements} schedules · Page {page + 1} of {result.totalPages}
          </span>
          <div className="crm-toolbar">
            <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
              Previous
            </Button>
            <Button
              disabled={page + 1 >= result.totalPages}
              onClick={() => setPage((value) => value + 1)}
            >
              Next
            </Button>
          </div>
        </div>
      </section>
      {selected && (
        <section className="crm-card overflow-hidden">
          <div className="crm-panel crm-toolbar justify-between">
            <div>
              <h2 className="font-medium text-base mb-1">{selected.name}: run history</h2>
              <p className="crm-muted text-xs m-0">
                Each run checks the original creator’s current administrator access and
                report/source permissions.
              </p>
            </div>
            <Button onClick={loadRuns}>Refresh runs</Button>
          </div>
          <ErrorMessage retry={loadRuns}>{runError}</ErrorMessage>
          {runLoading && !runs.content.length ? (
            <Loading label="Loading export receipts…" />
          ) : runs.content.length ? (
            <div className="crm-table-scroll">
              <table className="crm-table">
                <thead>
                  <tr>
                    <th>Requested for</th>
                    <th>Status</th>
                    <th>Attempts</th>
                    <th>Rows</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {runs.content.map((run) => (
                    <tr key={run.id}>
                      <td>{displayDateTime(run.scheduledFor, selected.timezone)}</td>
                      <td>
                        <Badge>{titleCase(run.status)}</Badge>
                        {run.error && (
                          <p className="crm-muted text-xs max-w-xs whitespace-normal">
                            {run.error}
                          </p>
                        )}
                      </td>
                      <td>{run.attempts}</td>
                      <td>{run.rowCount ?? '—'}</td>
                      <td>
                        <div className="crm-toolbar">
                          <Button onClick={() => viewRun(run)}>View receipt</Button>
                          {run.downloadAvailable && (
                            <Button disabled={busy} onClick={() => download(run)}>
                              <Download size={14} />
                              Download CSV
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            !runError && (
              <EmptyState
                title="No export runs yet"
                description="The next scheduled run or a manual run will appear here."
              />
            )
          )}
          <div className="crm-pagination">
            <span className="crm-muted text-xs">
              Page {runPage + 1} of {runs.totalPages}
            </span>
            <div className="crm-toolbar">
              <Button disabled={runPage === 0} onClick={() => setRunPage((value) => value - 1)}>
                Previous runs
              </Button>
              <Button
                disabled={runPage + 1 >= runs.totalPages}
                onClick={() => setRunPage((value) => value + 1)}
              >
                Next runs
              </Button>
            </div>
          </div>
        </section>
      )}
      <Modal
        open={Boolean(editing)}
        onClose={() => !busy && setEditing(null)}
        title={editing?.id ? 'Edit report schedule' : 'Create report schedule'}
      >
        <form className="space-y-5" onSubmit={save}>
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label className="crm-label" htmlFor="schedule-name">
              Schedule name *
            </label>
            <input
              id="schedule-name"
              className="crm-input"
              required
              maxLength={160}
              value={form.name || ''}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, name: event.target.value }))
              }
            />
          </div>
          <div>
            <label className="crm-label" htmlFor="schedule-report">
              Saved report *
            </label>
            <select
              id="schedule-report"
              className="crm-select w-full"
              required
              value={form.reportId || ''}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, reportId: event.target.value }))
              }
            >
              <option value="">Select a saved report</option>
              {form.reportId &&
                !reports.content.some((report) => String(report.id) === String(form.reportId)) && (
                  <option value={form.reportId}>Current saved report #{form.reportId}</option>
                )}
              {reports.content.map((report) => (
                <option key={report.id} value={report.id}>
                  {report.name}
                </option>
              ))}
            </select>
            <div className="crm-toolbar mt-3">
              <Button
                disabled={reportPage === 0}
                onClick={() => setReportPage((value) => value - 1)}
              >
                Previous reports
              </Button>
              <span className="crm-muted text-xs">
                Page {reportPage + 1} of {reports.totalPages}
              </span>
              <Button
                disabled={reportPage + 1 >= reports.totalPages}
                onClick={() => setReportPage((value) => value + 1)}
              >
                Next reports
              </Button>
            </div>
          </div>
          <div className="crm-form-grid">
            <div>
              <label className="crm-label" htmlFor="schedule-frequency">
                Frequency
              </label>
              <select
                id="schedule-frequency"
                className="crm-select w-full"
                value={form.frequency || 'DAILY'}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, frequency: event.target.value }))
                }
              >
                <option value="DAILY">Daily</option>
                <option value="WEEKLY">Weekly</option>
              </select>
            </div>
            {form.frequency === 'WEEKLY' && (
              <div>
                <label className="crm-label" htmlFor="schedule-weekday">
                  Day of week
                </label>
                <select
                  id="schedule-weekday"
                  className="crm-select w-full"
                  value={form.dayOfWeek || 1}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, dayOfWeek: event.target.value }))
                  }
                >
                  {weekdayNames.map((day, index) => (
                    <option key={day} value={index + 1}>
                      {day}
                    </option>
                  ))}
                </select>
              </div>
            )}
            <div>
              <label className="crm-label" htmlFor="schedule-time">
                Local time *
              </label>
              <input
                id="schedule-time"
                type="time"
                className="crm-input"
                required
                value={form.time || ''}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, time: event.target.value }))
                }
              />
            </div>
            <div>
              <label className="crm-label" htmlFor="schedule-zone">
                Time zone *
              </label>
              <input
                id="schedule-zone"
                className="crm-input"
                required
                value={form.timezone || ''}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, timezone: event.target.value }))
                }
              />
            </div>
          </div>
          <label className="flex gap-3 items-center text-sm">
            <input
              type="checkbox"
              checked={Boolean(form.enabled)}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, enabled: event.target.checked }))
              }
            />
            Enable future scheduled runs
          </label>
          <p className="crm-muted text-xs">
            Dates use this schedule’s time zone. Exports are limited to 5,000 rows and 5 MB. This
            schedule creates downloadable files and does not send email.
          </p>
          <div className="crm-toolbar justify-end">
            <Button onClick={() => setEditing(null)} disabled={busy}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={busy}>
              Save schedule
            </Button>
          </div>
        </form>
      </Modal>
      <Modal open={Boolean(detail)} onClose={() => setDetail(null)} title="Export run receipt">
        <ErrorMessage>{runError}</ErrorMessage>
        {detail && (
          <div className="space-y-4">
            <div className="crm-toolbar">
              <CalendarClock size={20} />
              <Badge>{titleCase(detail.status)}</Badge>
            </div>
            <dl className="space-y-3 text-sm">
              {[
                ['Run ID', detail.id],
                [
                  'Scheduled for',
                  displayDateTime(
                    detail.scheduledFor,
                    selected?.timezone || organization?.timeZone,
                  ),
                ],
                [
                  'Available at',
                  displayDateTime(detail.availableAt, selected?.timezone || organization?.timeZone),
                ],
                ['Attempts', detail.attempts],
                ['Export rows', detail.rowCount],
                ['Source records', detail.sourceRecordCount],
                ['File size', detail.byteCount == null ? null : detail.byteCount + ' bytes'],
                ['SHA-256', detail.sha256],
              ].map(([label, value]) => (
                <div key={label}>
                  <dt className="crm-muted text-xs mb-1">{label}</dt>
                  <dd className="m-0 break-all">{value ?? 'Not available'}</dd>
                </div>
              ))}
            </dl>
            {detail.error && (
              <div className="crm-notice">
                {detail.errorCode ? detail.errorCode + ': ' : ''}
                {detail.error}
              </div>
            )}
            <div className="crm-toolbar">
              {detail.downloadAvailable && (
                <Button variant="primary" disabled={busy} onClick={() => download(detail)}>
                  Download CSV
                </Button>
              )}
              {['FAILED', 'BLOCKED'].includes(detail.status) && (
                <Button disabled={busy} onClick={() => mutateRun('retry')}>
                  Retry failed export
                </Button>
              )}
              {activeStates.includes(detail.status) && (
                <Button disabled={busy} onClick={() => mutateRun('cancel')}>
                  Cancel export
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => !busy && setDeleting(null)}
        title="Cancel report schedule"
      >
        <ErrorMessage>{error}</ErrorMessage>
        <p className="crm-muted">
          Cancel {deleting?.name}? Future and unfinished runs will be cancelled. Completed export
          history is retained.
        </p>
        <div className="crm-toolbar justify-end">
          <Button onClick={() => setDeleting(null)} disabled={busy}>
            Keep schedule
          </Button>
          <Button variant="danger" onClick={remove} disabled={busy}>
            Cancel schedule
          </Button>
        </div>
      </Modal>
    </div>
  );
}
