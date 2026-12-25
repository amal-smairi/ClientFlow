import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  CheckCircle2,
  Plus,
  RefreshCw,
  Phone,
  CalendarDays,
  ListTodo,
  Filter,
  SlidersHorizontal,
  Layers,
  Copy,
  Pencil,
  Trash2,
} from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { CRM_API, apiError } from '../../services/api';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import {
  WorkqueueFilterDialog,
  WorkqueueSettingsDialog,
  WorkqueueQueueEditor,
  WorkqueueJobDialog,
} from '../../components/WorkqueueDialogs';
import { canWriteModule, formatValue, modulePath, titleCase } from '../../lib/crm';
import { dateKeyInZone, displayDateTime } from '../../lib/dates';
import {
  ACTIVITY_KEYS,
  RECORD_QUEUE_KEYS,
  QUEUE_PREFIX,
  WORKQUEUE_PERIODS as periodLabels,
  suggestedWorkqueues,
  canReadQueue,
  completionStatus,
  defaultQueueColumns,
  isOpenActivity,
  ownerConstraint,
  parseQueuePage,
  queueFilter,
  savedQueueConfiguration,
  visibleRecordName,
  withoutOwnerConstraint,
} from '../../lib/workqueue';

const tabs = [
  ['tasks', 'Tasks', ListTodo],
  ['meetings', 'Meetings', CalendarDays],
  ['calls', 'Calls', Phone],
];
const emptyPage = { content: [], totalElements: 0, totalPages: 1 };
const numberParam = (value, fallback, maximum = 100000) =>
  /^\d+$/.test(value || '') && Number(value) <= maximum ? Number(value) : fallback;
const queueName = (view) =>
  view.name.startsWith(QUEUE_PREFIX) ? view.name.slice(QUEUE_PREFIX.length) : view.name;

