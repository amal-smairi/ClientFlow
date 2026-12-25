import { dateKeyInZone } from '../../lib/dates';
import { modulePath, normalizePage } from '../../lib/crm';
import { CRM_API } from '../../services/api';

export const HOME_COMPONENTS = [
  {
    id: 'overview',
    title: 'Company overview',
    description: 'Permitted company totals and revenue in your base currency.',
  },
  {
    id: 'tasks',
    title: 'My open tasks',
    description: 'Your unfinished tasks, including overdue work.',
    singular: 'task',
  },
  {
    id: 'meetings',
    title: 'My upcoming meetings',
    description: 'Your next scheduled meetings.',
    singular: 'meeting',
  },
  {
    id: 'calls',
    title: 'My upcoming calls',
    description: 'Your next scheduled calls.',
    singular: 'call',
  },
  {
    id: 'deals',
    title: 'My upcoming deals',
    description: 'Your open deals with an upcoming close date.',
    singular: 'deal',
  },
];
export const DEFAULT_HOME_PREFERENCES = {
  view: 'CLASSIC',
  components: HOME_COMPONENTS.map((component) => component.id),
  setupCollapsed: false,
  activeSetupStep: 'team',
  version: 0,
};
export const SETUP_STEPS = ['team', 'pipeline', 'email', 'import', 'integrations'];
export function validateHomePreferences(input) {
  if (
    !input ||
    !['BEGIN', 'CLASSIC', 'PERSONAL'].includes(input.view) ||
    !Array.isArray(input.components) ||
    input.components.length > HOME_COMPONENTS.length ||
    input.components.some((id) => !HOME_COMPONENTS.some((component) => component.id === id)) ||
    new Set(input.components).size !== input.components.length ||
    typeof input.setupCollapsed !== 'boolean' ||
    !SETUP_STEPS.includes(input.activeSetupStep) ||
    !Number.isSafeInteger(input.version) ||
    input.version < 0
  )
    throw new Error('The saved Home preferences are invalid. Reload before customizing.');
  return {
    view: input.view,
    components: [...input.components],
    setupCollapsed: input.setupCollapsed,
    activeSetupStep: input.activeSetupStep,
    version: input.version,
  };
}
const condition = (field, operator, value) => ({
  field,
  operator,
  ...(value === undefined ? {} : { value }),
});
export function personalActivityFilter(type, userId, now = new Date()) {
  const conditions = [
    condition('assignedTo', 'EQ', Number(userId)),
    condition('status', 'NE', 'COMPLETED'),
    condition('status', 'NE', 'CANCELLED'),
  ];
  if (type !== 'tasks') conditions.push(condition('startTime', 'GTE', now.toISOString()));
  return { operator: 'AND', conditions };
}
export function personalDealFilter(userId, pipelines, timeZone, now = new Date()) {
  const branches = pipelines.map((pipeline) => ({
    operator: 'AND',
    conditions: [
      condition('pipelineId', 'EQ', pipeline.id),
      ...pipeline.stages
        .filter((stage) => stage.closed)
        .map((stage) => condition('stage', 'NE', stage.code)),
    ],
  }));
  branches.push({
    operator: 'AND',
    conditions: [
      condition('pipelineId', 'IS_EMPTY'),
      condition('stage', 'NE', 'CLOSED_WON'),
      condition('stage', 'NE', 'CLOSED_LOST'),
    ],
  });
  const filter = {
    operator: 'AND',
    conditions: [
      condition('assignedTo', 'EQ', Number(userId)),
      condition('expectedCloseDate', 'GTE', dateKeyInZone(now, timeZone)),
      { operator: 'OR', conditions: branches },
    ],
  };
  const count = (node) => 1 + (node.conditions || []).reduce((sum, child) => sum + count(child), 0);
  if (count(filter) > 100)
    throw new Error(
      'This pipeline configuration exceeds the Home query limit. Open Deals to review its records.',
    );
  return filter;
}
export async function loadPersonalRecords({
  type,
  module,
  userId,
  timeZone,
  page = 0,
  size = 5,
  signal,
}) {
  if (!Number.isSafeInteger(Number(userId)) || Number(userId) <= 0)
    throw new Error(
      'Your user identity is unavailable. Sign in again before loading personal records.',
    );
  if (!module)
    throw new Error(
      'This module is unavailable with your current access. Contact your administrator.',
    );
  let filter;
  if (type === 'deals') {
    const response = await CRM_API.get('/pipelines', { signal });
    const pipelines = Array.isArray(response.data) ? response.data : response.data.content;
    if (!Array.isArray(pipelines) || pipelines.some((pipeline) => !Array.isArray(pipeline.stages)))
      throw new Error('Pipeline stages could not be read. Upcoming deals cannot be calculated.');
    filter = personalDealFilter(userId, pipelines, timeZone);
  } else filter = personalActivityFilter(type, userId);
  const response = await CRM_API.get(modulePath(module), {
    params: {
      page,
      size,
      sort:
        (type === 'deals' ? 'expectedCloseDate' : type === 'tasks' ? 'dueDate' : 'startTime') +
        ',asc',
      filter: JSON.stringify(filter),
    },
    signal,
  });
  if (
    !Array.isArray(response.data) &&
    (!response.data ||
      !Array.isArray(response.data.content) ||
      typeof response.data.totalElements !== 'number')
  )
    throw new Error('The ' + type + ' service returned an invalid record list. Refresh to retry.');
  return normalizePage(response.data, page, size);
}
