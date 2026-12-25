import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronLeft, ChevronRight, Plus, RefreshCw } from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API, apiError } from '../../services/api';
import {
  Badge,
  Button,
  ErrorMessage,
  IconButton,
  Loading,
  PageHeader,
} from '../../components/ui/Primitives';
import { modulePath, normalizePage, recordName } from '../../lib/crm';
import {
  dateInputValue,
  dateKeyInZone,
  displayDateTime,
  recordDate,
  utcDateTime,
} from '../../lib/dates';

export default function CalendarPage() {
  const { modules, organization } = useWorkspace();
  const timeZone = organization?.timeZone || 'Asia/Kolkata';
  const [month, setMonth] = useState(() => {
    const [year, month] = dateKeyInZone(new Date(), timeZone).split('-').map(Number);
    return new Date(year, month - 1, 1);
  });
  const generation = useRef(0);
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [view, setView] = useState('month');
  const load = useCallback(async () => {
    const request = ++generation.current;
    setLoading(true);
    setError('');
    const activityModules = modules.filter((module) =>
      ['tasks', 'meetings', 'calls', 'appointments'].includes(module.key),
    );
    const from = new Date(month.getFullYear(), month.getMonth(), 1);
    const to = new Date(month.getFullYear(), month.getMonth() + 1, 1);
    const outcomes = await Promise.allSettled(
      activityModules.map(async (module) => {
        const field = module.key === 'tasks' ? 'dueDate' : 'startTime';
        const filter = {
          operator: 'AND',
          conditions: [
            {
              field,
              operator: 'GTE',
              type: 'DATE',
              value:
                field === 'dueDate'
                  ? dateInputValue(from)
                  : utcDateTime(dateInputValue(from) + 'T00:00', timeZone),
            },
            {
              field,
              operator: 'LT',
              type: 'DATE',
              value:
                field === 'dueDate'
                  ? dateInputValue(to)
                  : utcDateTime(dateInputValue(to) + 'T00:00', timeZone),
            },
          ],
        };
        const result = normalizePage(
          (
            await CRM_API.get(modulePath(module), {
              params: { page: 0, size: 100, filter: JSON.stringify(filter), sort: field + ',asc' },
            })
          ).data,
        );
        const records = [...result.content];
        for (let index = 1; index < result.totalPages; index++) {
          const next = normalizePage(
            (
              await CRM_API.get(modulePath(module), {
                params: {
                  page: index,
                  size: 100,
                  filter: JSON.stringify(filter),
                  sort: field + ',asc',
                },
              })
            ).data,
          );
          records.push(...next.content);
        }
        return records.map((record) => ({
          ...record,
          module: module.key,
          eventDate: record[field] || record.startTime || record.dueDate,
        }));
      }),
    );
    if (request !== generation.current) return;
    setEvents(
      outcomes
        .flatMap((result) => (result.status === 'fulfilled' ? result.value : []))
        .filter((event) => event.eventDate),
    );
    const failed = outcomes.filter((result) => result.status === 'rejected');
    if (failed.length)
      setError(
        failed
          .map((result) => apiError(result.reason))
          .filter((message, index, list) => list.indexOf(message) === index)
          .join(' '),
      );
    setLoading(false);
  }, [modules, month, timeZone]);
  const invalidatePending = useCallback(() => {
    generation.current += 1;
  }, []);
  useEffect(() => {
    load();
    return invalidatePending;
  }, [load, invalidatePending]);
  const days = useMemo(() => {
    const result = [];
    const start = new Date(month.getFullYear(), month.getMonth(), 1);
    start.setDate(1 - start.getDay());
    for (let index = 0; index < 42; index++) {
      const date = new Date(start);
      date.setDate(start.getDate() + index);
      result.push(date);
    }
    return result;
  }, [month]);
  const sameDay = (value, date) => dateKeyInZone(value, timeZone) === dateInputValue(date);
  const [todayYear, todayMonth, todayDay] = dateKeyInZone(new Date(), timeZone)
    .split('-')
    .map(Number);
  const today = new Date(todayYear, todayMonth - 1, todayDay);
  return (
    <div className="crm-page">
      <PageHeader
        title="Calendar"
        description={
          'Activities across your workspace · ' + (organization?.timeZone || 'Asia/Kolkata')
        }
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        <Button to="/dashboard/meetings/create" variant="primary">
          <Plus size={15} />
          New meeting
        </Button>
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      <section className="crm-card overflow-hidden">
        <div className="crm-panel flex items-center justify-between flex-wrap gap-3">
          <div className="crm-toolbar">
            <IconButton
              label="Previous month"
              onClick={() =>
                setMonth((date) => new Date(date.getFullYear(), date.getMonth() - 1, 1))
              }
            >
              <ChevronLeft size={17} />
            </IconButton>
            <h2 className="text-base font-medium m-0 min-w-[160px] text-center">
              {month.toLocaleDateString(undefined, { month: 'long', year: 'numeric' })}
            </h2>
            <IconButton
              label="Next month"
              onClick={() =>
                setMonth((date) => new Date(date.getFullYear(), date.getMonth() + 1, 1))
              }
            >
              <ChevronRight size={17} />
            </IconButton>
            <Button onClick={() => setMonth(new Date(today.getFullYear(), today.getMonth(), 1))}>
              Today
            </Button>
          </div>
          <div className="crm-toolbar">
            <Button
              variant={view === 'month' ? 'primary' : 'ghost'}
              onClick={() => setView('month')}
            >
              Month
            </Button>
            <Button
              variant={view === 'agenda' ? 'primary' : 'ghost'}
              onClick={() => setView('agenda')}
            >
              Agenda
            </Button>
          </div>
        </div>
        {loading ? (
          <Loading label="Loading calendar…" />
        ) : view === 'month' ? (
          <>
            <div className="grid grid-cols-7 border-y" style={{ borderColor: 'var(--crm-border)' }}>
              {['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map((day) => (
                <div key={day} className="text-xs crm-muted text-center py-3">
                  {day}
                </div>
              ))}
            </div>
            <div className="grid grid-cols-7">
              {days.map((date) => (
                <div
                  className="min-h-[100px] sm:min-h-[130px] border-r border-b p-1.5 sm:p-2 min-w-0"
                  key={date.toISOString()}
                  style={{
                    borderColor: 'var(--crm-border)',
                    background:
                      date.getMonth() === month.getMonth()
                        ? 'var(--crm-canvas)'
                        : 'var(--crm-surface)',
                  }}
                >
                  <div className="mb-2">
                    {dateInputValue(today) === dateInputValue(date) ? (
                      <Badge accent>{date.getDate()}</Badge>
                    ) : (
                      <span className="crm-muted text-xs px-2">{date.getDate()}</span>
                    )}
                  </div>
                  <div className="space-y-1">
                    {events
                      .filter((event) => sameDay(event.eventDate, date))
                      .map((event) => (
                        <Link
                          key={event.module + '-' + event.id}
                          to={'/dashboard/' + event.module + '/' + event.id}
                          className="block truncate text-[10px] sm:text-xs rounded-md px-1.5 py-1"
                          style={{ background: 'var(--crm-nested)', color: 'var(--crm-text)' }}
                          title={recordName(event)}
                        >
                          {recordName(event)}
                        </Link>
                      ))}
                  </div>
                </div>
              ))}
            </div>
          </>
        ) : (
          <div className="crm-panel pt-0">
            {events.length ? (
              events
                .slice()
                .sort((a, b) => recordDate(a.eventDate) - recordDate(b.eventDate))
                .map((event) => (
                  <Link
                    key={event.module + '-' + event.id}
                    to={'/dashboard/' + event.module + '/' + event.id}
                    className="flex justify-between items-start gap-4 py-4 border-t text-inherit"
                    style={{ borderColor: 'var(--crm-border)' }}
                  >
                    <div>
                      <p className="font-medium mb-1">{recordName(event)}</p>
                      <p className="crm-muted text-xs mb-0">{event.module}</p>
                    </div>
                    <span className="crm-muted text-sm">
                      {displayDateTime(event.eventDate, timeZone)}
                    </span>
                  </Link>
                ))
            ) : (
              <p className="crm-muted py-8">No scheduled activities this month.</p>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
