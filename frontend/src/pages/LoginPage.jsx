import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowRight, Eye, EyeOff } from 'lucide-react';
import AuthLayout from '../components/AuthLayout';
import { Button, ErrorMessage } from '../components/ui/Primitives';
import { login, saveAuth, apiError } from '../services/api';

export default function LoginPage() {
  const [form, setForm] = useState({ username: '', password: '' });
  const [visible, setVisible] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const location = useLocation();
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const result = await login({ username: form.username.trim(), password: form.password });
      saveAuth(result);
      const destination = location.state?.from;
      navigate(
        typeof destination === 'string' && destination.startsWith('/dashboard')
          ? destination
          : '/dashboard',
        { replace: true },
      );
    } catch (failure) {
      setError(apiError(failure, 'Sign-in failed. Check your email and password.'));
    } finally {
      setSaving(false);
    }
  };
  return (
    <AuthLayout title="Welcome back." description="Sign in to continue the conversation.">
      <form onSubmit={submit} className="space-y-5">
        <ErrorMessage>{error}</ErrorMessage>
        <div>
          <label className="crm-label" htmlFor="login-username">
            Username or email
          </label>
          <input
            id="login-username"
            className="crm-input"
            autoComplete="username"
            required
            value={form.username}
            onChange={(event) =>
              setForm((previous) => ({ ...previous, username: event.target.value }))
            }
          />
        </div>
        <div>
          <label className="crm-label" htmlFor="login-password">
            Password
          </label>
          <div className="relative">
            <input
              id="login-password"
              type={visible ? 'text' : 'password'}
              className="crm-input pr-12"
              autoComplete="current-password"
              required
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
        </div>
        <div className="text-right">
          <Link to="/forgot-password" className="text-sm crm-muted hover:underline">
            Forgot password?
          </Link>
        </div>
        <Button type="submit" variant="primary" className="w-full" disabled={saving}>
          {saving ? 'Signing in…' : 'Sign in'}
          <ArrowRight size={16} />
        </Button>
      </form>
      <p className="crm-muted text-sm mt-7 mb-0">
        Setting up your company?{' '}
        <Link to="/signup" className="underline" style={{ color: 'var(--crm-link)' }}>
          Get started
        </Link>
      </p>
    </AuthLayout>
  );
}
