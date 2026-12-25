import { useCallback, useEffect, useState } from 'react';
import { MessageSquare, RefreshCw } from 'lucide-react';
import { CRM_API, apiError } from '../services/api';
import { Badge, Button, ErrorMessage, Loading } from './ui/Primitives';
import { titleCase } from '../lib/crm';
export default function CaseConversation({ record, canWrite }) {
  const [responses, setResponses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [saving, setSaving] = useState(false);
  const path = '/tickets/' + record.id + '/responses';
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = (await CRM_API.get(path)).data;
      setResponses(Array.isArray(data) ? data : data.content || []);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [path]);
  useEffect(() => {
    load();
  }, [load]);
  const add = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await CRM_API.post(path, { message: message.trim() });
      setMessage('');
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <section className="crm-card crm-panel">
      <div className="flex flex-wrap items-center justify-between gap-4 mb-5">
        <h2 className="font-medium text-base m-0 flex items-center gap-2">
          <MessageSquare size={17} />
          Case conversation
        </h2>
        <Button onClick={load}>
          <RefreshCw size={14} />
          Refresh
        </Button>
      </div>
      <div className="crm-toolbar mb-5">
        <Badge accent={record.slaStatus === 'MET'}>
          SLA: {titleCase(record.slaStatus || 'UNCONFIGURED')}
        </Badge>
        {record.slaDeadline && (
          <span className="crm-muted text-xs">
            Resolution due {new Date(record.slaDeadline).toLocaleString()}
          </span>
        )}
        {record.firstResponseDeadline && (
          <span className="crm-muted text-xs">
            First response due {new Date(record.firstResponseDeadline).toLocaleString()}
          </span>
        )}
        {record.resolutionTime != null && (
          <span className="crm-muted text-xs">Resolution: {record.resolutionTime} minutes</span>
        )}
      </div>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Loading responses…" />
      ) : responses.length ? (
        <div className="space-y-4 mb-6">
          {responses.map((response) => (
            <article
              className="p-4 rounded-2xl"
              key={response.id}
              style={{ background: 'var(--crm-surface)' }}
            >
              <div className="flex flex-wrap justify-between gap-2 text-xs crm-muted mb-3">
                <span>
                  {titleCase(response.responderType || 'Agent')} · User #{response.respondedBy}
                </span>
                <time>
                  {response.createdAt ? new Date(response.createdAt).toLocaleString() : ''}
                </time>
              </div>
              <p className="whitespace-pre-wrap text-sm mb-0">{response.message}</p>
            </article>
          ))}
        </div>
      ) : (
        <p className="crm-muted text-sm py-5">No case responses yet.</p>
      )}
      {canWrite && (
        <form className="space-y-3" onSubmit={add}>
          <label className="crm-label" htmlFor="case-response">
            Add a response to this case
          </label>
          <textarea
            id="case-response"
            className="crm-input"
            rows={4}
            value={message}
            required
            maxLength={10000}
            onChange={(event) => setMessage(event.target.value)}
          />
          <p className="crm-muted text-xs">
            This saves a case response. Email delivery is managed through your configured
            communication flows.
          </p>
          <div className="flex justify-end">
            <Button type="submit" variant="primary" disabled={saving || !message.trim()}>
              {saving ? 'Saving…' : 'Save response'}
            </Button>
          </div>
        </form>
      )}
    </section>
  );
}
