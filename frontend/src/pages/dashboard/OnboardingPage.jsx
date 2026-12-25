import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  CheckCircle2,
  Users,
  SlidersHorizontal,
  Mail,
  Upload,
  Plug,
  Leaf,
} from 'lucide-react';
import { useWorkspace } from '../../context/WorkspaceContext';
import { updateOrganization, apiError } from '../../services/api';
import { Button, ErrorMessage } from '../../components/ui/Primitives';

export const setupTasks = [
  {
    key: 'team',
    label: 'Invite your team',
    description: 'Give your colleagues the access they need.',
    to: '/dashboard/team',
    Icon: Users,
  },
  {
    key: 'pipeline',
    label: 'Configure your sales pipeline',
    description: 'Make deal stages reflect your sales process.',
    to: '/dashboard/pipelines',
    Icon: SlidersHorizontal,
  },
  {
    key: 'email',
    label: 'Connect your email',
    description: 'Configure and test email delivery.',
    to: '/dashboard/integrations',
    Icon: Mail,
  },
  {
    key: 'import',
    label: 'Bring in your existing data',
    description: 'Map a CSV and review import results.',
    to: '/dashboard/leads',
    Icon: Upload,
  },
  {
    key: 'integrations',
    label: 'Connect your tools',
    description: 'Review provider readiness and sandbox connections.',
    to: '/dashboard/integrations',
    Icon: Plug,
  },
];
export default function OnboardingPage() {
  const { organization, user, setOrganization } = useWorkspace();
  const [form, setForm] = useState({
    name: organization?.name || user?.companyName || '',
    phone: organization?.phone || user?.phone || '',
    employeeCount: organization?.employeeCount || '',
    timeZone: organization?.timeZone || 'Asia/Kolkata',
    language: organization?.language || 'en-IN',
    currency: organization?.currency || 'INR',
    loadSampleData: false,
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const change = (event) =>
    setForm((previous) => ({
      ...previous,
      [event.target.name]:
        event.target.type === 'checkbox' ? event.target.checked : event.target.value,
    }));
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const updated = await updateOrganization({
        ...organization,
        ...form,
        employeeCount: form.employeeCount ? Number(form.employeeCount) : null,
        onboardingCompleted: true,
        setupSteps: { ...organization?.setupSteps, business: true },
      });
      setOrganization(updated);
      navigate('/dashboard', { replace: true });
    } catch (failure) {
      setError(
        apiError(
          failure,
          'Business setup could not be saved. Your existing records have not been changed.',
        ),
      );
    } finally {
      setSaving(false);
    }
  };
  return (
    <div className="max-w-5xl mx-auto py-4">
      <section className="crm-card overflow-hidden grid lg:grid-cols-[.85fr_1.15fr]">
        <div
          className="p-8 lg:p-12 flex flex-col justify-between gap-12"
          style={{ background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }}
        >
          <div>
            <div className="mb-10 flex items-center gap-2 font-medium">
              CRM
            </div>
            <h1 className="font-serif text-4xl leading-tight mb-5">
              A place for every relationship.
            </h1>
            <p className="text-base leading-relaxed opacity-90">
              Welcome, {user?.fullName || user?.username}. Let’s make this workspace your own.
            </p>
          </div>
          <div className="space-y-4">
            {[
              'One connected view of your customers',
              'Clear ownership across every team',
              'A calmer way to work',
            ].map((item) => (
              <div key={item} className="flex items-start gap-3">
                <CheckCircle2 size={18} />
                <span>{item}</span>
              </div>
            ))}
            <Leaf size={64} strokeWidth={0.75} className="mt-8" />
          </div>
        </div>
        <div className="p-7 sm:p-10">
          <h2 className="crm-heading mb-2">Let’s get to know your business</h2>
          <p className="crm-muted mb-7">
            Your settings apply across the company. You can update them later.
          </p>
          <form onSubmit={submit} className="space-y-5">
            <ErrorMessage>{error}</ErrorMessage>
            <div>
              <label htmlFor="org-name" className="crm-label">
                Company name *
              </label>
              <input
                id="org-name"
                name="name"
                className="crm-input"
                required
                maxLength={160}
                value={form.name}
                onChange={change}
                autoComplete="organization"
              />
            </div>
            <div className="crm-form-grid">
              <div>
                <label htmlFor="org-phone" className="crm-label">
                  Business phone *
                </label>
                <input
                  id="org-phone"
                  name="phone"
                  type="tel"
                  className="crm-input"
                  required
                  maxLength={40}
                  value={form.phone}
                  onChange={change}
                  autoComplete="tel"
                />
              </div>
              <div>
                <label htmlFor="org-employees" className="crm-label">
                  Employee count
                </label>
                <input
                  id="org-employees"
                  name="employeeCount"
                  type="number"
                  className="crm-input"
                  min="1"
                  max="10000000"
                  value={form.employeeCount}
                  onChange={change}
                />
              </div>
            </div>
            <div>
              <label htmlFor="org-timezone" className="crm-label">
                Time zone
              </label>
              <select
                id="org-timezone"
                name="timeZone"
                className="crm-input"
                value={form.timeZone}
                onChange={change}
              >
                {Array.from(
                  new Set([
                    form.timeZone,
                    'Asia/Kolkata',
                    'UTC',
                    'America/New_York',
                    'America/Los_Angeles',
                    'Europe/London',
                    'Asia/Singapore',
                    'Australia/Sydney',
                  ]),
                ).map((value) => (
                  <option key={value} value={value}>
                    {value.replaceAll('_', ' ')}
                  </option>
                ))}
              </select>
            </div>
            <div className="crm-form-grid">
              <div>
                <label htmlFor="org-language" className="crm-label">
                  Language & locale
                </label>
                <select
                  id="org-language"
                  name="language"
                  className="crm-input"
                  value={form.language}
                  onChange={change}
                >
                  <option value="en-IN">English (India)</option>
                  <option value="en-US">English (United States)</option>
                  <option value="en-GB">English (United Kingdom)</option>
                </select>
              </div>
              <div>
                <label htmlFor="org-currency" className="crm-label">
                  Base currency
                </label>
                <select
                  id="org-currency"
                  name="currency"
                  className="crm-input"
                  value={form.currency}
                  onChange={change}
                >
                  {['INR', 'USD', 'EUR', 'GBP', 'SGD', 'AUD', 'AED', 'JPY'].map((currency) => (
                    <option key={currency} value={currency}>
                      {currency}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <div className="rounded-2xl border p-4" style={{ borderColor: 'var(--crm-border)' }}>
              <label className="flex items-start gap-3">
                <input
                  type="checkbox"
                  name="loadSampleData"
                  checked={form.loadSampleData}
                  onChange={change}
                  className="mt-1"
                />
                <span>
                  <span className="font-medium">Load sample data</span>
                  <span className="crm-muted block text-xs mt-1">
                    Optional. Sample records are identified separately. Leave this off to start with
                    your company’s own data.
                  </span>
                </span>
              </label>
            </div>
            <div className="flex justify-end pt-2">
              <Button variant="primary" type="submit" disabled={saving}>
                {saving ? 'Saving workspace…' : 'Get started'}
                <ArrowRight size={16} />
              </Button>
            </div>
          </form>
        </div>
      </section>
    </div>
  );
}
