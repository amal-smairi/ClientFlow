import { Link } from 'react-router-dom';
import { Badge } from './ui/Primitives';
import { titleCase } from '../lib/crm';

export default function IntelligenceOutput({ result }) {
  if (!result) return null;
  return (
    <section className="crm-card crm-panel space-y-4" aria-label="Assistance result">
      <div className="crm-toolbar justify-between">
        <h2 className="text-base font-medium m-0">Result</h2>
        <Badge>{titleCase(result.status)}</Badge>
      </div>
      {result.engine && <p className="crm-muted text-xs">Method version: {result.engine}</p>}
      {result.status === 'INSUFFICIENT_DATA' && (
        <div className="crm-notice" role="status">
          There is not enough permitted data for this calculation. {result.sampleCount ?? 0} usable
          records are available; at least {result.minimumSampleCount} are required.
        </div>
      )}
      {result.status === 'SANDBOX_VALIDATED' && (
        <div className="crm-notice" role="status">
          Sandbox request validated. No model output was generated and no external provider request
          was sent.
        </div>
      )}
      {result.status === 'UNKNOWN' && (
        <div className="crm-notice" role="status">
          The request outcome is unknown. Review the receipt before starting another request; it
          will not be retried automatically.
        </div>
      )}
      {result.status === 'PENDING' && (
        <p className="crm-muted">
          The request is pending. Refresh provider history to check its receipt.
        </p>
      )}
      {result.error && (
        <p role="alert" className="crm-muted text-sm">
          {result.error}
        </p>
      )}
      {result.text && (
        <p className="whitespace-pre-wrap break-words leading-relaxed m-0">{result.text}</p>
      )}
      {result.candidates && (
        <>
          <p className="crm-muted text-sm">
            Review these pattern matches before adding them to any CRM record.
          </p>
          <div className="grid md:grid-cols-3 gap-5">
            {Object.entries(result.candidates).map(([key, values]) => (
              <div key={key}>
                <h3 className="font-medium text-sm">{titleCase(key)}</h3>
                {values.length ? (
                  <ul className="space-y-2 pl-4 list-disc text-sm break-words">
                    {values.map((value, index) => (
                      <li key={index}>{value}</li>
                    ))}
                  </ul>
                ) : (
                  <p className="crm-muted text-sm">No candidates</p>
                )}
              </div>
            ))}
          </div>
        </>
      )}
      {result.score !== undefined && (
        <>
          <p className="font-serif text-4xl m-0">
            {result.score}
            <span className="crm-muted text-xl"> / 100</span>
          </p>
          <p className="crm-muted text-sm">
            Transparent rule baseline; this is not a learned probability.
          </p>
          {result.reasons?.length > 0 && (
            <ul className="list-disc pl-5 space-y-2 text-sm">
              {result.reasons.map((reason, index) => (
                <li key={index}>{typeof reason === 'string' ? reason : JSON.stringify(reason)}</li>
              ))}
            </ul>
          )}
        </>
      )}
      {result.probabilityPercent !== undefined && (
        <p className="font-serif text-3xl m-0">
          {Number(result.probabilityPercent).toLocaleString(undefined, {
            maximumFractionDigits: 2,
          })}
          % historical win rate
        </p>
      )}
      {result.won !== undefined && (
        <p className="crm-muted text-sm">
          {result.won} won · {result.lost} lost · {result.sampleCount} usable records
        </p>
      )}
      {result.scope && <p className="crm-muted text-xs">{result.scope}</p>}
      {Array.isArray(result.anomalies) &&
        (result.anomalies.length ? (
          <div className="crm-table-scroll">
            <table className="crm-table">
              <thead>
                <tr>
                  <th>Deal</th>
                  <th>Amount</th>
                  <th>Z-score</th>
                </tr>
              </thead>
              <tbody>
                {result.anomalies.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <Link to={'/dashboard/deals/' + item.id}>Deal #{item.id}</Link>
                    </td>
                    <td>
                      {item.value} {result.currency}
                    </td>
                    <td>{item.zScore}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="crm-muted">No values exceed the configured anomaly threshold.</p>
        ))}
      {result.method && <p className="crm-muted text-xs">{result.method}</p>}
      {result.id && (
        <p className="crm-muted text-xs break-all">
          Receipt {result.id}
          {result.mode ? ' · ' + result.mode : ''}
          {result.model ? ' · ' + result.model : ''} · Tokens: {result.inputTokens ?? 0} input,{' '}
          {result.outputTokens ?? 0} output
        </p>
      )}
    </section>
  );
}
