import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import Navbar from './Navbar';
import '../design/public.css';

export default function AuthLayout({ title, description, children }) {
  return (
    <div
      className="min-h-screen"
      style={{ background: 'var(--crm-surface)', color: 'var(--crm-text)' }}
    >
      <Navbar />
      <main className="max-w-lg mx-auto px-5 py-12 sm:py-16">
        <Link
          to="/"
          className="inline-flex items-center gap-2 text-sm crm-muted mb-6 hover:underline"
        >
          <ArrowLeft size={15} />
          Back to home
        </Link>
        <section className="crm-card p-7 sm:p-10">
          <div className="mb-8">
            <p className="crm-public-eyebrow mb-4">YOUR WORKSPACE</p>
            <h1 className="font-serif text-4xl leading-tight mb-3">{title}</h1>
            <p className="crm-muted text-sm mb-0">{description}</p>
          </div>
          {children}
        </section>
      </main>
    </div>
  );
}
