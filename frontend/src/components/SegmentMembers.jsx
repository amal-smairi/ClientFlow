import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CRM_API, apiError } from '../services/api';
import { Button, EmptyState, ErrorMessage, Loading } from './ui/Primitives';
import { useWorkspace } from '../context/WorkspaceContext';
import { formatValue, normalizePage, recordName } from '../lib/crm';
export default function SegmentMembers({ record }) {
  const { modules, organization } = useWorkspace();
  const source = modules.find((module) => module.key === record.module);
  const fields = (source?.fields || [])
    .filter(
      (field) => !['json', 'lineItems', 'lineitems', 'textarea', 'richtext'].includes(field.type),
    )
    .slice(0, 5);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const resolve = async (page = 0) => {
    setLoading(true);
    setError('');
    setResult(null);
    try {
      const response = await CRM_API.post('/platform/segments/' + record.id + '/resolve', {
        page,
        size: 25,
        fields: [...new Set(['id', ...fields.map((field) => field.key)])],
      });
      setResult(normalizePage(response.data, page, 25));
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  };
  return (
    <section className="crm-card overflow-hidden" aria-label="Live segment members">
      <div className="crm-panel">
        <div className="crm-toolbar justify-between">
          <h2 className="font-medium text-base m-0">Current matching records</h2>
          <Button
            variant="primary"
            disabled={loading || !source || record.configurationRestricted}
            onClick={() => resolve()}
          >
            Resolve segment
          </Button>
        </div>
        <p className="crm-muted text-sm mt-3 mb-0">
          Evaluate the saved conditions against current records and your current permissions. Source
          failures are shown as errors.
        </p>
        <ErrorMessage>{error}</ErrorMessage>
      </div>
      {loading ? (
        <Loading label="Resolving permitted source records…" />
      ) : result ? (
        result.content.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Record</th>
                  {fields.map((field) => (
                    <th key={field.key}>{field.label}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {result.content.map((row) => (
                  <tr key={row.id}>
                    <td>
                      <Link className="underline" to={'/dashboard/' + record.module + '/' + row.id}>
                        {recordName(row)}
                      </Link>
                    </td>
                    {fields.map((field) => (
                      <td key={field.key}>
                        {formatValue(
                          row[field.key],
                          { ...field, timeZone: organization?.timeZone },
                          row.currency || organization?.currency,
                        )}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            title="No matching accessible records"
            description="The segment resolved successfully without visible matches."
          />
        )
      ) : (
        !error && (
          <EmptyState
            title="Resolve this segment"
            description="Load actual source records when you need the current membership."
          />
        )
      )}
      {result && (
        <div className="crm-pagination">
          <span className="crm-muted text-xs">
            {result.totalElements} matches · Page {result.number + 1} of {result.totalPages}
          </span>
          <div className="crm-toolbar">
            <Button
              disabled={loading || result.number === 0}
              onClick={() => resolve(result.number - 1)}
            >
              Previous
            </Button>
            <Button
              disabled={loading || result.number + 1 >= result.totalPages}
              onClick={() => resolve(result.number + 1)}
            >
              Next
            </Button>
          </div>
        </div>
      )}
    </section>
  );
}
