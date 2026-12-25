import { useState } from 'react';
import { CheckCircle2 } from 'lucide-react';
import AuthLayout from '../components/AuthLayout';
import { Button, ErrorMessage } from '../components/ui/Primitives';
import { forgotPassword, apiError } from '../services/api';

export default function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const result = await forgotPassword(email.trim());
      setMessage(result.message || 'If an account exists, a password reset link will be sent.');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <AuthLayout
      title="A fresh start."
      description="Enter your account email to request a password reset link."
    >
      {message ? (
        <div className="space-y-5" role="status">
          <CheckCircle2 size={30} />
          <p>{message}</p>
          <Button to="/login">Back to sign in</Button>
        </div>
      ) : (
        <form onSubmit={submit} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label className="crm-label" htmlFor="recovery-email">
              Email address
            </label>
            <input
              id="recovery-email"
              type="email"
              className="crm-input"
              required
              autoComplete="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </div>
          <Button type="submit" variant="primary" className="w-full" disabled={saving}>
            {saving ? 'Requesting link…' : 'Send reset link'}
          </Button>
          <Button to="/login" variant="ghost" className="w-full">
            Back to sign in
          </Button>
        </form>
      )}
    </AuthLayout>
  );
}
