import { useState } from 'react';
import { ArrowDown, ArrowUp, Plus, X } from 'lucide-react';
import { Button, EmptyState, ErrorMessage, IconButton, Modal } from '../ui/Primitives';
import { HOME_COMPONENTS } from './homeModel';

export default function HomeLayoutEditor({
  components,
  saving,
  error,
  conflicted,
  onReload,
  onSave,
  onClose,
}) {
  const [draft, setDraft] = useState([...components]);
  const move = (index, direction) =>
    setDraft((previous) => {
      const next = [...previous];
      [next[index], next[index + direction]] = [next[index + direction], next[index]];
      return next;
    });
  const available = HOME_COMPONENTS.filter((component) => !draft.includes(component.id));
  return (
    <Modal open onClose={() => !saving && onClose()} title="Customize My Home" wide>
      <ErrorMessage>{error}</ErrorMessage>
      {conflicted && <Button onClick={onReload}>Reload saved layout</Button>}
      <p className="crm-muted text-sm">
        Choose and order real CRM components for your personal Home. Each component can appear once.
        This changes your layout without deleting CRM records.
      </p>
      <div className="grid md:grid-cols-2 gap-6">
        <section>
          <h3 className="font-medium text-sm mb-4">Your component order</h3>
          {draft.length ? (
            <ol className="space-y-3">
              {draft.map((id, index) => (
                <li key={id} className="crm-card p-4">
                  <div className="crm-toolbar justify-between">
                    <span className="font-medium text-sm">
                      {index + 1}. {HOME_COMPONENTS.find((component) => component.id === id)?.title}
                    </span>
                    <div className="flex gap-1">
                      <IconButton
                        label={'Move ' + id + ' up'}
                        disabled={saving || index === 0}
                        onClick={() => move(index, -1)}
                      >
                        <ArrowUp size={15} />
                      </IconButton>
                      <IconButton
                        label={'Move ' + id + ' down'}
                        disabled={saving || index === draft.length - 1}
                        onClick={() => move(index, 1)}
                      >
                        <ArrowDown size={15} />
                      </IconButton>
                      <IconButton
                        label={'Remove ' + id + ' component'}
                        disabled={saving}
                        onClick={() =>
                          setDraft((previous) => previous.filter((value) => value !== id))
                        }
                      >
                        <X size={15} />
                      </IconButton>
                    </div>
                  </div>
                </li>
              ))}
            </ol>
          ) : (
            <EmptyState
              title="Start with a component"
              description="Add the CRM information you want to see here."
            />
          )}
        </section>
        <section>
          <h3 className="font-medium text-sm mb-4">Available components</h3>
          <div className="space-y-3">
            {available.map((component) => (
              <div className="crm-card p-4" key={component.id}>
                <h4 className="text-sm font-medium mb-2">{component.title}</h4>
                <p className="crm-muted text-xs mb-4">{component.description}</p>
                <Button
                  disabled={saving}
                  onClick={() => setDraft((previous) => [...previous, component.id])}
                >
                  <Plus size={14} />
                  Add {component.title}
                </Button>
              </div>
            ))}
            {!available.length && (
              <p className="crm-muted text-sm">
                All available components are already on your Home.
              </p>
            )}
          </div>
        </section>
      </div>
      <div className="crm-toolbar justify-end mt-6">
        <Button onClick={onClose} disabled={saving}>
          Cancel
        </Button>
        <Button variant="primary" onClick={() => onSave(draft)} disabled={saving || conflicted}>
          {saving ? 'Saving layout…' : 'Save personal layout'}
        </Button>
      </div>
    </Modal>
  );
}
