import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import SampleDataControls from '../../components/SampleDataControls';
import {
  Building2,
  User,
  Palette,
  Users,
  Plug,
  Workflow,
  SlidersHorizontal,
  Sun,
  Moon,
  ArrowRight,
} from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { useTheme } from '../../context/ThemeContext';
import {
  apiError,
  refreshUserProfile,
  updateOrganization,
  updateUserProfile,
} from '../../services/api';
import { Button, ErrorMessage, PageHeader } from '../../components/ui/Primitives';
import { canManage } from '../../lib/crm';

export default function SettingsPage() {
  const { user, organization, setOrganization } = useWorkspace();
  const { theme, toggleTheme } = useTheme();
  const [params, setParams] = useSearchParams();
  const [tab, setTab] = useState(
    params.get('section') === 'company' && organization?.canManage ? 'company' : 'profile',
  );
  const [profile, setProfile] = useState({
    fullName: user.fullName || '',
    phone: user.phone || '',
  });
  const [company, setCompany] = useState(organization || {});
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  useEffect(() => {
    setCompany(organization || {});
  }, [organization]);
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    setNotice('');
    try {
      if (tab === 'profile') {
        await updateUserProfile(user.id, profile);
        await refreshUserProfile();
      } else {
        const updated = await updateOrganization({
          ...company,
          employeeCount: company.employeeCount ? Number(company.employeeCount) : null,
        });
        setOrganization(updated);
      }
      setNotice('Your settings have been saved.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const links = [
    {
      label: 'Profiles, hierarchy & sharing',
      description: 'Configure reusable profiles, organization roles, and record sharing.',
      to: 'access',
      Icon: Users,
    },
    {
      label: 'Users & roles',
      description: 'Invite people and review their access.',
      to: 'team',
      Icon: Users,
    },
    {
      label: 'Pipelines',
      description: 'Define the stages of your sales process.',
      to: 'pipelines',
      Icon: SlidersHorizontal,
    },
    {
      label: 'Automation',
      description: 'Configure record-triggered workflows.',
      to: 'workflows',
      Icon: Workflow,
    },
    {
      label: 'Connections',
      description: 'Review providers and delivery readiness.',
      to: 'integrations',
      Icon: Plug,
    },
    {
      label: 'Custom modules',
      description: 'Manage additional module definitions.',
      to: 'custom-modules',
      Icon: Building2,
    },
    {
      label: 'Developer Hub',
      description: 'Configure MCP tools, protected variables, and saved queries.',
      to: 'developer',
      Icon: Plug,
    },
    {
      label: 'Webforms',
      description: 'Manage record capture forms.',
      to: 'webforms',
      Icon: SlidersHorizontal,
    },
  ];
  return (
    <div className="crm-page">
      <PageHeader
        title="A workspace that fits."
        description="Manage your profile, company preferences, and connected tools."
      />
      <ErrorMessage>{error}</ErrorMessage>
      {notice && (
        <div className="crm-notice" role="status">
          {notice}
        </div>
      )}
      <div className="crm-tabs" role="tablist" aria-label="Settings sections">
        {[
          ['profile', 'Personal settings', User],
          ...(organization?.canManage ? [['company', 'Company settings', Building2]] : []),
          ['appearance', 'Appearance', Palette],
        ].map(([key, label, Icon]) => (
          <button
            type="button"
            role="tab"
            aria-selected={tab === key}
            className="crm-tab flex items-center gap-2"
            key={key}
            onClick={() => {
              setTab(key);
              setParams({ section: key }, { replace: true });
              setError('');
              setNotice('');
            }}
          >
            <Icon size={15} />
            {label}
          </button>
        ))}
      </div>
      {tab === 'appearance' ? (
        <section className="crm-card crm-panel max-w-2xl">
          <h2 className="font-medium text-base mb-2">Your theme</h2>
          <p className="crm-muted text-sm mb-6">
            Choose the workspace appearance that feels right for your day.
          </p>
          <div className="crm-two-columns">
            {[
              ['light', 'Light', Sun],
              ['dark', 'Dark', Moon],
            ].map(([key, label, Icon]) => (
              <button
                type="button"
                className="rounded-2xl border p-6 flex flex-col items-start gap-4"
                style={{
                  borderColor: theme === key ? 'var(--crm-focus)' : 'var(--crm-border)',
                  background: 'var(--crm-surface)',
                }}
                key={key}
                aria-pressed={theme === key}
                onClick={() => toggleTheme(key)}
              >
                <Icon size={24} />
                <span>{label}</span>
                {theme === key && <span className="crm-muted text-xs">Selected</span>}
              </button>
            ))}
          </div>
        </section>
      ) : (
        <form className="crm-card max-w-3xl" onSubmit={save}>
          <div className="crm-panel">
            <h2 className="font-medium text-base mb-6">
              {tab === 'profile' ? 'Personal information' : 'Company information'}
            </h2>
            <div className="crm-form-grid">
              {tab === 'profile' ? (
                <>
                  <div>
                    <label className="crm-label" htmlFor="profile-name">
                      Full name
                    </label>
                    <input
                      id="profile-name"
                      className="crm-input"
                      value={profile.fullName}
                      onChange={(event) =>
                        setProfile((previous) => ({ ...previous, fullName: event.target.value }))
                      }
                      maxLength={150}
                      required
                    />
                  </div>
                  <div>
                    <label className="crm-label" htmlFor="profile-phone">
                      Phone
                    </label>
                    <input
                      id="profile-phone"
                      className="crm-input"
                      type="tel"
                      value={profile.phone}
                      onChange={(event) =>
                        setProfile((previous) => ({ ...previous, phone: event.target.value }))
                      }
                      maxLength={40}
                    />
                  </div>
                  <div>
                    <label className="crm-label" htmlFor="profile-email">
                      Email
                    </label>
                    <input
                      id="profile-email"
                      className="crm-input"
                      value={user.email || ''}
                      readOnly
                    />
                    <p className="crm-muted text-xs mt-2">
                      Your account email is managed by your organization.
                    </p>
                  </div>
                  <div>
                    <label className="crm-label" htmlFor="profile-role">
                      Roles
                    </label>
                    <input
                      id="profile-role"
                      className="crm-input"
                      value={
                        user.roles?.map((role) => role.replace('ROLE_', '')).join(', ') || 'User'
                      }
                      readOnly
                    />
                  </div>
                </>
              ) : (
                <>
                  {[
                    ['name', 'Company name', 'text'],
                    ['phone', 'Business phone', 'tel'],
                    ['employeeCount', 'Employee count', 'number'],
                    ['timeZone', 'Time zone', 'text'],
                  ].map(([key, label, type]) => (
                    <div key={key}>
                      <label className="crm-label" htmlFor={'company-' + key}>
                        {label}
                      </label>
                      <input
                        id={'company-' + key}
                        className="crm-input"
                        type={type}
                        min={type === 'number' ? 1 : undefined}
                        value={company[key] || ''}
                        required={key === 'name' || key === 'timeZone'}
                        onChange={(event) =>
                          setCompany((previous) => ({ ...previous, [key]: event.target.value }))
                        }
                      />
                    </div>
                  ))}
                  <div>
                    <label className="crm-label" htmlFor="company-language">
                      Language & locale
                    </label>
                    <select
                      id="company-language"
                      className="crm-input"
                      value={company.language || 'en-IN'}
                      onChange={(event) =>
                        setCompany((previous) => ({ ...previous, language: event.target.value }))
                      }
                    >
                      <option value="en-IN">English (India)</option>
                      <option value="en-US">English (United States)</option>
                      <option value="en-GB">English (United Kingdom)</option>
                    </select>
                  </div>
                  <div>
                    <label className="crm-label" htmlFor="company-currency">
                      Base currency
                    </label>
                    <select
                      id="company-currency"
                      className="crm-input"
                      value={company.currency || 'INR'}
                      onChange={(event) =>
                        setCompany((previous) => ({ ...previous, currency: event.target.value }))
                      }
                    >
                      {['INR', 'USD', 'EUR', 'GBP', 'SGD', 'AUD', 'AED', 'JPY'].map((currency) => (
                        <option key={currency} value={currency}>
                          {currency}
                        </option>
                      ))}
                    </select>
                  </div>
                </>
              )}
            </div>
          </div>
          <div className="crm-modal-footer">
            <Button type="submit" variant="primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save changes'}
            </Button>
          </div>
        </form>
      )}
      {tab === 'company' && organization?.canManage && <SampleDataControls />}
      {canManage(user) && (
        <>
          <h2 className="font-serif text-2xl mt-3 mb-0">Workspace setup</h2>
          <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-4">
            {links.map(({ label, description, to, Icon }) => (
              <Link key={to} to={'/dashboard/' + to} className="crm-card crm-panel text-inherit">
                <div className="flex items-center justify-between mb-4">
                  <Icon size={21} />
                  <ArrowRight size={15} className="crm-muted" />
                </div>
                <h3 className="text-base font-medium mb-2">{label}</h3>
                <p className="crm-muted text-sm mb-0">{description}</p>
              </Link>
            ))}
          </div>
        </>
      )}
    </div>
  );
}
