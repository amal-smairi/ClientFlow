import { lazy, Suspense, useState } from 'react';
import { Navigate, Route, Routes, useLocation, useParams, useSearchParams } from 'react-router-dom';
import Sidebar from '../components/Sidebar';
import TopBar from '../components/Topbar';
import { getToken } from '../services/api';
import { WorkspaceProvider, useWorkspace } from '../context/WorkspaceContext';
import ModuleWorkspace from './dashboard/ModuleWorkspace';
import HomePage from './dashboard/HomePage';
import OnboardingPage from './dashboard/OnboardingPage';
const ReportsPage = lazy(() => import('./dashboard/ReportsPage'));
import SettingsPage from './dashboard/SettingsPage';
import TeamPage from './dashboard/TeamPage';
import HelpPage from './dashboard/HelpPage';
const AnalyticsDashboard = lazy(() => import('./dashboard/AnalyticsDashboard'));
import IntegrationsPage from './dashboard/IntegrationsPage';
import WorkflowsPage from './dashboard/WorkflowsPage';
import NotificationsPage from './dashboard/NotificationsPage';
import WorkqueuePage from './dashboard/WorkqueuePage';
import CalendarPage from './dashboard/CalendarPage';
import CapabilitiesPage from './dashboard/CapabilitiesPage';
import PipelinesPage from './dashboard/PipelinesPage';
import ForecastsPage from './dashboard/ForecastsPage';
import RecycleBinPage from './dashboard/RecycleBinPage';
import AccessSettingsPage from './dashboard/AccessSettingsPage';
import EmailsPage from './dashboard/EmailsPage';
import AccessAuditPage from './dashboard/AccessAuditPage';
import ProcessWorkspace from './dashboard/ProcessWorkspace';
import ImportsPage from './dashboard/ImportsPage';
import ModuleBuilderPage from './dashboard/ModuleBuilderPage';
const DeveloperHubPage = lazy(() => import('./dashboard/DeveloperHubPage'));
const IntelligencePage = lazy(() => import('./dashboard/IntelligencePage'));
const ReportSchedulesPage = lazy(() => import('./dashboard/ReportSchedulesPage'));
import { ErrorMessage, Loading } from '../components/ui/Primitives';
import { canManage } from '../lib/crm';
import '../design/shell.css';

