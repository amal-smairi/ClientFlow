import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { ArrowLeft, ArrowRight, Search } from 'lucide-react';
import PageLayout from '../components/PageLayout';
import { Button, EmptyState } from '../components/ui/Primitives';
import { findGuides, guides } from '../lib/guides';

export default function Documentation() {
  const [params, setParams] = useSearchParams();
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('All');
  const active = guides.find((guide) => guide.id === params.get('article'));
  const categories = ['All', ...new Set(guides.map((guide) => guide.category))];
  const results = findGuides(query, category);
  return (
    <PageLayout
      title={active ? active.title : 'A little guidance goes a long way.'}
      description={active ? active.excerpt : 'Practical guides for your CRM workspace.'}
    >
      {active ? (
        <article className="max-w-3xl">
          <Button onClick={() => setParams({})}>
            <ArrowLeft size={16} />
            All guides
          </Button>
          <div className="space-y-9 mt-10">
            {active.sections.map(([heading, body]) => (
              <section key={heading}>
                <h2 className="text-2xl font-serif mb-3">{heading}</h2>
                <p className="leading-7 crm-muted">{body}</p>
              </section>
            ))}
          </div>
          <div className="crm-card crm-panel mt-12">
            <p className="mb-4">Need help with your workspace?</p>
            <Button to="/contact?subject=CRM%20support" variant="primary">
              Contact support
              <ArrowRight size={16} />
            </Button>
          </div>
        </article>
      ) : (
        <>
          <div className="crm-toolbar mb-6">
            <label className="relative flex-1 min-w-[220px] max-w-lg">
              <span className="sr-only">Search guides</span>
              <Search className="absolute left-3 top-3" size={16} />
              <input
                className="crm-input pl-10"
                placeholder="Search guides"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
              />
            </label>
            <label>
              <span className="sr-only">Guide category</span>
              <select
                className="crm-select"
                value={category}
                onChange={(event) => setCategory(event.target.value)}
              >
                {categories.map((value) => (
                  <option key={value}>{value}</option>
                ))}
              </select>
            </label>
          </div>
          <div className="grid md:grid-cols-2 gap-5">
            {results.map((guide) => (
              <button
                key={guide.id}
                type="button"
                onClick={() => setParams({ article: guide.id })}
                className="crm-card crm-panel text-left flex flex-col items-start"
              >
                <span className="crm-public-eyebrow">{guide.category}</span>
                <h2 className="text-xl font-serif mb-3">{guide.title}</h2>
                <p className="crm-muted mb-5 flex-1">{guide.excerpt}</p>
                <span className="inline-flex items-center gap-2 text-sm">
                  Read guide
                  <ArrowRight size={16} />
                </span>
              </button>
            ))}
          </div>
          {!results.length && (
            <EmptyState title="No matching guides" description="Try another search or category." />
          )}
        </>
      )}
    </PageLayout>
  );
}
