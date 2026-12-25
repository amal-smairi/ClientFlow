import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CheckCircle2, Eye, EyeOff } from 'lucide-react';
import AuthLayout from '../components/AuthLayout';
import { Button, ErrorMessage } from '../components/ui/Primitives';
import { resetPassword, acceptInvitation, apiError } from '../services/api';

export default function ResetPassword({ invitation = false }) {
  const [params] = useSearchParams();
  const token = params.get('token');
  const [form, setForm] = useState({ password: '', confirmation: '' });
  const [visible, setVisible] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const submit = async (event) => {
    event.preventDefault();
    setError('');
    if (form.password !== form.confirmation) {
      setError('Passwords do not match.');
      return;
    }
    if (!token) {
      setError('This link is missing its token. Request a new link.');
      return;
    }
    setSaving(true);
    try {
      const result = invitation
        ? await acceptInvitation(token, form.password)
        : await resetPassword(token, form.password);
      setSuccess(result.message || 'Your password is saved. You can now sign in.');
    } catch (failure) {
      setError(
        apiError(failure, 'This link could not be used. It may have expired or already been used.'),
      );
    } finally {
      setSaving(false);
    }
  };
  return (
    <AuthLayout
      title={invitation ? 'You’re invited.' : 'Choose a new password.'}
      description={
        invitation
          ? 'Set your password to join the company workspace.'
          : 'A new password will sign out existing sessions.'
      }
    >
      {success ? (
        <div className="space-y-5" role="status">
          <CheckCircle2 size={30} />
          <p>{success}</p>
          <Button to="/login" variant="primary">
            Continue to sign in
          </Button>
        </div>
      ) : !token ? (
        <div className="space-y-5">
          <ErrorMessage>
            This link is missing its token. Request a new{' '}
            {invitation ? 'invitation from your administrator' : 'password reset link'}.
          </ErrorMessage>
          <Button to={invitation ? '/login' : '/forgot-password'}>
            {invitation ? 'Back to sign in' : 'Request new link'}
          </Button>
        </div>
      ) : (
        <form onSubmit={submit} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          {[
            ['password', 'New password'],
            ['confirmation', 'Confirm password'],
          ].map(([key, label]) => (
            <div key={key}>
              <label className="crm-label" htmlFor={'reset-' + key}>
                {label}
              </label>
              <div className="relative">
                <input
                  id={'reset-' + key}
                  type={visible ? 'text' : 'password'}
                  className="crm-input pr-12"
                  required
                  minLength={8}
                  maxLength={72}
                  autoComplete="new-password"
                  value={form[key]}
                  onChange={(event) =>
                    setForm((previous) => ({ ...previous, [key]: event.target.value }))
                  }
                />
                {key === 'password' && (
                  <button
                    type="button"
                    className="crm-icon-button absolute right-1 top-0.5"
                    aria-label={visible ? 'Hide passwords' : 'Show passwords'}
                    onClick={() => setVisible((value) => !value)}
                  >
                    {visible ? <EyeOff size={17} /> : <Eye size={17} />}
                  </button>
                )}
              </div>
            </div>
          ))}
          <Button type="submit" variant="primary" className="w-full" disabled={saving}>
            {saving ? 'Saving password…' : invitation ? 'Accept invitation' : 'Save password'}
          </Button>
        </form>
      )}
    </AuthLayout>
  );
}
