import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  Search,
  Download,
  ChevronRight,
  Users,
  Briefcase,
  UserPlus,
} from 'lucide-react';
import { Badge, Button, Modal } from '../components/ui/Primitives';
import { csvText, downloadText } from '../lib/crm';
import '../design/public.css';

const sample = {
  leads: {
    label: 'Leads',
    Icon: UserPlus,
    fields: [
      { key: 'name', label: 'Lead name' },
      { key: 'company', label: 'Company' },
      { key: 'email', label: 'Email' },
      { key: 'status', label: 'Status' },
    ],
    rows: [
      {
        id: 1,
        name: 'Asha Rao (Sample)',
        company: 'Northstar Studio',
        email: 'asha@example.invalid',
        status: 'Qualified',
      },
      {
        id: 2,
        name: 'Sam Williams (Sample)',
        company: 'The Paper Company',
        email: 'sam@example.invalid',
        status: 'Contacted',
      },
      {
        id: 3,
        name: 'Maya Shah (Sample)',
        company: 'Harbor Design',
        email: 'maya@example.invalid',
        status: 'New',
      },
    ],
  },
  contacts: {
    label: 'Contacts',
    Icon: Users,
    fields: [
      { key: 'name', label: 'Contact name' },
      { key: 'company', label: 'Account' },
      { key: 'email', label: 'Email' },
      { key: 'owner', label: 'Owner' },
    ],
    rows: [
      {
        id: 1,
        name: 'Leena Patel (Sample)',
        company: 'Northstar Studio',
        email: 'leena@example.invalid',
        owner: 'Your team',
      },
      {
        id: 2,
        name: 'Alex Chen (Sample)',
        company: 'Harbor Design',
        email: 'alex@example.invalid',
        owner: 'Your team',
      },
    ],
  },
  deals: {
    label: 'Deals',
    Icon: Briefcase,
    fields: [
      { key: 'name', label: 'Deal name' },
      { key: 'company', label: 'Account' },
      { key: 'amount', label: 'Amount' },
      { key: 'stage', label: 'Stage' },
    ],
    rows: [
      {
        id: 1,
        name: 'Studio workspace',
        company: 'Northstar Studio',
        amount: '₹2,40,000',
        stage: 'Proposal',
      },
      {
        id: 2,
        name: 'Design partnership',
        company: 'Harbor Design',
        amount: '₹1,80,000',
        stage: 'Negotiation',
      },
      {
        id: 3,
        name: 'Team onboarding',
        company: 'The Paper Company',
        amount: '₹95,000',
        stage: 'Qualified',
      },
    ],
  },
};
export default function DemoPage() {
  const [key, setKey] = useState('leads');
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState(null);
  const module = sample[key];
  const rows = useMemo(
    () =>
      module.rows.filter((row) =>
        Object.values(row).join(' ').toLowerCase().includes(query.toLowerCase()),
      ),
    [module, query],
  );
  return (
    <div
      className="min-h-screen"
      style={{ background: 'var(--crm-canvas)', color: 'var(--crm-text)' }}
    >
      <div
        className="px-5 sm:px-8 py-3 flex justify-between items-center gap-3 flex-wrap"
        style={{ background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }}
      >
        <span className="text-sm">
          <strong className="font-medium">Sample workspace.</strong> Explore an isolated, read-only
          demonstration.
        </span>
        <Link to="/signup" className="text-xs underline">
          Set up your company
        </Link>
      </div>
      <div className="flex min-h-[calc(100dvh-48px)]">
        <aside
          className="w-[200px] hidden md:flex flex-col p-4 border-r"
          style={{ borderColor: 'var(--crm-border)', background: 'var(--crm-surface)' }}
        >
          <Link to="/" className="flex items-center gap-2 font-medium text-inherit mb-10">
            CRM
          </Link>
          <p className="crm-muted text-xs uppercase tracking-wider mb-3">Sales</p>
          {Object.entries(sample).map(([moduleKey, item]) => {
            const Icon = item.Icon;
            return (
              <button
                type="button"
                key={moduleKey}
                onClick={() => {
                  setKey(moduleKey);
                  setQuery('');
                }}
                className="flex items-center gap-3 rounded-xl px-3 py-3 text-sm mb-1 text-left"
                style={{
                  background: key === moduleKey ? 'var(--crm-accent)' : 'transparent',
                  color: key === moduleKey ? 'var(--crm-accent-text)' : 'var(--crm-muted)',
                }}
              >
                <Icon size={17} />
                {item.label}
              </button>
            );
          })}
          <Link to="/" className="flex items-center gap-2 crm-muted text-sm mt-auto py-5">
            <ArrowLeft size={14} />
            Back to website
          </Link>
        </aside>
        <main className="flex-1 min-w-0 p-5 sm:p-8">
          <div className="crm-page-header mb-7">
            <div>
              <p className="crm-muted text-xs mb-3">Sample workspace / Sales</p>
              <h1 className="crm-heading">{module.label}</h1>
            </div>
            <Badge>Read only</Badge>
          </div>
          <div className="flex gap-2 md:hidden mb-5">
            {Object.entries(sample).map(([moduleKey, item]) => (
              <Button
                key={moduleKey}
                variant={key === moduleKey ? 'primary' : 'secondary'}
                onClick={() => {
                  setKey(moduleKey);
                  setQuery('');
                }}
              >
                {item.label}
              </Button>
            ))}
          </div>
          <section className="crm-card overflow-hidden">
            <div className="p-4 flex flex-wrap items-center justify-between gap-3">
              <div className="relative">
                <Search size={15} className="absolute top-3 left-3 crm-muted" />
                <input
                  className="crm-input pl-9"
                  aria-label="Search sample records"
                  placeholder="Search sample records…"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                />
              </div>
              <Button
                onClick={() =>
                  downloadText(csvText(rows, module.fields), 'crm-sample-' + key + '.csv')
                }
                disabled={!rows.length}
              >
                <Download size={15} />
                Export sample
              </Button>
            </div>
            <div className="crm-table-scroll">
              <table className="crm-table">
                <thead>
                  <tr>
                    {module.fields.map((field) => (
                      <th key={field.key}>{field.label}</th>
                    ))}
                    <th>
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((row) => (
                    <tr key={row.id}>
                      {module.fields.map((field, index) => (
                        <td key={field.key}>
                          {index === 0 ? (
                            <button
                              type="button"
                              className="font-medium hover:underline"
                              onClick={() => setSelected(row)}
                            >
                              {row[field.key]}
                            </button>
                          ) : ['status', 'stage'].includes(field.key) ? (
                            <Badge>{row[field.key]}</Badge>
                          ) : (
                            row[field.key]
                          )}
                        </td>
                      ))}
                      <td>
                        <button
                          type="button"
                          className="crm-icon-button"
                          aria-label={'View ' + row.name}
                          onClick={() => setSelected(row)}
                        >
                          <ChevronRight size={16} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {!rows.length && <p className="crm-empty">No matching sample records.</p>}
            <div className="crm-pagination">
              <span className="crm-muted text-xs">{rows.length} sample records</span>
              <span className="crm-muted text-xs">Changes are disabled in the demo</span>
            </div>
          </section>
          <div className="text-center mt-12">
            <h2 className="font-serif text-3xl mb-4">Bring your own relationships.</h2>
            <p className="crm-muted mb-6">
              Set up a company workspace to create and manage real CRM records.
            </p>
            <Button to="/signup" variant="primary">
              Get started
            </Button>
          </div>
        </main>
      </div>
      <Modal
        open={Boolean(selected)}
        onClose={() => setSelected(null)}
        title={selected?.name || 'Sample record'}
      >
        <dl className="space-y-4">
          {module.fields.map((field) => (
            <div key={field.key}>
              <dt className="crm-muted text-xs mb-1">{field.label}</dt>
              <dd className="m-0">{selected?.[field.key]}</dd>
            </div>
          ))}
        </dl>
        <p className="crm-notice text-sm mt-6 mb-0">
          This is sample data. Create a workspace to manage your own records.
        </p>
      </Modal>
    </div>
  );
}
