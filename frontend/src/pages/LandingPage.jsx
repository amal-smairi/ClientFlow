import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Users,
  Briefcase,
  CalendarDays,
  Workflow,
  FileText,
  BarChart3,
  CheckCircle2,
  ArrowUpRight,
} from 'lucide-react';
import Navbar from '../components/Navbar';
import Footer from '../components/Footer';
import { Badge, Button } from '../components/ui/Primitives';
import '../design/public.css';

const features = [
  {
    Icon: Users,
    title: 'Know the whole relationship.',
    body: 'Keep companies, contacts, leads, and their history connected.',
    to: '/docs?article=records',
  },
  {
    Icon: Briefcase,
    title: 'Make the next step clear.',
    body: 'Follow each opportunity from its first conversation to a closed deal.',
    to: '/docs?article=deals',
  },
  {
    Icon: CalendarDays,
    title: 'Bring your day together.',
    body: 'Keep tasks, meetings, and calls in one considered work queue.',
    to: '/docs?article=activities',
  },
  {
    Icon: Workflow,
    title: 'Give the routine a rhythm.',
    body: 'Configure record-triggered workflows and follow their execution history.',
    to: '/docs?article=automation',
  },
  {
    Icon: FileText,
    title: 'Keep the details connected.',
    body: 'Work with product records, quotes, orders, and customer documents.',
    to: '/docs?article=inventory',
  },
  {
    Icon: BarChart3,
    title: 'See what is moving.',
    body: 'Review the records behind your team’s pipeline and performance.',
    to: '/docs?article=reports',
  },
];
export default function LandingPage() {
  return (
    <div style={{ background: 'var(--crm-canvas)', color: 'var(--crm-text)' }}>
      <Navbar />
      <main>
        <section className="crm-public-container py-16 sm:py-24">
          <div className="text-center max-w-4xl mx-auto">
            <p className="crm-public-eyebrow">YOUR RELATIONSHIPS. A LITTLE CLEARER.</p>
            <h1 className="crm-public-display">
              Good relationships.
              <br />
              <em>Thoughtfully connected.</em>
            </h1>
            <p className="crm-public-lead max-w-2xl mx-auto mt-7">
              One calm workspace for your customers, conversations, and everything that comes next.
            </p>
            <div className="flex flex-wrap justify-center gap-3 mt-8">
              <Button to="/signup" variant="primary">
                Get started
                <ArrowRight size={16} />
              </Button>
              <Button to="/demo">Explore the demo</Button>
            </div>
          </div>
          <div className="crm-product-preview mt-14">
            <div className="crm-product-preview-sidebar">
              <span className="font-medium text-sm">CRM</span>
              <div className="space-y-1 mt-8">
                {['Home', 'Leads', 'Contacts', 'Accounts', 'Deals', 'Tasks'].map((item, index) => (
                  <div
                    className={
                      'px-3 py-2 text-xs rounded-xl ' + (index === 4 ? 'font-medium' : 'crm-muted')
                    }
                    style={
                      index === 4
                        ? { background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }
                        : undefined
                    }
                    key={item}
                  >
                    {item}
                  </div>
                ))}
              </div>
              <div className="crm-muted text-[10px] mt-auto">SAMPLE WORKSPACE</div>
            </div>
            <div className="flex-1 min-w-0 p-5 sm:p-7">
              <div className="flex items-center justify-between mb-7">
                <span className="font-medium">Your pipeline</span>
                <Badge>Sample data</Badge>
              </div>
              <div className="grid grid-cols-3 gap-3 mb-6">
                {[
                  ['Open opportunities', '12'],
                  ['Pipeline value', '₹8.4L'],
                  ['Next conversations', '7'],
                ].map(([label, value]) => (
                  <div
                    key={label}
                    className="rounded-2xl p-4"
                    style={{ background: 'var(--crm-nested)' }}
                  >
                    <p className="crm-muted text-xs mb-2">{label}</p>
                    <p className="font-serif text-2xl sm:text-3xl mb-0">{value}</p>
                  </div>
                ))}
              </div>
              <div className="grid grid-cols-3 gap-3">
                {[
                  ['New', ['Acme studio', 'West & Co.']],
                  ['In conversation', ['Northstar team', 'The Paper Company']],
                  ['Proposal', ['Harbor design']],
                ].map(([stage, items]) => (
                  <div
                    className="rounded-2xl p-3"
                    style={{ background: 'var(--crm-surface)' }}
                    key={stage}
                  >
                    <p className="text-xs crm-muted mb-4">{stage}</p>
                    {items.map((name, index) => (
                      <div
                        className="rounded-xl border p-3 mb-2"
                        style={{
                          background: 'var(--crm-surface)',
                          borderColor: 'var(--crm-border)',
                        }}
                        key={name}
                      >
                        <p className="text-xs font-medium mb-2">{name}</p>
                        <p className="text-[10px] crm-muted mb-0">
                          {index ? 'Follow up this week' : 'Next step scheduled'}
                        </p>
                      </div>
                    ))}
                  </div>
                ))}
              </div>
              <Link
                to="/demo"
                className="flex items-center justify-end gap-1.5 text-xs crm-muted mt-4 hover:underline"
              >
                Open the sample workspace
                <ArrowUpRight size={13} />
              </Link>
            </div>
          </div>
        </section>
        <section
          id="features"
          className="py-16 sm:py-24"
          style={{ background: 'var(--crm-surface)' }}
        >
          <div className="crm-public-container">
            <div className="max-w-2xl mb-12">
              <p className="crm-public-eyebrow">A CONNECTED WAY TO WORK</p>
              <h2 className="crm-public-heading">
                The whole picture.
                <br />
                And the next small step.
              </h2>
            </div>
            <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-5">
              {features.map(({ Icon, title, body, to }) => (
                <article key={title} className="crm-card crm-panel">
                  <Icon size={24} strokeWidth={1.4} className="mb-6" />
                  <h3 className="text-lg font-medium mb-3">{title}</h3>
                  <p className="crm-muted text-sm leading-relaxed mb-5">{body}</p>
                  <Link
                    to={to}
                    className="inline-flex items-center gap-1.5 text-sm hover:underline"
                  >
                    Learn more
                    <ArrowRight size={14} />
                  </Link>
                </article>
              ))}
            </div>
          </div>
        </section>
        <section id="about" className="crm-public-container py-16 sm:py-24">
          <div className="crm-two-columns items-center gap-12">
            <div>
              <p className="crm-public-eyebrow">MADE FOR YOUR TEAM</p>
              <h2 className="crm-public-heading">
                A quieter workspace.
                <br />A clearer day.
              </h2>
              <p className="crm-public-lead mt-6">
                Bring sales, marketing, and support around the same relationships, with roles and
                ownership that keep responsibilities clear.
              </p>
              <Button to="/docs">
                Get to know your workspace
                <ArrowRight size={15} />
              </Button>
            </div>
            <div
              className="rounded-[24px] p-8 sm:p-12"
              style={{ background: 'var(--crm-accent)', color: 'var(--crm-accent-text)' }}
            >
              <p className="font-serif text-3xl leading-relaxed mb-7">
                “The right information, in the right place, for the next conversation.”
              </p>
              <p className="text-sm mb-0">Our approach to a connected CRM.</p>
            </div>
          </div>
        </section>
        <section
          id="pricing"
          className="py-16 sm:py-24"
          style={{ background: 'var(--crm-surface)' }}
        >
          <div className="crm-public-container">
            <h2 className="crm-public-heading text-center mb-4">Built around your business.</h2>
            <p className="crm-public-lead text-center max-w-2xl mx-auto mb-10">
              Start with your team’s needs. Explore the right workflow before connecting live
              services.
            </p>
            <div className="grid md:grid-cols-3 gap-5">
              {[
                [
                  'Essentials',
                  ['Contacts and accounts', 'Lead and deal records', 'Tasks and follow-ups'],
                ],
                [
                  'Team workflows',
                  ['Campaigns and support', 'Role-based collaboration', 'Shared views and reports'],
                ],
                [
                  'Connected workspace',
                  [
                    'Provider configuration',
                    'Automation and inventory',
                    'Sandbox-first connections',
                  ],
                ],
              ].map(([label, items]) => (
                <div className="crm-card crm-panel flex flex-col" key={label}>
                  <h3 className="text-xl font-medium mb-5">{label}</h3>
                  <ul className="space-y-3 mb-8 flex-1">
                    {items.map((item) => (
                      <li className="flex gap-2 crm-muted text-sm" key={item}>
                        <CheckCircle2 size={16} />
                        {item}
                      </li>
                    ))}
                  </ul>
                  <Button to={'/contact?subject=' + encodeURIComponent(label + ' inquiry')}>
                    Discuss {label.toLowerCase()}
                    <ArrowRight size={14} />
                  </Button>
                </div>
              ))}
            </div>
            <p className="crm-muted text-xs text-center mt-6">
              This application does not collect subscription payments.
            </p>
          </div>
        </section>
        <section className="crm-public-container text-center py-16 sm:py-24">
          <h2 className="crm-public-heading">
            Make room for
            <br />
            <em>better conversations.</em>
          </h2>
          <div className="flex justify-center flex-wrap gap-3 mt-8">
            <Button to="/signup" variant="primary">
              Set up your workspace
              <ArrowRight size={16} />
            </Button>
            <Button to="/contact">Talk with us</Button>
          </div>
        </section>
      </main>
      <Footer />
    </div>
  );
}
