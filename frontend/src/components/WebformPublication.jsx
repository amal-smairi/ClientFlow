import { useCallback, useEffect, useState } from 'react';
import { ExternalLink, RefreshCw } from 'lucide-react';
import { Link } from 'react-router-dom';
import { CRM_API, apiError } from '../services/api';
import { Badge, Button, EmptyState, ErrorMessage, Loading, Modal } from './ui/Primitives';
import { displayDateTime } from '../lib/dates';
import { normalizePage, titleCase } from '../lib/crm';
import { useWorkspace } from '../context/WorkspaceContext';
export default function WebformPublication({ record, onChanged }) {
  const { organization } = useWorkspace();
  const base = '/platform/webforms/' + record.id;
  const [publication, setPublication] = useState(record);
  const [page, setPage] = useState(0);
  const [submissions, setSubmissions] = useState({ content: [], totalPages: 1, totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [versions, setVersions] = useState(null);
  const [retry, setRetry] = useState(null);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    const responses = await Promise.allSettled([
      CRM_API.get(base),
      CRM_API.get(base + '/submissions', { params: { page, size: 20 } }),
    ]);
    if (responses[0].status === 'fulfilled') setPublication(responses[0].value.data);
    if (responses[1].status === 'fulfilled')
      setSubmissions(normalizePage(responses[1].value.data, page, 20));
    const failed = responses.filter((item) => item.status === 'rejected');
    if (failed.length) setError(failed.map((item) => apiError(item.reason)).join(' '));
    setLoading(false);
  }, [base, page]);
  useEffect(() => {
    load();
  }, [load, record.version]);
  const mutate = async (action) => {
    setBusy(true);
    setError('');
    try {
      const response = await CRM_API.post(base + '/' + action, { version: publication.version });
      setPublication(response.data);
      setNotice(
        action === 'publish'
          ? 'The current draft was published as a frozen public form version.'
          : 'Public submissions are disabled for this form.',
      );
      await load();
      onChanged?.();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const history = async () => {
    setBusy(true);
    setError('');
    try {
      const response = await CRM_API.get(base + '/versions');
      setVersions(normalizePage(response.data).content);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const retrySubmission = async () => {
    setBusy(true);
    setError('');
    try {
      await CRM_API.post(base + '/submissions/' + encodeURIComponent(retry.receipt) + '/retry');
      setRetry(null);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setBusy(false);
    }
  };
  const url = /^\/forms\/[A-Za-z0-9_-]{43}$/.test(publication.publicUrl || '')
    ? publication.publicUrl
    : '';
  return (
    <section className="crm-card overflow-hidden" aria-label="Webform publication and submissions">
      <div className="crm-panel space-y-4">
        <div className="crm-toolbar justify-between">
          <h2 className="font-medium text-base m-0">Publication & submissions</h2>
          <Button onClick={load}>
            <RefreshCw size={14} />
            Refresh
          </Button>
        </div>
        <ErrorMessage retry={load}>{error}</ErrorMessage>
        {notice && (
          <div className="crm-notice" role="status">
            {notice}
          </div>
        )}
        <div className="crm-toolbar">
          <Badge>{publication.enabled ? 'Accepting submissions' : 'Disabled'}</Badge>
          <Badge>Published version {publication.publishedVersion || 0}</Badge>
          {publication.hasUnpublishedChanges && <Badge accent>Unpublished draft changes</Badge>}
        </div>
        <p className="crm-muted text-sm">
          Draft edits do not change the public form until you publish. Every accepted submission
          retains the version and publisher used when it was received.
        </p>
        <div className="crm-toolbar">
          <Button variant="primary" onClick={() => mutate('publish')} disabled={busy}>
            Publish current draft
          </Button>
          <Button onClick={() => mutate('disable')} disabled={busy || !publication.enabled}>
            Disable public form
          </Button>
          <Button onClick={history} disabled={busy}>
            Published versions
          </Button>
          {url && (
            <Button to={url} target="_blank" rel="noopener noreferrer">
              Open public form
              <ExternalLink size={14} />
            </Button>
          )}
        </div>
        {url && (
          <div>
            <label className="crm-label" htmlFor={'public-form-link-' + record.id}>
              Shareable form link
            </label>
            <input
              id={'public-form-link-' + record.id}
              className="crm-input"
              value={window.location.origin + url}
              readOnly
              onFocus={(event) => event.target.select()}
            />
          </div>
        )}
      </div>
      {loading ? (
        <Loading label="Loading submitted requests…" />
      ) : submissions.content.length ? (
        <div className="crm-table-scroll">
          <table className="crm-table">
            <thead>
              <tr>
                <th>Received</th>
                <th>Submission</th>
                <th>Status</th>
                <th>Source record</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {submissions.content.map((item) => (
                <tr key={item.receipt}>
                  <td>
                    {displayDateTime(item.createdAt, organization?.timeZone)}
                    <p className="crm-muted text-xs m-0">Version {item.publishedVersion}</p>
                  </td>
                  <td>
                    <details>
                      <summary className="cursor-pointer text-xs">{item.receipt}</summary>
                      <pre className="text-xs whitespace-pre-wrap max-w-sm break-words">
                        {JSON.stringify(item.values, null, 2)}
                      </pre>
                    </details>
                  </td>
                  <td>
                    <Badge>{titleCase(item.status)}</Badge>
                    {item.errorMessage && (
                      <p className="crm-muted text-xs max-w-xs whitespace-normal mt-2">
                        {item.errorMessage}
                      </p>
                    )}
                  </td>
                  <td>
                    {item.sourceRecordId ? (
                      <Link
                        to={
                          '/dashboard/' +
                          (item.sourceModule === 'tickets' ? 'cases' : item.sourceModule) +
                          '/' +
                          item.sourceRecordId
                        }
                        className="underline"
                      >
                        Record #{item.sourceRecordId}
                      </Link>
                    ) : (
                      'Not confirmed'
                    )}
                  </td>
                  <td>
                    {['BLOCKED', 'UNKNOWN', 'FAILED'].includes(item.status) && (
                      <Button disabled={busy} onClick={() => setRetry(item)}>
                        Review & retry
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        !error && (
          <EmptyState
            title="No submissions yet"
            description="Publish the form and share its public link to receive real requests."
          />
        )
      )}
      <div className="crm-pagination">
        <span className="crm-muted text-xs">
          {submissions.totalElements} submissions · Page {page + 1} of {submissions.totalPages}
        </span>
        <div className="crm-toolbar">
          <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
            Previous
          </Button>
          <Button
            disabled={page + 1 >= submissions.totalPages}
            onClick={() => setPage((value) => value + 1)}
          >
            Next
          </Button>
        </div>
      </div>
      <Modal
        open={versions !== null}
        onClose={() => setVersions(null)}
        title="Published form versions"
        wide
      >
        <div className="space-y-4">
          {versions?.length ? (
            versions.map((version) => (
              <section className="crm-card crm-panel" key={version.publishedVersion}>
                <h3 className="font-medium text-base">
                  Version {version.publishedVersion} · {version.snapshot?.name}
                </h3>
                <p className="crm-muted text-xs">
                  {displayDateTime(version.createdAt, organization?.timeZone)} · Publisher #
                  {version.publisherId}
                </p>
                <p className="text-sm">
                  Fields:{' '}
                  {version.snapshot?.fields?.inputs
                    ?.map((input) => input.label || input.key)
                    .join(', ')}
                </p>
                <p className="crm-muted text-sm mb-0">{version.snapshot?.fields?.consentText}</p>
              </section>
            ))
          ) : (
            <p className="crm-muted">No published snapshots.</p>
          )}
        </div>
      </Modal>
      <Modal
        open={Boolean(retry)}
        onClose={() => !busy && setRetry(null)}
        title="Retry the original submission"
      >
        <ErrorMessage>{error}</ErrorMessage>
        <p className="crm-muted">
          The original publisher, request identity, and submitted values will be reused.{' '}
          {retry?.status === 'UNKNOWN'
            ? 'The previous outcome is unknown; review the source before retrying.'
            : 'Current access and source validation will be checked again.'}
        </p>
        <div className="crm-toolbar justify-end">
          <Button onClick={() => setRetry(null)} disabled={busy}>
            Cancel
          </Button>
          <Button variant="primary" onClick={retrySubmission} disabled={busy}>
            Retry submission
          </Button>
        </div>
      </Modal>
    </section>
  );
}
