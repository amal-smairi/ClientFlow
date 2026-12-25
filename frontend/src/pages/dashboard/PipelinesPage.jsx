import { useCallback, useEffect, useState } from 'react';
import { Plus, RefreshCw, ArrowUp, ArrowDown, Trash2, Pencil } from 'lucide-react';
import { CRM_API, apiError } from '../../services/api';
import { useWorkspace } from '../../context/WorkspaceContext';
import {
  Badge,
  Button,
  EmptyState,
  ErrorMessage,
  IconButton,
  Loading,
  Modal,
  PageHeader,
} from '../../components/ui/Primitives';
import { isAdmin } from '../../lib/crm';

export default function PipelinesPage() {
  const { user } = useWorkspace();
  const [pipelines, setPipelines] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(undefined);
  const [name, setName] = useState('');
  const [stages, setStages] = useState([]);
  const [saving, setSaving] = useState(false);
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const result = (await CRM_API.get('/pipelines')).data;
      setPipelines(Array.isArray(result) ? result : result.content || []);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  const open = (pipeline) => {
    setEditing(pipeline || null);
    setName(pipeline?.name || '');
    setStages(pipeline?.stages ? pipeline.stages.map((stage) => ({ ...stage })) : []);
    setError('');
  };
  const changeStage = (index, key, value) =>
    setStages((previous) =>
      previous.map((stage, itemIndex) =>
        index === itemIndex ? { ...stage, [key]: value } : stage,
      ),
    );
  const move = (index, direction) =>
    setStages((previous) => {
      const next = [...previous];
      [next[index], next[index + direction]] = [next[index + direction], next[index]];
      return next;
    });
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const ordered = stages.map((stage, index) => ({
        ...stage,
        probability: Number(stage.probability),
        position: index,
      }));
      if (editing?.id) {
        await CRM_API.put('/pipelines/' + editing.id, { name });
        await CRM_API.put('/pipelines/' + editing.id + '/stages', { stages: ordered });
      } else
        await CRM_API.post('/pipelines', { name, ...(stages.length ? { stages: ordered } : {}) });
      setEditing(undefined);
      await load();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <div className="crm-page">
      <PageHeader
        title="Give every opportunity a clear path."
        description="Configure named pipelines and the stages used by your deals."
      >
        <Button onClick={load}>
          <RefreshCw size={15} />
          Refresh
        </Button>
        {isAdmin(user) && (
          <Button variant="primary" onClick={() => open(null)}>
            <Plus size={15} />
            New pipeline
          </Button>
        )}
      </PageHeader>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {loading ? (
        <Loading />
      ) : pipelines.length ? (
        <div className="space-y-5">
          {pipelines.map((pipeline) => (
            <section className="crm-card crm-panel" key={pipeline.id}>
              <div className="flex justify-between items-center mb-5 gap-4">
                <h2 className="text-base font-medium mb-0">{pipeline.name}</h2>
                {isAdmin(user) && (
                  <Button onClick={() => open(pipeline)}>
                    <Pencil size={14} />
                    Edit pipeline
                  </Button>
                )}
              </div>
              <div className="flex items-stretch gap-3 overflow-x-auto pb-1">
                {(pipeline.stages || []).map((stage) => (
                  <div
                    className="rounded-2xl p-4 min-w-[150px] flex-1"
                    key={stage.code}
                    style={{
                      background: stage.won ? 'var(--crm-accent)' : 'var(--crm-surface)',
                      color: stage.won ? 'var(--crm-accent-text)' : 'var(--crm-text)',
                    }}
                  >
                    <p className="font-medium text-sm mb-2">{stage.label}</p>
                    <p className="crm-muted text-xs mb-3">{stage.probability}% probability</p>
                    {stage.closed && <Badge>{stage.won ? 'Closed won' : 'Closed lost'}</Badge>}
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>
      ) : (
        <div className="crm-card">
          <EmptyState
            title="No pipelines configured"
            description="Create a pipeline with the standard sales stages, then adapt it to your process."
          />
        </div>
      )}
      <Modal
        open={editing !== undefined}
        onClose={() => !saving && setEditing(undefined)}
        title={editing?.id ? 'Edit pipeline' : 'Create pipeline'}
        wide
      >
        <form onSubmit={save} className="space-y-5">
          <ErrorMessage>{error}</ErrorMessage>
          <div>
            <label className="crm-label" htmlFor="pipeline-name">
              Pipeline name *
            </label>
            <input
              id="pipeline-name"
              className="crm-input"
              required
              maxLength={100}
              value={name}
              onChange={(event) => setName(event.target.value)}
            />
          </div>
          {!editing && stages.length === 0 && (
            <p className="crm-muted text-sm">
              Your new pipeline starts with the standard New, Qualified, Proposal, Negotiation,
              Closed won, and Closed lost stages.
            </p>
          )}
          {stages.length > 0 && (
            <div className="crm-table-scroll">
              <table className="crm-table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Label</th>
                    <th>Probability %</th>
                    <th>Closed</th>
                    <th>Won</th>
                    <th>
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {stages.map((stage, index) => (
                    <tr key={index}>
                      <td>
                        <input
                          className="crm-input min-w-[130px]"
                          aria-label={'Stage ' + (index + 1) + ' code'}
                          required
                          pattern="[A-Z][A-Z0-9_]*"
                          value={stage.code}
                          onChange={(event) =>
                            changeStage(
                              index,
                              'code',
                              event.target.value.toUpperCase().replace(/ /g, '_'),
                            )
                          }
                        />
                      </td>
                      <td>
                        <input
                          className="crm-input min-w-[140px]"
                          aria-label={'Stage ' + (index + 1) + ' label'}
                          required
                          value={stage.label}
                          onChange={(event) => changeStage(index, 'label', event.target.value)}
                        />
                      </td>
                      <td>
                        <input
                          className="crm-input min-w-[90px]"
                          aria-label={'Stage ' + (index + 1) + ' probability'}
                          required
                          type="number"
                          min="0"
                          max="100"
                          value={stage.probability}
                          onChange={(event) =>
                            changeStage(index, 'probability', event.target.value)
                          }
                        />
                      </td>
                      <td>
                        <input
                          type="checkbox"
                          aria-label={'Stage ' + (index + 1) + ' is closed'}
                          checked={Boolean(stage.closed)}
                          onChange={(event) => changeStage(index, 'closed', event.target.checked)}
                        />
                      </td>
                      <td>
                        <input
                          type="checkbox"
                          aria-label={'Stage ' + (index + 1) + ' is won'}
                          checked={Boolean(stage.won)}
                          onChange={(event) => changeStage(index, 'won', event.target.checked)}
                        />
                      </td>
                      <td>
                        <div className="crm-toolbar">
                          <IconButton
                            label="Move stage earlier"
                            disabled={index === 0}
                            onClick={() => move(index, -1)}
                          >
                            <ArrowUp size={14} />
                          </IconButton>
                          <IconButton
                            label="Move stage later"
                            disabled={index === stages.length - 1}
                            onClick={() => move(index, 1)}
                          >
                            <ArrowDown size={14} />
                          </IconButton>
                          <IconButton
                            label="Remove stage"
                            onClick={() =>
                              setStages((previous) =>
                                previous.filter((_, itemIndex) => itemIndex !== index),
                              )
                            }
                          >
                            <Trash2 size={14} />
                          </IconButton>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {stages.length > 0 && (
            <Button
              onClick={() =>
                setStages((previous) => [
                  ...previous,
                  {
                    code: '',
                    label: '',
                    probability: 0,
                    closed: false,
                    won: false,
                    position: previous.length,
                  },
                ])
              }
            >
              <Plus size={14} />
              Add stage
            </Button>
          )}
          <div className="flex justify-end gap-3">
            <Button onClick={() => setEditing(undefined)} disabled={saving}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" disabled={saving}>
              {saving ? 'Saving…' : 'Save pipeline'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