function LegacyCustomerRoute({ edit = false }) {
  const { recordId } = useParams();
  const [params] = useSearchParams();
  const id = recordId || params.get('viewId');
  return (
    <Navigate
      replace
      to={'/dashboard/contacts' + (id ? '/' + encodeURIComponent(id) + (edit ? '/edit' : '') : '')}
    />
  );
}
function LegacyCaseRoute({ edit = false }) {
  const { recordId } = useParams();
  return (
    <Navigate
      replace
      to={'/dashboard/cases/' + encodeURIComponent(recordId) + (edit ? '/edit' : '')}
    />
  );
}
function LegacyModuleRoute({ moduleKey }) {
  const [params] = useSearchParams();
  const id = params.get('viewId');
  if (id) return <Navigate replace to={'/dashboard/' + moduleKey + '/' + encodeURIComponent(id)} />;
  return <ModuleWorkspace moduleKey={moduleKey} />;
}
function AdminOnly({ children }) {
  const { user } = useWorkspace();
  return canManage(user) ? (
    children
  ) : (
    <div className="crm-page">
      <h1 className="crm-heading">Administrator access required</h1>
      <ErrorMessage>
        Your role does not allow access to this area. Contact your workspace administrator.
      </ErrorMessage>
    </div>
  );
}
function WorkspaceShell() {
  const { user, organization, loading, error, loadWorkspace } = useWorkspace();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const navigationKey = 'crm.navigation-hidden:' + user?.companyId + ':' + user?.id;
  const [sidebarHidden, setSidebarHidden] = useState(() => {
    try {
      return window.localStorage.getItem(navigationKey) === 'true';
    } catch {
      return false;
    }
  });
  const hideSidebar = (hidden) => {
    setSidebarHidden(hidden);
    try {
      window.localStorage.setItem(navigationKey, String(hidden));
    } catch {
      /* Keep navigation functional without storage. */
    }
  };
  const location = useLocation();
  if (!getToken() || !user)
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  if (loading)
    return (
      <div className="min-h-screen flex items-center justify-center">
        <Loading label="Opening your workspace…" />
      </div>
    );
  if (
    organization &&
    !organization.onboardingCompleted &&
    organization.canManage &&
    !location.pathname.endsWith('/onboarding')
  )
    return <Navigate to="/dashboard/onboarding" replace />;
  return (
    <div className="min-h-screen flex" style={{ background: 'var(--crm-canvas)' }}>
      <a className="crm-skip-link" href="#main-content">
        Skip to main content
      </a>
      <Sidebar
        open={sidebarOpen}
        onClose={() => setSidebarOpen(false)}
        hidden={sidebarHidden}
        onCollapse={() => hideSidebar(true)}
      />
      <div className={'crm-shell-main' + (sidebarHidden ? ' crm-shell-menu-hidden' : '')}>
        <TopBar
          toggleSidebar={() => setSidebarOpen(true)}
          sidebarHidden={sidebarHidden}
          showSidebar={() => hideSidebar(false)}
        />
        <main className="crm-main" id="main-content" tabIndex={-1}>
          {error && (
            <div className="mb-5">
              <ErrorMessage retry={loadWorkspace}>{error}</ErrorMessage>
            </div>
          )}
          <Suspense fallback={<Loading label="Opening this page…" />}>
            <Routes>
              <Route index element={<HomePage />} />
              <Route
                path="onboarding"
                element={
                  <AdminOnly>
                    <OnboardingPage />
                  </AdminOnly>
                }
              />
              <Route path="customers" element={<LegacyCustomerRoute />} />
              <Route path="customers/:recordId" element={<LegacyCustomerRoute />} />
              <Route path="customers/:recordId/edit" element={<LegacyCustomerRoute edit />} />
              <Route path="marketing" element={<Navigate to="/dashboard/campaigns" replace />} />
              <Route path="tickets" element={<LegacyModuleRoute moduleKey="cases" />} />
              <Route path="tickets/:recordId" element={<LegacyCaseRoute />} />
              <Route path="tickets/:recordId/edit" element={<LegacyCaseRoute edit />} />
              <Route path="activities" element={<Navigate to="/dashboard/workqueue" replace />} />
              <Route path="workqueue" element={<WorkqueuePage />} />
              <Route path="calendar" element={<CalendarPage />} />
              <Route path="analytics" element={<AnalyticsDashboard />} />
              <Route path="forecasts" element={<ForecastsPage />} />
              <Route path="reports" element={<ReportsPage />} />
              <Route
                path="report-schedules"
                element={
                  <AdminOnly>
                    <ReportSchedulesPage />
                  </AdminOnly>
                }
              />
              <Route path="emails" element={<EmailsPage />} />
              <Route path="imports" element={<ImportsPage />} />
              <Route path="imports/:jobId" element={<ImportsPage />} />
              <Route
                path="custom-modules"
                element={
                  <AdminOnly>
                    <ModuleBuilderPage />
                  </AdminOnly>
                }
              />
              <Route
                path="access/audit"
                element={
                  <AdminOnly>
                    <AccessAuditPage />
                  </AdminOnly>
                }
              />
              <Route
                path="team"
                element={
                  <AdminOnly>
                    <TeamPage />
                  </AdminOnly>
                }
              />
              <Route
                path="access"
                element={
                  <AdminOnly>
                    <AccessSettingsPage />
                  </AdminOnly>
                }
              />
              <Route
                path="recycle-bin"
                element={
                  <AdminOnly>
                    <RecycleBinPage />
                  </AdminOnly>
                }
              />
              <Route path="integrations" element={<IntegrationsPage />} />
              <Route path="workflows" element={<WorkflowsPage />} />
              <Route path="processes" element={<ProcessWorkspace />} />
              <Route path="macros" element={<ProcessWorkspace kind="MACRO" />} />
              <Route path="cadences" element={<ProcessWorkspace kind="CADENCE" />} />
              <Route path="blueprints" element={<ProcessWorkspace kind="BLUEPRINT" />} />
              <Route path="approvals" element={<ProcessWorkspace kind="APPROVAL" />} />
              <Route path="notifications" element={<NotificationsPage />} />
              <Route path="settings" element={<SettingsPage />} />
              <Route path="pipelines" element={<PipelinesPage />} />
              <Route path="help" element={<HelpPage />} />
              <Route path="capabilities/:capability" element={<CapabilitiesPage />} />
              <Route
                path="agents"
                element={<Navigate to="/dashboard/capabilities/agents" replace />}
              />
              <Route path="vibe" element={<Navigate to="/dashboard/capabilities/vibe" replace />} />
              <Route path="developer" element={<DeveloperHubPage />} />
              <Route path="intelligence" element={<IntelligencePage />} />
              <Route path="mcp" element={<Navigate to="/dashboard/developer" replace />} />
              <Route path="leads" element={<LegacyModuleRoute moduleKey="leads" />} />
              <Route path="contacts" element={<LegacyModuleRoute moduleKey="contacts" />} />
              <Route path="deals" element={<LegacyModuleRoute moduleKey="deals" />} />
              <Route path=":module/:recordId/:action" element={<ModuleWorkspace />} />
              <Route path=":module/:recordId" element={<ModuleWorkspace />} />
              <Route path=":module" element={<ModuleWorkspace />} />
            </Routes>
          </Suspense>
        </main>
        <footer
          className="px-6 py-3 flex items-center justify-between gap-3 text-[11px] crm-muted"
          style={{ borderTop: '1px solid var(--crm-border)', background: 'var(--crm-canvas)' }}
        >
          <span>CRM</span>
          <span>
            {organization?.timeZone || 'Asia/Kolkata'} · {organization?.currency || 'INR'}
          </span>
        </footer>
      </div>
    </div>
  );
}
export default function Dashboard() {
  return (
    <WorkspaceProvider>
      <WorkspaceShell />
    </WorkspaceProvider>
  );
}
