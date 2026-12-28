import { useState } from 'react';
import {
  ArrowRight,
  Briefcase,
  CalendarDays,
  LayoutGrid,
  Plus,
  RefreshCw,
  UserPlus,
  Users,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { useWorkspace } from '../../context/WorkspaceContext';
import { canWriteModule } from '../../lib/crm';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  Loading,
  PageHeader,
} from '../../components/ui/Primitives';
import useHomePreferences from '../../components/home/useHomePreferences';
import { DEFAULT_HOME_PREFERENCES } from '../../components/home/homeModel';
import { HomeOverview, HomeRecordComponent } from '../../components/home/HomeComponents';
import HomeLayoutEditor from '../../components/home/HomeLayoutEditor';
import HomeSetupGuide from '../../components/home/HomeSetupGuide';

function greeting(timeZone) {
  try {
    const hour = Number(
      new Intl.DateTimeFormat('en-US', { timeZone, hour: 'numeric', hour12: false }).format(
        new Date(),
      ),
    );
    return hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening';
  } catch {
    return 'Welcome';
  }
}
export default function HomePage() {
  const { user, organization, setOrganization, modules } = useWorkspace();
  const layout = useHomePreferences(
    (user?.companyId || organization?.companyId || 'current') + ':' + user?.id,
  );
  const [editing, setEditing] = useState(false);
  const [refresh, setRefresh] = useState(0);
  const [guideSaving, setGuideSaving] = useState(false);
  const preferences = layout.preferences;
  const controlsDisabled =
    layout.loading || layout.saving || !layout.loaded || layout.conflicted || guideSaving;
  const components =
    preferences.view === 'CLASSIC' ? DEFAULT_HOME_PREFERENCES.components : preferences.components;
  const quickActions = [
    { key: 'leads', label: 'Add a lead', detail: 'Capture a new prospect', Icon: UserPlus },
    { key: 'deals', label: 'Create a deal', detail: 'Open an opportunity', Icon: Briefcase },
    { key: 'contacts', label: 'Add a contact', detail: 'Grow a relationship', Icon: Users },
    { key: 'meetings', label: 'Schedule a meeting', detail: 'Plan the next conversation', Icon: CalendarDays },
  ].filter((action) => {
    const module = modules.find((item) => item.key === action.key);
    return module && canWriteModule(user, module);
  });
  const saveLayout = async (ordered) => {
    if (await layout.save({ view: 'PERSONAL', components: ordered })) setEditing(false);
  };
  const refreshHome = () => {
    if (!editing) layout.reload();
    setRefresh((value) => value + 1);
  };
  return (
    <div className="crm-page crm-home-page">
      <div className="crm-home-eyebrow">
        <span className="crm-home-eyebrow-mark" aria-hidden="true" />
        <span>CRM workspace</span>
        <span aria-hidden="true">/</span>
        <span>Overview</span>
      </div>
      <PageHeader
        title={
          greeting(organization?.timeZone || 'Asia/Kolkata') +
          ', ' +
          (user?.fullName?.split(' ')[0] || user?.username || 'there') +
          '.'
        }
        description="Your team’s sales, pipeline and next actions in one view."
      >
        <Badge>{organization?.name || user?.companyName || 'Your workspace'}</Badge>
        <Button onClick={refreshHome} disabled={guideSaving || layout.saving}>
          <RefreshCw size={15} />
          Refresh Home
        </Button>
      </PageHeader>
      <div className="crm-toolbar crm-home-controls justify-between">
        <label className="flex items-center gap-3 text-sm font-medium">
          <LayoutGrid size={17} />
          <span>Home view</span>
          <select
            aria-label="Home view"
            className="crm-select"
            value={preferences.view}
            disabled={controlsDisabled}
            onChange={(event) => layout.save({ view: event.target.value })}
          >
            <option value="CLASSIC">Classic view</option>
            <option value="PERSONAL">My Home</option>
            <option value="BEGIN">Getting started</option>
          </select>
        </label>
        <div className="crm-toolbar">
          {layout.saving && (
            <span role="status" className="crm-muted text-xs">
              Saving Home preferences…
            </span>
          )}
          <Button onClick={() => setEditing(true)} disabled={controlsDisabled}>
            <Plus size={15} />
            {preferences.view === 'PERSONAL' ? 'Add or organize components' : 'Customize My Home'}
          </Button>
        </div>
      </div>
      <section className="crm-home-quick-actions" aria-labelledby="home-quick-actions-title">
        <div className="crm-home-section-heading">
          <div>
            <h2 id="home-quick-actions-title">Quick actions</h2>
            <p>Move today’s work forward</p>
          </div>
          <Button to="/dashboard/workqueue" variant="ghost">
            Open work queue <ArrowRight size={15} />
          </Button>
        </div>
        <div className="crm-home-action-list">
          {quickActions.map(({ key, label, detail, Icon }, index) => (
            <Link
              key={key}
              className={'crm-home-action' + (index === 0 ? ' is-primary' : '')}
              to={'/dashboard/' + key + '/create'}
            >
              <span className="crm-home-action-icon"><Icon size={17} /></span>
              <span className="crm-home-action-copy">
                <strong>{label}</strong>
                <small>{detail}</small>
              </span>
              <ArrowRight size={15} className="crm-home-action-arrow" />
            </Link>
          ))}
        </div>
      </section>
      {!editing && layout.error && (
        <ErrorMessage>
          {layout.error}
          <Button className="ml-3" onClick={layout.reload} disabled={layout.saving}>
            Reload saved layout
          </Button>
        </ErrorMessage>
      )}
      {layout.loading ? (
        <Loading label="Loading your saved Home…" />
      ) : (
        <>
          <HomeSetupGuide
            view={preferences.view}
            preferences={preferences}
            saving={controlsDisabled}
            onPreferences={layout.save}
            organization={organization}
            setOrganization={setOrganization}
            user={user}
            refresh={refresh}
            onBusyChange={setGuideSaving}
          />
          {preferences.view !== 'BEGIN' && (
            <>
              <p className="crm-muted text-xs mb-0">
                {preferences.view === 'CLASSIC'
                  ? 'Classic view uses the standard component arrangement. Customize My Home to save your own order.'
                  : 'This layout belongs to your user account. Component data always respects current record and field permissions.'}
              </p>
              {components.length ? (
                <div
                  className="grid grid-cols-1 xl:grid-cols-2 gap-5 crm-home-grid"
                  aria-label="Home components"
                >
                  {components.map((id) =>
                    id === 'overview' ? (
                      <HomeOverview
                        key={id}
                        organization={organization}
                        refresh={refresh}
                        removing={controlsDisabled}
                        onRemove={
                          preferences.view === 'PERSONAL'
                            ? () =>
                                layout.save({
                                  components: preferences.components.filter((item) => item !== id),
                                })
                            : undefined
                        }
                      />
                    ) : (
                      <HomeRecordComponent
                        key={id}
                        type={id}
                        module={modules.find((module) => module.key === id)}
                        user={user}
                        organization={organization}
                        refresh={refresh}
                        removing={controlsDisabled}
                        onRemove={
                          preferences.view === 'PERSONAL'
                            ? () =>
                                layout.save({
                                  components: preferences.components.filter((item) => item !== id),
                                })
                            : undefined
                        }
                      />
                    ),
                  )}
                </div>
              ) : (
                <section className="crm-card">
                  <EmptyState
                    title="Make this Home your own"
                    description="Add a real CRM component to start your personal layout."
                    action={
                      <Button
                        variant="primary"
                        disabled={controlsDisabled}
                        onClick={() => setEditing(true)}
                      >
                        Add a Home component
                      </Button>
                    }
                  />
                </section>
              )}
            </>
          )}
        </>
      )}
      {editing && (
        <HomeLayoutEditor
          components={preferences.components}
          saving={layout.saving}
          error={layout.error}
          conflicted={layout.conflicted}
          onReload={layout.reload}
          onSave={saveLayout}
          onClose={() => setEditing(false)}
        />
      )}
    </div>
  );
}
