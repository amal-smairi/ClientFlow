import Navbar from './Navbar';
import Footer from './Footer';
import '../design/public.css';

export default function PageLayout({ title, children, description }) {
  return (
    <div
      className="min-h-screen flex flex-col"
      style={{ background: 'var(--crm-canvas)', color: 'var(--crm-text)' }}
    >
      <Navbar />
      <main className="crm-public-container flex-1 py-14 sm:py-20">
        <div className="max-w-3xl mb-12">
          <p className="crm-public-eyebrow">CRM</p>
          <h1 className="crm-public-heading">{title}</h1>
          {description && <p className="crm-public-lead mt-5">{description}</p>}
        </div>
        {children}
      </main>
      <Footer />
    </div>
  );
}
