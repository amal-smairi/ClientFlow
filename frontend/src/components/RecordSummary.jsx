import { useState } from 'react';
import { AlignLeft } from 'lucide-react';
import { CRM_API, apiError } from '../services/api';
import { Button, ErrorMessage, Loading, Modal } from './ui/Primitives';
import IntelligenceOutput from './IntelligenceOutput';
export default function RecordSummary({ module, recordId }) {
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const summarize = async () => {
    setOpen(true);
    setLoading(true);
    setError('');
    setResult(null);
    try {
      setResult(
        (
          await CRM_API.post('/platform/intelligence/summary', {
            module,
            recordId: Number(recordId),
          })
        ).data,
      );
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  };
  return (
    <>
      <Button onClick={summarize}>
        <AlignLeft size={15} />
        Record summary
      </Button>
      <Modal open={open} onClose={() => setOpen(false)} title="Record summary">
        <p className="crm-muted text-sm">
          A deterministic summary of fields you can read. It does not change this record.
        </p>
        <ErrorMessage retry={summarize}>{error}</ErrorMessage>
        {loading ? (
          <Loading label="Summarizing readable record fields…" />
        ) : (
          <IntelligenceOutput result={result} />
        )}
      </Modal>
    </>
  );
}
