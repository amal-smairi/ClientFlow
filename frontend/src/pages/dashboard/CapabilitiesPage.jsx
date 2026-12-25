import { Link, Navigate, useParams } from 'react-router-dom';
import { Bot, Sparkles, ArrowRight, SlidersHorizontal } from 'lucide-react';
import { PageHeader, Badge, Button } from '../../components/ui/Primitives';
import { useWorkspace } from '../../context/WorkspaceContext';
import { titleCase } from '../../lib/crm';

const information = {
  agents: {
    title: 'Agents',
    description: 'A planned workspace for CRM questions and assisted workflows.',
    Icon: Bot,
    detail:
      'Agent sessions, CRM assistance, and evaluated AI actions are still planned. This workspace does not yet offer an executable agent experience.',
  },
  vibe: {
    title: 'Vibe',
    description: 'Planned tools for focused CRM experiences.',
    Icon: Sparkles,
    detail:
      'Generating CRM experiences from a prompt is still planned. You can use saved views and the available module configuration today.',
  },
};
export default function CapabilitiesPage() {
  const { capability } = useParams();
  const { modules } = useWorkspace();
  if (capability === 'mcp') return <Navigate to="/dashboard/developer" replace />;
  const item = information[capability] || {
    title: titleCase(capability),
    description: 'Workspace capabilities and configuration',
    Icon: SlidersHorizontal,
    detail: 'Review available module configuration and integration status.',
  };
  const Icon = item.Icon;
  const configurable = modules.filter((module) =>
    ['custom-modules', 'cadences', 'blueprints', 'approvals', 'journeys', 'webforms'].includes(
      module.key,
    ),
  );
  return (
    <div className="crm-page">
      <PageHeader title={item.title} description={item.description} />
      <section className="crm-card crm-panel max-w-3xl">
        <Icon size={32} className="mb-5" />
        <Badge>Planned capability</Badge>
        <h2 className="font-serif text-3xl mt-5 mb-4">This capability is still ahead.</h2>
        <p className="crm-muted leading-relaxed">{item.detail}</p>
        <p className="crm-muted text-sm">
          It remains visible here so your team can track the remaining roadmap.
        </p>
        <Button to="/dashboard/integrations" variant="primary">
          Review integrations
          <ArrowRight size={15} />
        </Button>
      </section>
      <div className="crm-two-columns">
        {configurable.map((module) => (
          <Link
            key={module.key}
            to={'/dashboard/' + module.key}
            className="crm-card crm-panel text-inherit"
          >
            <h2 className="text-base font-medium">{module.label}</h2>
            <p className="crm-muted text-sm mb-0">
              {module.description || 'Manage module records and configuration.'}
            </p>
          </Link>
        ))}
      </div>
    </div>
  );
}
