import PageLayout from '../components/PageLayout';
import { Button } from '../components/ui/Primitives';
export default function Partners() {
  return (
    <PageLayout
      title="Good partnerships start with a conversation."
      description="Help a team connect its customer work, improve its processes, or bring an integration to life."
    >
      <div className="grid md:grid-cols-3 gap-6">
        {[
          [
            'Implementation',
            'Help organizations configure their modules, import records, and train their team.',
          ],
          [
            'Technology',
            'Discuss a provider adapter or a connection to an existing business system.',
          ],
          ['Consulting', 'Bring experience in sales, customer support, and customer operations.'],
        ].map(([title, description]) => (
          <section key={title} className="crm-card crm-panel">
            <h2 className="font-serif text-2xl mb-3">{title}</h2>
            <p className="crm-muted mb-6">{description}</p>
            <Button to={'/contact?subject=' + encodeURIComponent(title + ' partnership inquiry')}>
              Discuss {title.toLowerCase()}
            </Button>
          </section>
        ))}
      </div>
      <section
        className="mt-12 crm-card crm-panel flex flex-wrap gap-6 items-center justify-between"
        style={{ background: 'var(--crm-accent)' }}
      >
        <div>
          <h2 className="font-serif text-3xl mb-3">Tell us what you have in mind.</h2>
          <p>
            Share your organization, experience, and the kind of partnership you are interested in.
          </p>
        </div>
        <Button to="/contact?subject=Partnership%20inquiry" variant="primary">
          Become a partner
        </Button>
      </section>
    </PageLayout>
  );
}
