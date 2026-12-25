import { useCallback, useEffect, useState } from 'react';
import { Plus, Tags } from 'lucide-react';
import { CRM_API, apiError } from '../services/api';
import { Badge, Button, ErrorMessage, Loading, Modal } from './ui/Primitives';
const dot = (color) => (/^#[0-9a-f]{6}$/i.test(color || '') ? color : '#777b86');
export default function RecordTags({ module, record, canWrite }) {
  const [tags, setTags] = useState([]);
  const [catalog, setCatalog] = useState([]);
  const [selected, setSelected] = useState([]);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [name, setName] = useState('');
  const [color, setColor] = useState('#777b86');
  const base = '/platform/records/' + module.key + '/' + record.id + '/tags';
  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = (await CRM_API.get(base)).data;
      setTags(Array.isArray(data) ? data : data.content || []);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setLoading(false);
    }
  }, [base]);
  useEffect(() => {
    load();
  }, [load]);
  const manage = async () => {
    setOpen(true);
    setError('');
    setSelected(tags.map((tag) => tag.id));
    try {
      const data = (await CRM_API.get('/platform/tags', { params: { module: module.key } })).data;
      setCatalog(Array.isArray(data) ? data : data.content || []);
    } catch (failure) {
      setError(apiError(failure));
    }
  };
  const create = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      const tag = (
        await CRM_API.post('/platform/tags', { module: module.key, name: name.trim(), color })
      ).data;
      setCatalog((previous) => [...previous.filter((item) => item.id !== tag.id), tag]);
      setSelected((previous) =>
        previous.length < 10 ? [...new Set([...previous, tag.id])] : previous,
      );
      setName('');
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  const save = async () => {
    setSaving(true);
    setError('');
    try {
      const data = (await CRM_API.put(base, { tagIds: selected })).data;
      setTags(Array.isArray(data) ? data : data.content || []);
      setOpen(false);
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setSaving(false);
    }
  };
  return (
    <section className="crm-card crm-panel">
      <div className="crm-toolbar justify-between mb-3">
        <h2 className="font-medium text-base m-0 flex gap-2 items-center">
          <Tags size={17} />
          Tags
        </h2>
        {canWrite && (
          <Button onClick={manage}>
            <Plus size={14} />
            Manage tags
          </Button>
        )}
      </div>
      <ErrorMessage retry={load}>{error}</ErrorMessage>
      {loading ? (
        <Loading label="Loading record tags…" />
      ) : tags.length ? (
        <div className="crm-toolbar">
          {tags.map((tag) => (
            <Badge key={tag.id}>
              <span
                className="w-2 h-2 rounded-full"
                aria-hidden="true"
                style={{ backgroundColor: dot(tag.color) }}
              />
              {tag.name}
            </Badge>
          ))}
        </div>
      ) : (
        <p className="crm-muted text-sm mb-0">No tags on this record.</p>
      )}
      <Modal open={open} onClose={() => !saving && setOpen(false)} title="Manage record tags">
        <ErrorMessage>{error}</ErrorMessage>
        <p className="crm-muted text-sm">
          Select up to ten tags. The label remains readable independently of its color.
        </p>
        <div className="space-y-3 max-h-64 overflow-auto mb-6">
          {catalog.map((tag) => (
            <label className="flex items-center gap-3 text-sm" key={tag.id}>
              <input
                type="checkbox"
                checked={selected.includes(tag.id)}
                disabled={saving || (!selected.includes(tag.id) && selected.length >= 10)}
                onChange={(event) =>
                  setSelected((previous) =>
                    event.target.checked
                      ? [...previous, tag.id]
                      : previous.filter((id) => id !== tag.id),
                  )
                }
              />
              <span
                className="w-2 h-2 rounded-full"
                aria-hidden="true"
                style={{ backgroundColor: dot(tag.color) }}
              />
              {tag.name}
            </label>
          ))}
        </div>
        <form
          className="crm-toolbar border-t pt-5"
          style={{ borderColor: 'var(--crm-border)' }}
          onSubmit={create}
        >
          <label className="flex-1">
            <span className="sr-only">New tag name</span>
            <input
              className="crm-input"
              value={name}
              required
              maxLength={60}
              placeholder="New tag name"
              onChange={(event) => setName(event.target.value)}
            />
          </label>
          <label>
            <span className="sr-only">New tag color</span>
            <input
              type="color"
              className="w-10 h-10 rounded-xl border"
              style={{ borderColor: 'var(--crm-border)' }}
              value={color}
              onChange={(event) => setColor(event.target.value)}
            />
          </label>
          <Button type="submit" disabled={saving || !name.trim() || catalog.length >= 100}>
            Create tag
          </Button>
        </form>
        <div className="flex justify-end gap-3 mt-6">
          <Button onClick={() => setOpen(false)} disabled={saving}>
            Cancel
          </Button>
          <Button variant="primary" onClick={save} disabled={saving}>
            {saving ? 'Saving…' : 'Save tags'}
          </Button>
        </div>
      </Modal>
    </section>
  );
}
