import PageLayout from '../components/PageLayout';
import { Button } from '../components/ui/Primitives';
export default function Careers() {
  return (
    <PageLayout
      title="Make customer work feel simpler."
      description="Interested in contributing to CRM? Tell us about the work you want to do."
    >
      <div className="grid md:grid-cols-3 gap-6 mb-12">
        {[
          [
            'Thoughtful products',
            'Understand the customer’s task and make each interaction useful.',
          ],
          ['Clear ownership', 'Build reliable flows from the first screen to the saved result.'],
          [
            'Care in the details',
            'Treat accessibility, data quality, and helpful feedback as part of the product.',
          ],
        ].map(([title, description]) => (
          <section className="crm-card crm-panel" key={title}>
            <h2 className="font-serif text-2xl mb-3">{title}</h2>
            <p className="crm-muted leading-7">{description}</p>
          </section>
        ))}
      </div>
      <section className="crm-card crm-panel max-w-3xl" id="roles">
        <h2 className="font-serif text-3xl mb-4">Start a conversation.</h2>
        <p className="crm-muted leading-7 mb-6">
          There are no verified open positions listed here. Send a careers inquiry with your
          interests and a portfolio or résumé link. The contact form will confirm when your inquiry
          has been saved.
        </p>
        <Button to="/contact?subject=Careers%20inquiry" variant="primary">
          Send a careers inquiry
        </Button>
      </section>
    </PageLayout>
  );
}
