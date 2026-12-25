import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, CheckCircle2, Circle, FileText, PlayCircle } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { Badge, Button, ErrorMessage } from '../ui/Primitives';
import { canManage } from '../../lib/crm';
import { setupTasks } from '../../pages/dashboard/OnboardingPage';

const actions = {
  team: 'Invite users',
  pipeline: 'Create pipeline',
  email: 'Configure email',
  import: 'Start an import',
  integrations: 'Connect an integration',
};
const destinations = {
  team: '/dashboard/team',
  pipeline: '/dashboard/pipelines',
  email: '/dashboard/integrations',
  import: '/dashboard/imports',
  integrations: '/dashboard/integrations',
};
const guidance = {
  team: 'Add colleagues to your workspace, select their role and access profile, and send an invitation using your configured delivery connection.',
  pipeline:
    'Create a pipeline and define the stages, probabilities, and won or lost outcomes that match your sales process.',
  email:
    'Configure your mail connection, check its actual readiness, and review sandbox or delivery receipts before communicating with customers.',
  import:
    'Choose a CSV, map its fields, and queue an import. Review real row receipts and fix failed records from the import job.',
  integrations:
    'Review available providers and their real connection state. Test supported adapters before enabling live delivery.',
};
export default function HomeSetupGuide({
  view,
  preferences,
  saving,
  onPreferences,
  organization,
  setOrganization,
  user,
  refresh,
  onBusyChange,
}) {
  const [updating, setUpdating] = useState('');
  const [error, setError] = useState('');
  const mounted = useRef(true);
  const requests = useRef(0);
  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);
  const navigate = useNavigate();
  const admin = canManage(user);
  const reload = useCallback(async () => {
    const request = ++requests.current;
    try {
      const response = await CRM_API.get('/platform/organization');
      if (mounted.current && request === requests.current) {
        setOrganization(response.data);
        setError('');
      }
    } catch (failure) {
      if (mounted.current && request === requests.current) setError(apiError(failure));
    }
  }, [setOrganization]);
  useEffect(() => {
    if (admin) reload();
  }, [admin, refresh, reload]);
  const steps = organization?.setupSteps || {};
  const completed = setupTasks.filter((task) => steps[task.key]).length;
  const activeIndex = Math.max(
    0,
    setupTasks.findIndex((task) => task.key === preferences.activeSetupStep),
  );
  const active = setupTasks[activeIndex];
  const toggle = async () => {
    if (updating) return;
    setUpdating(active.key);
    onBusyChange(true);
    const request = ++requests.current;
    setError('');
    try {
      const response = await CRM_API.put('/platform/organization/steps/' + active.key, {
        complete: !steps[active.key],
      });
      if (mounted.current && request === requests.current) setOrganization(response.data);
    } catch (failure) {
      if (mounted.current) setError(apiError(failure));
    } finally {
      if (mounted.current) {
        setUpdating('');
        onBusyChange(false);
      }
    }
  };
  if (view !== 'BEGIN') {
    if (!admin || completed === setupTasks.length || preferences.setupCollapsed) return null;
    return (
      <section
        className="crm-card crm-panel"
        style={{ background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }}
        aria-label="Resumable setup guidance"
      >
        <div className="crm-toolbar justify-between">
          <div>
            <h2 className="font-serif text-2xl mb-1">Get your team ready.</h2>
            <p className="text-sm mb-0">
              {completed} of {setupTasks.length} setup steps marked complete. Continue where you
              left off.
            </p>
          </div>
          <div className="crm-toolbar">
            <Button disabled={saving} onClick={() => onPreferences({ view: 'BEGIN' })}>
              Continue setup
              <ArrowRight size={15} />
            </Button>
            <Button
              variant="ghost"
              disabled={saving}
              onClick={() => onPreferences({ setupCollapsed: true })}
            >
              Hide setup guidance
            </Button>
          </div>
        </div>
        <ErrorMessage retry={reload}>{error}</ErrorMessage>
      </section>
    );
  }
  return (
    <section className="crm-card overflow-hidden" aria-label="Getting started with your CRM">
      <div
        className="crm-panel"
        style={{ background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }}
      >
        <div className="crm-toolbar justify-between">
          <div>
            <h2 className="font-serif text-3xl mb-2">A good beginning.</h2>
            <p className="text-sm mb-0">
              Set up your company, invite your team, and make the workspace your own.
            </p>
          </div>
          <Badge>
            {completed} of {setupTasks.length} complete
          </Badge>
        </div>
      </div>
      {admin ? (
        <div className="grid lg:grid-cols-[300px_1fr]">
          <nav
            aria-label="Business setup steps"
            className="crm-panel space-y-2"
            style={{ background: 'var(--crm-surface)' }}
          >
            {setupTasks.map((task, index) => (
              <button
                key={task.key}
                type="button"
                className="w-full text-left flex gap-3 items-start rounded-2xl border p-4"
                style={{
                  borderColor: task.key === active.key ? 'var(--crm-focus)' : 'var(--crm-border)',
                  background: task.key === active.key ? 'var(--crm-canvas)' : 'transparent',
                }}
                aria-current={task.key === active.key ? 'step' : undefined}
                disabled={saving || Boolean(updating)}
                onClick={() => onPreferences({ activeSetupStep: task.key })}
              >
                {steps[task.key] ? (
                  <CheckCircle2 size={18} className="mt-0.5 shrink-0" />
                ) : (
                  <Circle size={18} className="mt-0.5 shrink-0" />
                )}
                <span>
                  <span className="block text-xs crm-muted mb-1">Step {index + 1}</span>
                  <span className="font-medium text-sm">{task.label}</span>
                </span>
              </button>
            ))}
          </nav>
          <div className="crm-panel flex flex-col justify-between gap-8">
            <div>
              <active.Icon size={30} className="mb-6" />
              <h3 className="font-serif text-3xl mb-4">{active.label}</h3>
              <p className="crm-muted leading-relaxed max-w-2xl">{guidance[active.key]}</p>
              <ErrorMessage retry={reload}>{error}</ErrorMessage>
              <div className="crm-toolbar mt-6">
                <Button
                  variant="primary"
                  disabled={saving || Boolean(updating)}
                  onClick={() => navigate(destinations[active.key])}
                >
                  {actions[active.key]}
                  <ArrowRight size={15} />
                </Button>
                <Button
                  disabled={saving || Boolean(updating)}
                  onClick={() =>
                    onPreferences(
                      activeIndex + 1 < setupTasks.length
                        ? { activeSetupStep: setupTasks[activeIndex + 1].key }
                        : { view: 'CLASSIC', setupCollapsed: true },
                    )
                  }
                >
                  Skip for now
                </Button>
              </div>
            </div>
            <div>
              <Button disabled={saving || Boolean(updating)} onClick={toggle}>
                {steps[active.key]
                  ? 'Reopen this setup step'
                  : updating
                    ? 'Saving progress…'
                    : 'Mark this step complete'}
              </Button>
              <p className="crm-muted text-xs mt-3 mb-0">
                Progress is a manual checklist. Connection status and delivery evidence are shown in
                Integrations. Skipping does not mark a step complete.
              </p>
            </div>
          </div>
        </div>
      ) : (
        <div className="crm-panel">
          <p className="crm-muted">
            Your administrator manages company configuration. You can use the guides and the
            demonstration below to learn the available CRM workflows.
          </p>
        </div>
      )}
      <div
        className="grid md:grid-cols-2 gap-5 crm-panel border-t"
        style={{ borderColor: 'var(--crm-border)' }}
      >
        <div className="rounded-2xl p-5" style={{ background: 'var(--crm-surface)' }}>
          <FileText size={22} className="mb-4" />
          <h3 className="font-medium text-base mb-2">Read the CRM guides</h3>
          <p className="crm-muted text-sm">
            Learn lead conversion, records, activities, and configuration through the product
            documentation.
          </p>
          <Button to="/docs">Open getting-started guides</Button>
        </div>
        <div className="rounded-2xl p-5" style={{ background: 'var(--crm-surface)' }}>
          <PlayCircle size={22} className="mb-4" />
          <h3 className="font-medium text-base mb-2">Explore an example workspace</h3>
          <p className="crm-muted text-sm">
            Use an isolated, read-only demonstration to explore record lists and details.
          </p>
          <Button to="/demo">Explore CRM demonstration</Button>
        </div>
      </div>
    </section>
  );
}
