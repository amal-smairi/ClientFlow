import { useState } from 'react';
import { LayoutGrid, Plus, RefreshCw } from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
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
  const saveLayout = async (ordered) => {
    if (await layout.save({ view: 'PERSONAL', components: ordered })) setEditing(false);
  };
  const refreshHome = () => {
    if (!editing) layout.reload();
    setRefresh((value) => value + 1);
  };
  return (
    <div className="crm-page">
      <PageHeader
        title={
          greeting(organization?.timeZone || 'Asia/Kolkata') +
          ', ' +
          (user?.fullName?.split(' ')[0] || user?.username || 'there') +
          '.'
        }
        description="Your CRM Home, with personal activity lists and the company information you can access."
      >
        <Badge>{organization?.name || user?.companyName || 'Your workspace'}</Badge>
        <Button onClick={refreshHome} disabled={guideSaving || layout.saving}>
          <RefreshCw size={15} />
          Refresh Home
        </Button>
      </PageHeader>
      <div className="crm-toolbar justify-between">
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
                <div className="grid grid-cols-1 xl:grid-cols-2 gap-5" aria-label="Home components">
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
