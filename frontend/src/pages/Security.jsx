import PageLayout from '../components/PageLayout';
import { Button } from '../components/ui/Primitives';
export default function Security() {
  return (
    <PageLayout
      title="Treat customer information with care."
      description="Understand how access and connection settings affect your workspace."
    >
      <div className="grid md:grid-cols-2 gap-6">
        {[
          [
            'Access controls',
            'Roles, module permissions, company boundaries, and record ownership are checked by the server. Administrators manage invitations and direct permission grants.',
          ],
          [
            'Account recovery',
            'Password recovery uses a single-use, expiring link. Set a strong password and keep access to the email account associated with your user.',
          ],
          [
            'Connection credentials',
            'Live provider credentials belong in the server configuration. Connection screens show status and test results without returning secrets.',
          ],
          [
            'Deployment responsibilities',
            'Backups, restore testing, HTTPS, server configuration, and monitoring must be verified in the deployed environment. This page does not assert a certification or a service-level guarantee.',
          ],
        ].map(([title, body]) => (
          <section className="crm-card crm-panel" key={title}>
            <h2 className="font-serif text-2xl mb-4">{title}</h2>
            <p className="crm-muted leading-7">{body}</p>
          </section>
        ))}
      </div>
      <div className="crm-card crm-panel mt-10">
        <h2 className="font-serif text-2xl mb-4">Have a security question?</h2>
        <p className="crm-muted mb-6">
          Send a security inquiry without passwords, access tokens, or customer records.
        </p>
        <Button to="/contact?subject=Security%20inquiry" variant="primary">
          Contact the team
        </Button>
      </div>
    </PageLayout>
  );
}