export default function WorkqueuePage() {
  const { modules, user, organization, loading: workspaceLoading } = useWorkspace();
  const timeZone = organization?.timeZone || 'Asia/Kolkata';
  const [params, setParams] = useSearchParams();
  const readable = useMemo(
    () => modules.filter((item) => canReadQueue(user, item)),
    [modules, user],
  );
  const activityModules = useMemo(
    () => readable.filter((item) => ACTIVITY_KEYS.includes(item.key)),
    [readable],
  );
  const queueModules = useMemo(
    () => readable.filter((item) => [...ACTIVITY_KEYS, ...RECORD_QUEUE_KEYS].includes(item.key)),
    [readable],
  );
  const type = params.get('type') || activityModules[0]?.key || queueModules[0]?.key || 'tasks';
  const queue = params.get('queue') || (ACTIVITY_KEYS.includes(type) ? 'activity' : 'records');
  const isJobs = queue === 'blueprint';
  const isSaved = /^\d+$/.test(queue);
  const isActivity = ACTIVITY_KEYS.includes(type) && (queue === 'activity' || isSaved);
  const period = Object.hasOwn(periodLabels, params.get('period')) ? params.get('period') : 'today';
  const specificDate = params.get('date') || '';
  const page = numberParam(params.get('page'), 0);
  const module = readable.find((item) => item.key === type);
  const scope = String(user?.companyId || '') + '/' + String(user?.id || '');
  const accessSignature = JSON.stringify([user?.permissions, user?.roles, user?.fieldPermissions]);
  const [refresh, setRefresh] = useState(0);
  const [viewState, setViewState] = useState({ scope: '', loading: true, rows: {}, errors: {} });
  const [counts, setCounts] = useState({});
  const [jobCount, setJobCount] = useState({ loading: true });
  const [result, setResult] = useState(emptyPage);
  const [loading, setLoading] = useState(true);
  const [loadedIdentity, setLoadedIdentity] = useState('');
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');
  const [access, setAccess] = useState({});
  const [selected, setSelected] = useState([]);
  const [busy, setBusy] = useState(false);
  const [filterOpen, setFilterOpen] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [editor, setEditor] = useState(null);
  const [managerOpen, setManagerOpen] = useState(false);
  const [suggestionsOpen, setSuggestionsOpen] = useState(false);
  const [deleting, setDeleting] = useState(null);
  const [deleteBusy, setDeleteBusy] = useState(false);
  const [jobId, setJobId] = useState(null);
  const [links, setLinks] = useState('');
  const generation = useRef(0);
  const mounted = useRef(true);
  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
      generation.current += 1;
    };
  }, []);

  const viewsReady = viewState.scope === scope;
  const viewsLoading = !viewsReady || viewState.loading;
  const views = viewsReady ? viewState.rows : {};
  const allViews = queueModules.flatMap((item) =>
    (views[item.key] || []).map((view) => ({ ...view, module: item.key })),
  );
  const saved = isSaved ? (views[type] || []).find((view) => String(view.id) === queue) : null;
  const savedPending = isSaved && viewsLoading;
  const savedLoadError = isSaved ? viewState.errors[type] || '' : '';
  let configuration = {};
  let configurationError = '';
  try {
    configuration = savedQueueConfiguration(saved);
  } catch (failure) {
    configurationError = failure.message;
  }
  let filter = null;
  try {
    const raw = params.has('filter')
      ? params.get('filter')
        ? JSON.parse(params.get('filter'))
        : null
      : configuration.filter || null;
    filter = module ? withoutOwnerConstraint(raw, module, user?.id) : raw;
  } catch (failure) {
    configurationError =
      failure instanceof SyntaxError
        ? 'This queue link has an invalid filter. Clear its filters or customize the queue.'
        : failure.message;
  }
  const filterEncoded = JSON.stringify(filter);
  const search = params.has('search') ? params.get('search') : configuration.search || '';
  const sort =
    params.get('sort') ||
    configuration.sort ||
    (isActivity ? (type === 'tasks' ? 'dueDate' : 'startTime') + ',asc' : 'createdAt,desc');
  const size = numberParam(params.get('size'), Number(configuration.size) || 30, 100) || 30;
  const compact = params.has('compact')
    ? params.get('compact') === '1'
    : Boolean(configuration.compact);
  const wrap = params.has('wrap') ? params.get('wrap') === '1' : Boolean(configuration.wrap);
  const availableFields =
    module?.fields?.filter((field) => !['json', 'lineItems'].includes(field.type)) || [];
  const requestedColumns = params.has('columns')
    ? params.get('columns').split(',')
    : configuration.columns || (module ? defaultQueueColumns(module) : []);
  const columns = requestedColumns.filter(
    (key) => key === 'id' || availableFields.some((field) => field.key === key),
  );
  const displayColumns = columns.length ? columns : module ? defaultQueueColumns(module) : [];
  const columnsEncoded = JSON.stringify(displayColumns);
  const [searchDraft, setSearchDraft] = useState(search);
  useEffect(() => {
    setSearchDraft(search);
  }, [search]);
  const identity = [
    scope,
    queue,
    type,
    period,
    specificDate,
    page,
    size,
    sort,
    search,
    filterEncoded,
    configurationError,
    accessSignature,
  ].join('|');
  const currentIdentity = useRef(identity);
  currentIdentity.current = identity;
  const currentResult = loadedIdentity === identity ? result : emptyPage;
  const displayLoading = loading || loadedIdentity !== identity;
  const targetStatus = module && isActivity ? completionStatus(module, user) : null;
  const jobAvailable = readable.some((item) =>
    [
      'leads',
      'contacts',
      'accounts',
      'deals',
      'campaigns',
      'cases',
      'tasks',
      'meetings',
      'calls',
    ].includes(item.key),
  );

  const updateQuery = useCallback(
    (changes) => {
      setSelected([]);
      setActionError('');
      setNotice('');
      setParams((previous) => {
        const next = new URLSearchParams(previous);
        for (const [key, value] of Object.entries(changes)) {
          if (value === null) next.delete(key);
          else next.set(key, String(value));
        }
        return next;
      });
    },
    [setParams],
  );
  const choose = (nextQueue, nextType = type) => {
    setFilterOpen(false);
    setSettingsOpen(false);
    updateQuery({
      queue: nextQueue,
      type: nextType,
      page: 0,
      filter: null,
      search: null,
      sort: null,
      columns: null,
      size: null,
      compact: null,
      wrap: null,
    });
  };
  const reload = () => {
    generation.current += 1;
    setActionError('');
    setRefresh((value) => value + 1);
  };

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setViewState((previous) => ({
      scope,
      loading: true,
      rows: previous.scope === scope ? previous.rows : {},
      errors: {},
    }));
    Promise.allSettled(
      queueModules.map(async (item) => {
        const response = await CRM_API.get('/platform/views/' + item.key, {
          signal: controller.signal,
        });
        if (!Array.isArray(response.data))
          throw new Error('Saved queues returned an invalid response.');
        return {
          key: item.key,
          rows: response.data.filter(
            (view) => typeof view.name === 'string' && view.name.startsWith(QUEUE_PREFIX),
          ),
        };
      }),
    ).then((responses) => {
      if (!active) return;
      const rows = {},
        errors = {};
      responses.forEach((response, index) => {
        const key = queueModules[index].key;
        if (response.status === 'fulfilled') rows[key] = response.value.rows;
        else {
          rows[key] = [];
          errors[key] = apiError(response.reason);
        }
      });
      setViewState({ scope, loading: false, rows, errors });
    });
    return () => {
      active = false;
      controller.abort();
    };
  }, [queueModules, scope, refresh]);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setCounts(Object.fromEntries(activityModules.map((item) => [item.key, { loading: true }])));
    activityModules.forEach(async (item) => {
      try {
        const conditions = queueFilter(item, user?.id, {
          activity: true,
          period,
          timeZone,
          date: specificDate,
        });
        const data = parseQueuePage(
          (
            await CRM_API.get(modulePath(item), {
              signal: controller.signal,
              params: { page: 0, size: 1, filter: JSON.stringify(conditions) },
            })
          ).data,
        );
        if (active)
          setCounts((previous) => ({ ...previous, [item.key]: { total: data.totalElements } }));
      } catch (failure) {
        if (active)
          setCounts((previous) => ({ ...previous, [item.key]: { error: apiError(failure) } }));
      }
    });
    return () => {
      active = false;
      controller.abort();
    };
  }, [activityModules, user?.id, period, specificDate, timeZone, refresh]);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setJobCount({ loading: true });
    if (!jobAvailable) {
      setJobCount({ error: 'Blueprint jobs require permission to read a source module.' });
      return () => controller.abort();
    }
    CRM_API.get('/workflows/instances', {
      signal: controller.signal,
      params: { kind: 'BLUEPRINT', mine: true, active: true, page: 0, size: 1 },
    })
      .then(({ data }) => {
        const page = parseQueuePage(data);
        if (active) setJobCount({ total: page.totalElements });
      })
      .catch((failure) => {
        if (active) setJobCount({ error: apiError(failure) });
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [jobAvailable, scope, accessSignature, refresh]);

  useEffect(() => {
    const request = ++generation.current;
    const controller = new AbortController();
    setResult(emptyPage);
    setSelected([]);
    setAccess({});
    setError('');
    setLoading(true);
    const current = () =>
      mounted.current && request === generation.current && identity === currentIdentity.current;
    if (workspaceLoading || savedPending)
      return () => {
        controller.abort();
        generation.current += 1;
      };
    const load = async () => {
      try {
        if (configurationError) throw new Error(configurationError);
        if (
          !isJobs &&
          (!module ||
            (isActivity && !ACTIVITY_KEYS.includes(type)) ||
            (!isActivity && !RECORD_QUEUE_KEYS.includes(type)))
        )
          throw new Error('This queue is unavailable under your current module permissions.');
        if (isSaved && !saved)
          throw new Error(
            savedLoadError ||
              'This saved queue is unavailable. It may have been removed or belongs to another user.',
          );
        if (!isActivity && !isJobs && queue !== 'records' && !isSaved)
          throw new Error('Choose an available Workqueue.');
        if (isJobs && !jobAvailable)
          throw new Error('You do not have permission to view Blueprint jobs.');
        const requestParams = isJobs
          ? { kind: 'BLUEPRINT', mine: true, active: true, page, size }
          : {
              page,
              size,
              search: search || undefined,
              sort,
              filter: JSON.stringify(
                queueFilter(module, user?.id, {
                  activity: isActivity,
                  period,
                  date: specificDate,
                  timeZone,
                  filter: JSON.parse(filterEncoded),
                }),
              ),
            };
        const data = parseQueuePage(
          (
            await CRM_API.get(isJobs ? '/workflows/instances' : modulePath(module), {
              signal: controller.signal,
              params: requestParams,
            })
          ).data,
        );
        if (!isJobs) {
          const owner = ownerConstraint(module, user?.id).field;
          if (data.content.some((row) => String(row[owner]) !== String(user?.id)))
            throw new Error(
              'The service returned records outside your personal queue. Refresh to retry.',
            );
        }
        if (isActivity && data.content.some((row) => !isOpenActivity(row)))
          throw new Error(
            'The service returned closed activities in an open queue. Refresh to retry.',
          );
        if (!current()) return;
        if (page >= data.totalPages && page > 0) {
          updateQuery({ page: data.totalPages - 1 });
          return;
        }
        setResult(data);
        setLoadedIdentity(identity);
        setLoading(false);
        if (targetStatus && data.content.length) {
          await Promise.all(
            data.content.map(async (row) => {
              try {
                const rights = (
                  await CRM_API.get(
                    modulePath(module) + '/' + encodeURIComponent(row.id) + '/access',
                    { signal: controller.signal },
                  )
                ).data;
                if (current())
                  setAccess((previous) => ({ ...previous, [row.id]: rights?.canWrite === true }));
              } catch {
                if (current()) setAccess((previous) => ({ ...previous, [row.id]: 'error' }));
              }
            }),
          );
        }
      } catch (failure) {
        if (current()) {
          setError(apiError(failure));
          setLoadedIdentity(identity);
          setLoading(false);
        }
      }
    };
    load();
    return () => {
      controller.abort();
      generation.current += 1;
    };
  }, [
    module,
    user?.id,
    scope,
    queue,
    type,
    period,
    specificDate,
    page,
    size,
    sort,
    search,
    filterEncoded,
    configurationError,
    isActivity,
    isJobs,
    isSaved,
    saved,
    savedPending,
    savedLoadError,
    workspaceLoading,
    jobAvailable,
    timeZone,
    targetStatus,
    refresh,
    updateQuery,
    identity,
  ]);

  const complete = async (rows) => {
    const actionIdentity = identity;
    const sourceModule = module;
    const status = targetStatus;
    if (!status || !rows.length || rows.some((row) => access[row.id] !== true)) return;
    setBusy(true);
    setActionError('');
    setNotice('');
    const outcomes = await Promise.allSettled(
      rows.map(async (row) => {
        const rights = (
          await CRM_API.get(modulePath(sourceModule) + '/' + encodeURIComponent(row.id) + '/access')
        ).data;
        if (rights?.canWrite !== true)
          throw new Error('Your current permissions do not allow completing this activity.');
        const payload = { status };
        if (row.rowVersion !== undefined) payload.rowVersion = row.rowVersion;
        else if (row.version !== undefined) payload.version = row.version;
        await CRM_API.put(modulePath(sourceModule) + '/' + encodeURIComponent(row.id), payload);
      }),
    );
    if (!mounted.current) return;
    setBusy(false);
    setRefresh((value) => value + 1);
    if (actionIdentity !== currentIdentity.current) return;
    const successful = outcomes.filter((outcome) => outcome.status === 'fulfilled').length;
    const failures = outcomes.filter((outcome) => outcome.status === 'rejected');
    if (successful)
      setNotice(
        successful + (successful === 1 ? ' activity completed.' : ' activities completed.'),
      );
    if (failures.length)
      setActionError(failures.length + ' could not be completed. ' + apiError(failures[0].reason));
  };

  const editorFor = (view = null, source = module, suggested = null, suggestedName = null) => {
    const target =
      queueModules.find((item) => item.key === (view?.module || source?.key)) || queueModules[0];
    if (!target) return;
    let config = {};
    try {
      config = savedQueueConfiguration(view);
    } catch {
      /* Explicit save can rebuild invalid private configuration. */
    }
    const editingCurrent = view && String(view.id) === queue && target.key === type;
    if (editingCurrent)
      config = { search, sort, columns: JSON.parse(columnsEncoded), size, compact, wrap, filter };
    let condition = suggested;
    try {
      if (!suggested && config.filter)
        condition = withoutOwnerConstraint(config.filter, target, user.id);
    } catch {
      condition = null;
    }
    setEditor({
      id: view?.id,
      module: target.key,
      name: view ? queueName(view) : suggestedName || 'My ' + target.label.toLowerCase(),
      filter: condition,
      search: view
        ? config.search || ''
        : source?.key === type && target.key === type
          ? search
          : '',
      sort: view
        ? config.sort || 'createdAt,desc'
        : source?.key === type && target.key === type
          ? sort
          : 'createdAt,desc',
      columns: view
        ? config.columns || defaultQueueColumns(target)
        : source?.key === type && target.key === type
          ? JSON.parse(columnsEncoded)
          : defaultQueueColumns(target),
      size: view ? config.size || 30 : size,
      compact: view ? Boolean(config.compact) : compact,
      wrap: view ? Boolean(config.wrap) : wrap,
    });
    setManagerOpen(false);
    setSuggestionsOpen(false);
  };
  const saveQueue = async (draft) => {
    const target = queueModules.find((item) => item.key === draft.module);
    if (!target) throw new Error('This queue module is no longer available.');
    const body = {
      name: QUEUE_PREFIX + draft.name,
      configuration: {
        search: draft.search || '',
        sort: draft.sort || 'createdAt,desc',
        columns: draft.columns,
        size: draft.size || 30,
        compact: Boolean(draft.compact),
        wrap: Boolean(draft.wrap),
        filter: queueFilter(target, user.id, {
          activity: ACTIVITY_KEYS.includes(target.key),
          period: 'all',
          filter: draft.filter,
          timeZone,
        }),
      },
    };
    const response = draft.id
      ? await CRM_API.put('/platform/views/' + target.key + '/' + draft.id, body)
      : await CRM_API.post('/platform/views/' + target.key, body);
    if (!response.data?.id)
      throw new Error('The saved queue could not be confirmed. Refresh before retrying.');
    setEditor(null);
    setViewState((previous) => ({
      ...previous,
      rows: {
        ...previous.rows,
        [target.key]: [
          ...(previous.rows[target.key] || []).filter((view) => view.id !== response.data.id),
          response.data,
        ],
      },
    }));
    choose(String(response.data.id), target.key);
    setNotice('Queue saved.');
    setRefresh((value) => value + 1);
  };
  const deleteQueue = async () => {
    setDeleteBusy(true);
    setActionError('');
    try {
      await CRM_API.delete('/platform/views/' + deleting.module + '/' + deleting.id);
      setViewState((previous) => ({
        ...previous,
        rows: {
          ...previous.rows,
          [deleting.module]: (previous.rows[deleting.module] || []).filter(
            (view) => view.id !== deleting.id,
          ),
        },
      }));
      if (String(deleting.id) === queue && deleting.module === type)
        choose(ACTIVITY_KEYS.includes(type) ? 'activity' : 'records', type);
      setDeleting(null);
      setNotice('Queue removed.');
      setRefresh((value) => value + 1);
    } catch (failure) {
      setActionError(apiError(failure));
    } finally {
      setDeleteBusy(false);
    }
  };
  const suggestions = suggestedWorkqueues(queueModules, timeZone);
  const copySelected = async () => {
    const text = currentResult.content
      .filter((row) => selected.includes(row.id))
      .map((row) => window.location.origin + '/dashboard/' + type + '/' + row.id)
      .join('\n');
    try {
      if (!navigator.clipboard?.writeText) {
        setLinks(text);
        return;
      }
      await navigator.clipboard.writeText(text);
      setNotice('Selected record links copied.');
    } catch {
      setLinks(text);
    }
  };
  const renderCell = (row, key) => {
    const field = availableFields.find((item) => item.key === key) || { key, label: 'ID' };
    const value = row[key];
    if (value === null || value === undefined || value === '') return '—';
    const targetKey =
      ['customerId', 'contactId'].includes(key) || field.type === 'contact'
        ? 'contacts'
        : key === 'leadId'
          ? 'leads'
          : field.type === 'account' || key === 'accountId'
            ? 'accounts'
            : null;
    const target = targetKey && readable.find((item) => item.key === targetKey);
    if (target)
      return (
        <Link to={'/dashboard/' + target.key + '/' + value}>
          {target.label.replace(/s$/, '')} #{value}
        </Link>
      );
    if (['status', 'stage'].includes(key)) return <Badge>{titleCase(value)}</Badge>;
    if (field.type === 'user' && String(value) === String(user?.id))
      return user.fullName || user.name || 'You';
    return formatValue(value, { ...field, timeZone }, organization?.currency || 'INR');
  };
  const currentTitle = isJobs
    ? 'My Blueprint jobs'
    : saved
      ? queueName(saved)
      : (isActivity ? '' : 'My ') + (module?.label || titleCase(type));
  const selectedRows = currentResult.content.filter((row) => selected.includes(row.id));
  const showCreate = !isJobs && module && canWriteModule(user, module);
  const countText = (state) =>
    state?.loading
      ? '…'
      : state?.error
        ? 'Unavailable'
        : typeof state?.total === 'number'
          ? state.total
          : '…';

  return (
    <div className="crm-page">
      <PageHeader
        title="Workqueue"
        description="Your open activities, Blueprint jobs and personal record queues."
      >
        <Button onClick={reload}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        {queueModules.length > 0 && (
          <>
            <Button onClick={() => setManagerOpen(true)}>
              <SlidersHorizontal size={15} />
              Customize queues
            </Button>
            <Button variant="primary" onClick={() => editorFor()}>
              <Plus size={15} />
              Add queue
            </Button>
          </>
        )}
      </PageHeader>
      <ErrorMessage>{actionError}</ErrorMessage>
      {notice && (
        <p className="crm-panel text-sm" role="status">
          {notice}
        </p>
      )}
      <div className="grid lg:grid-cols-[240px_minmax(0,1fr)] gap-5">
        <aside className="crm-card crm-panel h-fit space-y-5" aria-label="Workqueue navigation">
          <section>
            <h2 className="font-medium text-sm mb-3">My open activities</h2>
            <label className="sr-only" htmlFor="workqueue-period">
              Workqueue period
            </label>
            <select
              id="workqueue-period"
              className="crm-input mb-3"
              value={period}
              onChange={(event) =>
                updateQuery({
                  period: event.target.value,
                  ...(event.target.value === 'specific'
                    ? { date: specificDate || dateKeyInZone(new Date(), timeZone) }
                    : {}),
                  page: 0,
                })
              }
            >
              {Object.entries(periodLabels).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
            {period === 'specific' && (
              <label className="block text-xs mb-3">
                Specific date
                <input
                  className="crm-input mt-2"
                  type="date"
                  aria-label="Workqueue specific date"
                  value={specificDate}
                  onChange={(event) => updateQuery({ date: event.target.value, page: 0 })}
                />
              </label>
            )}
            {['thisWeek', 'nextWeek'].includes(period) && (
              <p className="crm-muted text-xs mb-3">Weeks run Monday–Sunday.</p>
            )}

            <div className="space-y-1">
              {tabs
                .filter(([key]) => activityModules.some((item) => item.key === key))
                .map(([key, label, Icon]) => (
                  <div key={key}>
                    <button
                      type="button"
                      className={
                        'crm-nav-link w-full justify-between' +
                        (queue === 'activity' && type === key ? ' crm-nav-active' : '')
                      }
                      aria-current={queue === 'activity' && type === key ? 'page' : undefined}
                      onClick={() => choose('activity', key)}
                    >
                      <span className="flex gap-2 items-center">
                        <Icon size={16} />
                        {label}
                      </span>
                      <span
                        className="text-xs"
                        aria-label={label + ' count'}
                        title={counts[key]?.error || ''}
                      >
                        {countText(counts[key])}
                      </span>
                    </button>
                    {counts[key]?.error && (
                      <p className="text-xs crm-muted px-3" role="status">
                        {label}: {counts[key].error}
                      </p>
                    )}
                  </div>
                ))}
              {!activityModules.length && (
                <p className="crm-muted text-xs">
                  No activity modules are available under your permissions.
                </p>
              )}
            </div>
          </section>
          <section className="border-t pt-4" style={{ borderColor: 'var(--crm-border)' }}>
            <h2 className="font-medium text-sm mb-2">My jobs</h2>
            {jobAvailable ? (
              <>
                <button
                  className={
                    'crm-nav-link w-full justify-between' + (isJobs ? ' crm-nav-active' : '')
                  }
                  type="button"
                  aria-current={isJobs ? 'page' : undefined}
                  onClick={() => choose('blueprint')}
                >
                  <span className="flex gap-2 items-center">
                    <Layers size={16} />
                    Blueprint
                  </span>
                  <span
                    className="text-xs"
                    aria-label="Blueprint count"
                    title={jobCount.error || ''}
                  >
                    {countText(jobCount)}
                  </span>
                </button>
                {jobCount.error && (
                  <p className="text-xs crm-muted px-3" role="status">
                    Blueprint: {jobCount.error}
                  </p>
                )}
              </>
            ) : (
              <p className="crm-muted text-xs">No Blueprint source modules are available.</p>
            )}
          </section>
          <section className="border-t pt-4" style={{ borderColor: 'var(--crm-border)' }}>
            <h2 className="font-medium text-sm mb-2">My Workqueue</h2>
            {queueModules
              .filter(
                (item) =>
                  RECORD_QUEUE_KEYS.includes(item.key) || (views[item.key] || []).length > 0,
              )
              .map((item) => (
                <div key={item.key}>
                  <button
                    type="button"
                    className={
                      'crm-nav-link w-full' +
                      (queue === (ACTIVITY_KEYS.includes(item.key) ? 'activity' : 'records') &&
                      type === item.key
                        ? ' crm-nav-active'
                        : '')
                    }
                    aria-current={
                      queue === (ACTIVITY_KEYS.includes(item.key) ? 'activity' : 'records') &&
                      type === item.key
                        ? 'page'
                        : undefined
                    }
                    onClick={() =>
                      choose(ACTIVITY_KEYS.includes(item.key) ? 'activity' : 'records', item.key)
                    }
                  >
                    {item.label}
                  </button>
                  {(views[item.key] || []).map((view) => (
                    <button
                      type="button"
                      className={
                        'crm-nav-link w-full pl-6 text-sm' +
                        (isSaved && queue === String(view.id) && type === item.key
                          ? ' crm-nav-active'
                          : '')
                      }
                      key={view.id}
                      aria-current={
                        isSaved && queue === String(view.id) && type === item.key
                          ? 'page'
                          : undefined
                      }
                      onClick={() => choose(String(view.id), item.key)}
                    >
                      {queueName(view)}
                    </button>
                  ))}
                  {viewState.errors[item.key] && (
                    <p className="text-xs crm-muted px-3" role="status">
                      {item.label} saved queues unavailable: {viewState.errors[item.key]}
                    </p>
                  )}
                </div>
              ))}
            {viewsLoading && queueModules.length > 0 && (
              <p className="crm-muted text-xs" role="status">
                Loading saved queues…
              </p>
            )}
            {queueModules.length > 0 && (
              <Button className="mt-3 w-full" onClick={() => setSuggestionsOpen(true)}>
                <Plus size={14} />
                Suggested queues
              </Button>
            )}
          </section>
        </aside>
        <section className="crm-card overflow-hidden min-w-0" aria-label="Selected workqueue">
          <div className="crm-panel space-y-4">
            <div className="flex items-start justify-between gap-3 flex-wrap">
              <div>
                <h2 className="font-medium text-lg mb-1">{currentTitle}</h2>
                <p className="crm-muted text-xs">
                  {isActivity
                    ? periodLabels[period] + ' · Assigned to you'
                    : isJobs
                      ? 'Active Blueprint instances you started'
                      : type === 'campaigns'
                        ? 'Campaigns created by you'
                        : 'Records assigned to you'}
                </p>
              </div>
              <div className="crm-toolbar">
                {!isJobs && module && (
                  <>
                    <Button onClick={() => setFilterOpen(true)}>
                      <Filter size={14} />
                      Filter{filter && <Badge>Active</Badge>}
                    </Button>
                    <Button onClick={() => setSettingsOpen(true)}>
                      <SlidersHorizontal size={14} />
                      View settings
                    </Button>
                  </>
                )}
                {saved && (
                  <Button onClick={() => editorFor({ ...saved, module: type }, module)}>
                    <Pencil size={14} />
                    Customize queue
                  </Button>
                )}
                {showCreate && (
                  <Button to={'/dashboard/' + type + '/create'}>
                    <Plus size={14} />
                    Create{' '}
                    {isActivity
                      ? type === 'tasks'
                        ? 'task'
                        : type === 'calls'
                          ? 'call'
                          : 'meeting'
                      : 'record'}
                  </Button>
                )}
              </div>
            </div>
            {!isJobs && module && (
              <form
                className="flex gap-2 flex-wrap"
                onSubmit={(event) => {
                  event.preventDefault();
                  updateQuery({ search: searchDraft.trim(), page: 0 });
                }}
              >
                <input
                  className="crm-input flex-1 min-w-[150px]"
                  aria-label="Search this queue"
                  value={searchDraft}
                  onChange={(event) => setSearchDraft(event.target.value)}
                  placeholder="Search this queue"
                />
                <Button type="submit">Search</Button>
                <select
                  className="crm-input max-w-[230px]"
                  aria-label="Sort queue"
                  value={sort}
                  onChange={(event) => updateQuery({ sort: event.target.value, page: 0 })}
                >
                  <option value="createdAt,desc">Newest first</option>
                  <option value="createdAt,asc">Oldest first</option>
                  {availableFields.flatMap((field) => [
                    <option key={field.key + '-asc'} value={field.key + ',asc'}>
                      {field.label} ↑
                    </option>,
                    <option key={field.key + '-desc'} value={field.key + ',desc'}>
                      {field.label} ↓
                    </option>,
                  ])}
                </select>
                {(filter || search) && (
                  <Button
                    variant="ghost"
                    onClick={() => updateQuery({ filter: '', search: '', page: 0 })}
                  >
                    Clear filters
                  </Button>
                )}
              </form>
            )}
            {selected.length > 0 && (
              <div className="crm-toolbar text-sm">
                <span>{selected.length} selected</span>
                {targetStatus && (
                  <Button
                    disabled={busy || selectedRows.some((row) => access[row.id] !== true)}
                    onClick={() => complete(selectedRows)}
                  >
                    <CheckCircle2 size={14} />
                    Complete selected
                  </Button>
                )}
                {!isJobs && (
                  <Button onClick={copySelected}>
                    <Copy size={14} />
                    Copy selected links
                  </Button>
                )}
                <Button variant="ghost" onClick={() => setSelected([])}>
                  Clear selection
                </Button>
              </div>
            )}
            <ErrorMessage retry={reload}>{error}</ErrorMessage>
            {Object.values(access).some((value) => value === 'error') && (
              <ErrorMessage retry={reload}>
                Some activity edit permissions could not be checked. Refresh before completing those
                activities.
              </ErrorMessage>
            )}
          </div>
          {displayLoading ? (
            <Loading label="Loading queue…" />
          ) : !error && !currentResult.content.length ? (
            <EmptyState
              title="Nothing waiting here"
              description={
                isActivity
                  ? 'No open activities match this period and your filters.'
                  : isJobs
                    ? 'No active Blueprint instances you started match this queue.'
                    : 'No records match your personal queue.'
              }
            />
          ) : (
            !error && (
              <div className="crm-table-scroll">
                <table
                  className={'crm-table' + (compact ? ' crm-table-compact' : '')}
                  style={wrap ? { whiteSpace: 'normal', overflowWrap: 'anywhere' } : undefined}
                >
                  <thead>
                    <tr>
                      {!isJobs && (
                        <th>
                          <input
                            type="checkbox"
                            aria-label="Select all rows on this page"
                            checked={
                              Boolean(currentResult.content.length) &&
                              selected.length === currentResult.content.length
                            }
                            ref={(element) => {
                              if (element)
                                element.indeterminate =
                                  selected.length > 0 &&
                                  selected.length < currentResult.content.length;
                            }}
                            onChange={(event) =>
                              setSelected(
                                event.target.checked
                                  ? currentResult.content.map((row) => row.id)
                                  : [],
                              )
                            }
                          />
                        </th>
                      )}
                      <th>{isJobs ? 'Blueprint job' : 'Record'}</th>
                      {isJobs ? (
                        <>
                          <th>Source record</th>
                          <th>State</th>
                          <th>Status</th>
                          <th>Updated</th>
                        </>
                      ) : (
                        displayColumns.map((key) => (
                          <th key={key}>
                            {availableFields.find((field) => field.key === key)?.label || 'ID'}
                          </th>
                        ))
                      )}
                      <th>
                        <span className="sr-only">Actions</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {currentResult.content.map((row) => {
                      const source =
                        isJobs &&
                        readable.find(
                          (item) => item.key === (row.module === 'tickets' ? 'cases' : row.module),
                        );
                      return (
                        <tr
                          key={row.id}
                          className={selected.includes(row.id) ? 'crm-table-row-selected' : undefined}
                        >
                          {!isJobs && (
                            <td>
                              <input
                                type="checkbox"
                                aria-label={'Select ' + visibleRecordName(row, module)}
                                checked={selected.includes(row.id)}
                                onChange={(event) =>
                                  setSelected((previous) =>
                                    event.target.checked
                                      ? [...previous, row.id]
                                      : previous.filter((id) => id !== row.id),
                                  )
                                }
                              />
                            </td>
                          )}
                          <td>
                            {isJobs ? (
                              <button
                                type="button"
                                className="crm-link"
                                onClick={() => setJobId(row.id)}
                              >
                                Blueprint #{row.id}
                              </button>
                            ) : (
                              <Link to={'/dashboard/' + type + '/' + row.id}>
                                {visibleRecordName(row, module)}
                              </Link>
                            )}
                          </td>
                          {isJobs ? (
                            <>
                              <td>
                                {source ? (
                                  <Link to={'/dashboard/' + source.key + '/' + row.recordId}>
                                    {source.label} #{row.recordId}
                                  </Link>
                                ) : (
                                  'Restricted source'
                                )}
                              </td>
                              <td>{row.state}</td>
                              <td>
                                <Badge>{titleCase(row.status)}</Badge>
                              </td>
                              <td>{displayDateTime(row.updatedAt, timeZone)}</td>
                            </>
                          ) : (
                            displayColumns.map((key) => (
                              <td
                                key={key}
                                style={
                                  wrap
                                    ? { whiteSpace: 'normal', overflowWrap: 'anywhere' }
                                    : undefined
                                }
                              >
                                {renderCell(row, key)}
                              </td>
                            ))
                          )}
                          <td>
                            {isJobs ? (
                              <Button variant="ghost" onClick={() => setJobId(row.id)}>
                                View job
                              </Button>
                            ) : (
                              targetStatus &&
                              (access[row.id] === true ? (
                                <Button
                                  variant="ghost"
                                  disabled={busy}
                                  onClick={() => complete([row])}
                                >
                                  <CheckCircle2 size={15} />
                                  Complete
                                </Button>
                              ) : (
                                <span className="crm-muted text-xs">
                                  {access[row.id] === undefined
                                    ? 'Checking access…'
                                    : access[row.id] === 'error'
                                      ? 'Access unavailable'
                                      : 'Read only'}
                                </span>
                              ))
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )
          )}
          <div className="crm-pagination">
            <span className="crm-muted text-xs">
              {displayLoading
                ? 'Loading…'
                : error
                  ? 'Count unavailable'
                  : currentResult.totalElements +
                    (currentResult.totalElements === 1 ? ' record' : ' records') +
                    ' · Page ' +
                    (page + 1) +
                    ' of ' +
                    currentResult.totalPages}
            </span>
            <div className="crm-toolbar">
              <Button
                disabled={displayLoading || Boolean(error) || page === 0}
                onClick={() => updateQuery({ page: page - 1 })}
              >
                Previous
              </Button>
              <Button
                disabled={displayLoading || Boolean(error) || page + 1 >= currentResult.totalPages}
                onClick={() => updateQuery({ page: page + 1 })}
              >
                Next
              </Button>
            </div>
          </div>
        </section>
      </div>
      {module && (
        <>
          <WorkqueueFilterDialog
            open={filterOpen}
            onClose={() => setFilterOpen(false)}
            module={module}
            initial={filter}
            timeZone={timeZone}
            onApply={(value) =>
              updateQuery({ filter: value ? JSON.stringify(value) : '', page: 0 })
            }
          />
          <WorkqueueSettingsDialog
            open={settingsOpen}
            onClose={() => setSettingsOpen(false)}
            module={module}
            initial={{ columns: displayColumns, size, compact, wrap }}
            onApply={(value) =>
              updateQuery({
                columns: value.columns.join(','),
                size: value.size,
                compact: value.compact ? '1' : '0',
                wrap: value.wrap ? '1' : '0',
                page: 0,
              })
            }
          />
        </>
      )}
      {editor && (
        <WorkqueueQueueEditor
          key={String(editor.id || 'new') + editor.module}
          initial={editor}
          modules={queueModules}
          timeZone={timeZone}
          onClose={() => setEditor(null)}
          onSave={saveQueue}
        />
      )}
      <Modal open={managerOpen} onClose={() => setManagerOpen(false)} title="Customize your queues">
        <div className="space-y-4">
          {allViews.length ? (
            allViews.map((view) => (
              <div
                className="flex gap-3 items-center justify-between"
                key={view.module + '/' + view.id}
              >
                <div className="text-sm">
                  <strong>{queueName(view)}</strong>
                  <span className="block crm-muted text-xs">
                    {queueModules.find((item) => item.key === view.module)?.label}
                  </span>
                </div>
                <div className="crm-toolbar">
                  <Button aria-label={'Edit ' + queueName(view)} onClick={() => editorFor(view)}>
                    <Pencil size={14} />
                    Edit
                  </Button>
                  <Button
                    aria-label={'Remove ' + queueName(view)}
                    variant="danger"
                    onClick={() => {
                      setManagerOpen(false);
                      setDeleting(view);
                      setActionError('');
                    }}
                  >
                    <Trash2 size={14} />
                    Remove
                  </Button>
                </div>
              </div>
            ))
          ) : (
            <p className="crm-muted text-sm">You have no saved queues yet.</p>
          )}
          <Button onClick={() => editorFor()}>
            <Plus size={14} />
            Add queue
          </Button>
        </div>
      </Modal>
      <Modal
        open={suggestionsOpen}
        onClose={() => setSuggestionsOpen(false)}
        title="Suggested queues"
      >
        <div className="space-y-4">
          <p className="crm-muted text-sm">
            Calendar weeks run Monday–Sunday. Each queue uses your current record permissions.
          </p>
          {suggestions.map((item) => (
            <div className="flex gap-3 items-center justify-between" key={item.key}>
              <div className="text-sm">
                <strong>{item.label}</strong>
                <p className="crm-muted text-xs">{item.pending || item.description}</p>
              </div>
              {item.pending ? (
                <Badge>Pending</Badge>
              ) : (
                <Button
                  onClick={() =>
                    editorFor(
                      null,
                      queueModules.find((module) => module.key === item.module),
                      item.filter,
                      item.name || item.label,
                    )
                  }
                >
                  Add {item.label}
                </Button>
              )}
            </div>
          ))}
        </div>
      </Modal>
      <Modal
        open={Boolean(deleting)}
        onClose={() => {
          if (!deleteBusy) setDeleting(null);
        }}
        title="Remove saved queue"
      >
        <p className="text-sm mb-4">
          Remove {deleting && queueName(deleting)} from your Workqueue? The CRM records remain
          available.
        </p>
        <ErrorMessage>{actionError}</ErrorMessage>
        <div className="crm-toolbar justify-end">
          <Button disabled={deleteBusy} onClick={() => setDeleting(null)}>
            Cancel
          </Button>
          <Button variant="danger" disabled={deleteBusy} onClick={deleteQueue}>
            {deleteBusy ? 'Removing…' : 'Remove queue'}
          </Button>
        </div>
      </Modal>
      {jobId && (
        <WorkqueueJobDialog
          id={jobId}
          onClose={() => setJobId(null)}
          modules={readable}
          timeZone={timeZone}
        />
      )}
      <Modal open={Boolean(links)} onClose={() => setLinks('')} title="Selected record links">
        <p className="crm-muted text-sm mb-3">
          Copy these links to keep your selected records together.
        </p>
        <textarea
          className="crm-input w-full min-h-[160px]"
          aria-label="Selected record links"
          value={links}
          readOnly
          onFocus={(event) => event.target.select()}
        />
        <div className="crm-toolbar justify-end mt-4">
          <Button onClick={() => setLinks('')}>Close</Button>
        </div>
      </Modal>
    </div>
  );
}
