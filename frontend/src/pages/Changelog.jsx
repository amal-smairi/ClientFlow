import PageLayout from '../components/PageLayout';
import { Badge, Button } from '../components/ui/Primitives';
const changes = [
  [
    'Workspace foundation',
    'Unified navigation and theme',
    'A shared 240px navigation sidebar, compact top bar, responsive drawer, and consistent controls bring the workspace together.',
  ],
  [
    'Customer records',
    'Accounts and Contacts',
    'People and companies have separate pages, with canonical record links and a coordinated lead conversion operation.',
  ],
  [
    'Connections',
    'Visible delivery states',
    'Connections distinguish disconnected providers, sandbox tests, and live receipts. A switch no longer implies that a provider is connected.',
  ],
  [
    'Public website',
    'Working routes and inquiry feedback',
    'The read-only demo, searchable guides, public filters, and contact inquiry form provide clear destinations and saved-request feedback.',
  ],
];
export default function Changelog() {
  return (
    <PageLayout
      title="A clearer view of what changes."
      description="Implementation notes for the current workspace update. Deployment and acceptance depend on your environment’s verification."
    >
      <div className="max-w-3xl space-y-6">
        {changes.map(([area, title, description]) => (
          <article key={title} className="crm-card crm-panel">
            <Badge>{area}</Badge>
            <h2 className="font-serif text-2xl my-4">{title}</h2>
            <p className="crm-muted leading-7">{description}</p>
          </article>
        ))}
      </div>
      <div className="mt-9">
        <Button to="/docs">Read the guides</Button>
      </div>
    </PageLayout>
  );
}
