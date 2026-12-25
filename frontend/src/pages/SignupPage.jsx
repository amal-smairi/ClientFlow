import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Eye, EyeOff } from 'lucide-react';
import AuthLayout from '../components/AuthLayout';
import { Button, ErrorMessage, Loading } from '../components/ui/Primitives';
import { getBootstrap, register, apiError } from '../services/api';

export default function SignupPage() {
  const [form, setForm] = useState({ fullName: '', companyName: '', email: '', password: '' });
  const [bootstrap, setBootstrap] = useState(null);
  const [visible, setVisible] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let active = true;
    setError('');
    getBootstrap()
      .then((value) => {
        if (active) setBootstrap(value);
      })
      .catch((failure) => {
        if (active)
          setError(apiError(failure, 'Workspace registration status could not be checked.'));
      });
    return () => {
      active = false;
    };
  }, [attempt]);
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const result = await register({
        ...form,
        username: form.email.trim(),
        email: form.email.trim(),
      });
      setSuccess(
        result.message || 'Your administrator account is ready. Sign in to finish business setup.',
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <AuthLayout
      title="Make it your own."
      description="Create the first administrator account for your company’s CRM."
    >
      <ErrorMessage retry={!bootstrap ? () => setAttempt((value) => value + 1) : undefined}>
        {error}
      </ErrorMessage>
      {success ? (
        <div className="space-y-5" role="status">
          <CheckCircle2 size={30} />
          <p>{success}</p>
          <Button to="/login" variant="primary">
            Continue to sign in
          </Button>
        </div>
      ) : bootstrap?.registrationOpen === false ? (
        <div className="space-y-5">
          <div className="crm-notice">
            This workspace already has an administrator. Ask your organization for an invitation to
            join.
          </div>
          <Button to="/login" variant="primary">
            Sign in
          </Button>
          <p className="crm-muted text-sm mb-0">
            Need help?{' '}
            <Link to="/contact?subject=Workspace%20access" className="underline">
              Request assistance
            </Link>
            .
          </p>
        </div>
      ) : !bootstrap ? (
        !error && <Loading label="Checking workspace setup…" />
      ) : (
        <form onSubmit={submit} className="space-y-5">
          {[
            ['fullName', 'Your name', 'name'],
            ['companyName', 'Company name', 'organization'],
            ['email', 'Work email', 'email'],
          ].map(([name, label, autocomplete]) => (
            <div key={name}>
              <label htmlFor={'signup-' + name} className="crm-label">
                {label} *
              </label>
              <input
                id={'signup-' + name}
                className="crm-input"
                name={name}
                type={name === 'email' ? 'email' : 'text'}
                autoComplete={autocomplete}
                required
                maxLength={name === 'email' ? 254 : 150}
                value={form[name]}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, [name]: event.target.value }))
                }
              />
            </div>
          ))}
          <div>
            <label className="crm-label" htmlFor="signup-password">
              Password *
            </label>
            <div className="relative">
              <input
                id="signup-password"
                type={visible ? 'text' : 'password'}
                className="crm-input pr-12"
                minLength={8}
                maxLength={72}
                required
                autoComplete="new-password"
                value={form.password}
                onChange={(event) =>
                  setForm((previous) => ({ ...previous, password: event.target.value }))
                }
              />
              <button
                type="button"
                className="crm-icon-button absolute right-1 top-0.5"
                aria-label={visible ? 'Hide password' : 'Show password'}
                onClick={() => setVisible((value) => !value)}
              >
                {visible ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </div>
            <p className="crm-muted text-xs mt-2">
              Use at least eight characters. A longer, unique passphrase is best.
            </p>
          </div>
          <Button type="submit" variant="primary" className="w-full" disabled={saving}>
            {saving ? 'Creating account…' : 'Create workspace administrator'}
          </Button>
          <p className="crm-muted text-xs mb-0">
            Your account belongs to your organization. Additional users join through administrator
            invitations.
          </p>
        </form>
      )}
    </AuthLayout>
  );
}
