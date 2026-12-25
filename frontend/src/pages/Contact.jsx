import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Send, CheckCircle2 } from 'lucide-react';
import PageLayout from '../components/PageLayout';
import { submitInquiry, apiError } from '../services/api';
import { Button, ErrorMessage } from '../components/ui/Primitives';

export default function Contact() {
  const [params] = useSearchParams();
  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    subject: params.get('subject') || 'General inquiry',
    message: '',
    consent: false,
    website: '',
  });
  const [saving, setSaving] = useState(false);
  const [success, setSuccess] = useState(null);
  const [error, setError] = useState('');
  const change = (event) =>
    setForm((previous) => ({
      ...previous,
      [event.target.name]:
        event.target.type === 'checkbox' ? event.target.checked : event.target.value,
    }));
  const submit = async (event) => {
    event.preventDefault();
    if (form.website) return;
    setSaving(true);
    setError('');
    try {
      const result = await submitInquiry({
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        email: form.email.trim(),
        subject: form.subject.trim(),
        message: form.message.trim(),
        consent: form.consent,
      });
      setSuccess(result);
    } catch (failure) {
      setError(apiError(failure, 'Your message could not be saved. Please try again.'));
    } finally {
      setSaving(false);
    }
  };
  return (
    <PageLayout
      title="Let’s start a conversation."
      description="Tell us what you need from your CRM. Your inquiry will be saved for the workspace team to review."
    >
      <div className="crm-two-columns gap-10 lg:gap-20">
        <div>
          <h2 className="font-serif text-3xl mb-5">A thoughtful next step.</h2>
          <p className="crm-muted leading-relaxed mb-7">
            Whether you’re exploring the product, looking for a partnership, or asking about
            opportunities, share a few details and we’ll have the context to help.
          </p>
          <div className="crm-notice">
            <p className="font-medium mb-2">Already part of a workspace?</p>
            <p className="text-sm mb-0">
              Sign in to manage your records or contact your organization’s administrator about
              access.
            </p>
          </div>
        </div>
        <section className="crm-card crm-panel">
          {success ? (
            <div className="py-10 text-center" role="status">
              <CheckCircle2 size={36} className="mx-auto mb-5" />
              <h2 className="font-serif text-3xl mb-3">Thank you for reaching out.</h2>
              <p className="crm-muted">
                {success.message || 'Your inquiry has been saved for review.'}
              </p>
              {success.id && <p className="crm-muted text-xs">Reference #{success.id}</p>}
              <Button
                className="mt-4"
                onClick={() => {
                  setSuccess(null);
                  setForm((previous) => ({ ...previous, message: '' }));
                }}
              >
                Send another message
              </Button>
            </div>
          ) : (
            <form onSubmit={submit} className="space-y-5">
              <ErrorMessage>{error}</ErrorMessage>
              <div className="crm-form-grid">
                {[
                  ['firstName', 'First name', 'given-name'],
                  ['lastName', 'Last name', 'family-name'],
                ].map(([name, label, autocomplete]) => (
                  <div key={name}>
                    <label htmlFor={'contact-' + name} className="crm-label">
                      {label} *
                    </label>
                    <input
                      id={'contact-' + name}
                      className="crm-input"
                      name={name}
                      required
                      maxLength={100}
                      autoComplete={autocomplete}
                      value={form[name]}
                      onChange={change}
                    />
                  </div>
                ))}
              </div>
              <div>
                <label htmlFor="contact-email" className="crm-label">
                  Email *
                </label>
                <input
                  id="contact-email"
                  className="crm-input"
                  type="email"
                  name="email"
                  required
                  maxLength={254}
                  autoComplete="email"
                  value={form.email}
                  onChange={change}
                />
              </div>
              <div>
                <label htmlFor="contact-subject" className="crm-label">
                  Subject *
                </label>
                <input
                  id="contact-subject"
                  className="crm-input"
                  name="subject"
                  required
                  maxLength={200}
                  value={form.subject}
                  onChange={change}
                />
              </div>
              <div>
                <label htmlFor="contact-message" className="crm-label">
                  Your message *
                </label>
                <textarea
                  id="contact-message"
                  className="crm-input"
                  name="message"
                  rows="5"
                  required
                  minLength={10}
                  maxLength={5000}
                  value={form.message}
                  onChange={change}
                />
              </div>
              <div className="hidden" aria-hidden="true">
                <label>
                  Website
                  <input
                    name="website"
                    value={form.website}
                    onChange={change}
                    tabIndex={-1}
                    autoComplete="off"
                  />
                </label>
              </div>
              <label className="flex items-start gap-3 text-sm crm-muted">
                <input
                  className="mt-1"
                  type="checkbox"
                  name="consent"
                  required
                  checked={form.consent}
                  onChange={change}
                />
                <span>I agree that the team may use these details to respond to my inquiry.</span>
              </label>
              <div className="flex justify-end">
                <Button type="submit" variant="primary" disabled={saving}>
                  {saving ? 'Sending…' : 'Send message'}
                  <Send size={15} />
                </Button>
              </div>
            </form>
          )}
        </section>
      </div>
    </PageLayout>
  );
}
