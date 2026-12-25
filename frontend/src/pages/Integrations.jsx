import { useState } from 'react';
import { Mail, Webhook, Calendar, MessageSquare, Phone, Sparkles } from 'lucide-react';
import PageLayout from '../components/PageLayout';
import { Badge, Button, EmptyState } from '../components/ui/Primitives';
const providers = [
  {
    name: 'Email / SMTP',
    category: 'Communication',
    icon: Mail,
    status: 'Sandbox available',
    description:
      'Test an email delivery flow and review its receipt before configuring a live account.',
  },
  {
    name: 'Webhooks',
    category: 'Automation',
    icon: Webhook,
    status: 'Sandbox available',
    description:
      'Test event delivery with a local sandbox. Live destinations require an approved server configuration.',
  },
  {
    name: 'Google Calendar',
    category: 'Productivity',
    icon: Calendar,
    status: 'Planned',
    description: 'Calendar connection is listed in the workspace; its provider adapter is pending.',
  },
  {
    name: 'Microsoft Calendar',
    category: 'Productivity',
    icon: Calendar,
    status: 'Planned',
    description:
      'Microsoft calendar synchronization requires a provider adapter and account authorization.',
  },
  {
    name: 'WhatsApp',
    category: 'Communication',
    icon: MessageSquare,
    status: 'Planned',
    description:
      'Business messaging requires a configured provider connection and delivery callbacks.',
  },
  {
    name: 'Telephony',
    category: 'Communication',
    icon: Phone,
    status: 'Planned',
    description: 'Calling and recording require a configured telephony provider.',
  },
  {
    name: 'AI provider',
    category: 'Assistance',
    icon: Sparkles,
    status: 'Planned',
    description: 'AI assistance requires a configured model provider and permission checks.',
  },
];
export default function Integrations() {
  const [category, setCategory] = useState('All');
  const [query, setQuery] = useState('');
  const results = providers.filter(
    (provider) =>
      (category === 'All' || provider.category === category) &&
      (provider.name + ' ' + provider.description).toLowerCase().includes(query.toLowerCase()),
  );
  return (
    <PageLayout
      title="Connections, with clear expectations."
      description="Explore the available sandbox flows and planned providers. Your workspace shows the actual saved connection and delivery state."
    >
      <div className="crm-toolbar mb-8">
        <label className="flex-1 max-w-lg">
          <span className="sr-only">Search connections</span>
          <input
            className="crm-input"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search connections"
          />
        </label>
        <label>
          <span className="sr-only">Connection category</span>
          <select
            className="crm-select"
            value={category}
            onChange={(event) => setCategory(event.target.value)}
          >
            {['All', ...new Set(providers.map((provider) => provider.category))].map((value) => (
              <option key={value}>{value}</option>
            ))}
          </select>
        </label>
      </div>
      <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-5">
        {results.map(({ name, category: group, icon: Icon, status, description }) => (
          <article className="crm-card crm-panel" key={name}>
            <Icon size={26} />
            <p className="crm-public-eyebrow mt-5">{group}</p>
            <h2 className="font-serif text-2xl mb-3">{name}</h2>
            <Badge accent={status === 'Sandbox available'}>{status}</Badge>
            <p className="crm-muted my-5">{description}</p>
            <Button
              to={
                status === 'Sandbox available'
                  ? '/dashboard/integrations'
                  : '/contact?subject=' + encodeURIComponent(name + ' integration inquiry')
              }
            >
              {status === 'Sandbox available' ? 'Open connections' : 'Ask about this provider'}
            </Button>
          </article>
        ))}
      </div>
      {!results.length && (
        <EmptyState title="No matching connections" description="Try another category or search." />
      )}
      <div className="crm-card crm-panel mt-10 flex flex-wrap gap-5 items-center justify-between">
        <div>
          <h2 className="font-serif text-2xl mb-2">Build around your workflow.</h2>
          <p className="crm-muted">Read the connection guide or discuss a custom integration.</p>
        </div>
        <div className="crm-toolbar">
          <Button to="/docs?article=integrations">Connection guide</Button>
          <Button to="/contact?subject=Custom%20integration" variant="primary">
            Discuss an integration
          </Button>
        </div>
      </div>
    </PageLayout>
  );
}
