import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout';
import { Badge, Button, ErrorMessage, Loading } from '../components/ui/Primitives';
import { CRM_API, apiError } from '../services/api';
export default function UnsubscribePage() {
  const [params] = useSearchParams();
  const token = params.get('token');
  const [preview, setPreview] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [complete, setComplete] = useState(false);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    if (!token) {
      setError('This unsubscribe link is incomplete. Use the link in the campaign email.');
      setLoading(false);
      return;
    }
    try {
      setPreview((await CRM_API.get('/public/campaigns/unsubscribe', { params: { token } })).data);
    } catch (failure) {
      setError(apiError(failure, 'This unsubscribe link could not be verified.'));
    } finally {
      setLoading(false);
    }
  }, [token]);
  useEffect(() => {
    load();
  }, [load]);
  const submit = async () => {
    setSaving(true);
    setError('');
    try {
      const response = (await CRM_API.post('/public/campaigns/unsubscribe', { token })).data;
      setPreview(response);
      setComplete(true);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <AuthLayout
      title="Your email preferences."
      description="Choose whether to receive campaign emails from this organization."
    >
      <ErrorMessage retry={token ? load : undefined}>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Checking your unsubscribe link…" />
      ) : (
        preview && (
          <div className="space-y-5">
            <Badge>{preview.campaignName || 'Campaign email'}</Badge>
            {complete || preview.status === 'UNSUBSCRIBED' ? (
              <div className="crm-notice" role="status">
                You have been unsubscribed from this campaign.{' '}
                {preview.globalSuppressionStatus === 'PENDING'
                  ? 'Your organization-wide preference is still being registered. Refresh to check its status.'
                  : 'Future campaign sends from this organization will respect your preference.'}
              </div>
            ) : (
              <>
                <p className="crm-muted">
                  Unsubscribe from campaign emails associated with this address. This updates your
                  email preference with this organization.
                </p>
                <Button
                  variant="primary"
                  onClick={submit}
                  disabled={saving || !preview.canUnsubscribe}
                >
                  {saving ? 'Updating your preference…' : 'Unsubscribe'}
                </Button>
                {!preview.canUnsubscribe && (
                  <p className="crm-muted text-sm">
                    This link cannot change the current preference. Contact the organization if you
                    need help.
                  </p>
                )}
              </>
            )}
          </div>
        )
      )}
    </AuthLayout>
  );
}
