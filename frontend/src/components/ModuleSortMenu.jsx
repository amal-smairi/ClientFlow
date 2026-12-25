import { useState } from 'react';
import { ArrowUpDown } from 'lucide-react';
import { Button, Modal } from './ui/Primitives';
import { moduleSortFields } from '../lib/moduleViewState';

export default function ModuleSortMenu({ fields, sort, onApply }) {
  const [open, setOpen] = useState(false);
  const [draft, setDraft] = useState(sort);
  const [field, direction] = draft.split(',');
  return (
    <>
      <Button
        onClick={() => {
          setDraft(sort);
          setOpen(true);
        }}
      >
        <ArrowUpDown size={15} />
        Sort
      </Button>
      <Modal open={open} onClose={() => setOpen(false)} title="Sort records">
        <div className="space-y-4">
          <label className="crm-label">
            Sort field
            <select
              className="crm-input mt-2"
              value={field}
              onChange={(event) => setDraft(event.target.value + ',' + direction)}
            >
              {moduleSortFields(fields).map((item) => (
                <option key={item.key} value={item.key}>
                  {item.label}
                </option>
              ))}
            </select>
          </label>
          <label className="crm-label">
            Sort direction
            <select
              className="crm-input mt-2"
              value={direction}
              onChange={(event) => setDraft(field + ',' + event.target.value)}
            >
              <option value="asc">Ascending</option>
              <option value="desc">Descending</option>
            </select>
          </label>
          <div className="crm-toolbar justify-end">
            <Button onClick={() => setOpen(false)}>Cancel</Button>
            <Button
              variant="primary"
              onClick={() => {
                onApply(draft);
                setOpen(false);
              }}
            >
              Apply sort
            </Button>
          </div>
        </div>
      </Modal>
    </>
  );
}
