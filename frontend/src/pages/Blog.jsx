import { useState } from 'react';
import PageLayout from '../components/PageLayout';
import { Button, EmptyState, Badge } from '../components/ui/Primitives';
import { findGuides, guides } from '../lib/guides';
export default function Blog() {
  const [category, setCategory] = useState('All');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const categories = ['All', ...new Set(guides.map((guide) => guide.category))];
  const results = findGuides(query, category);
  const visible = results.slice(page * 6, page * 6 + 6);
  return (
    <PageLayout
      title="Ideas for a more considered CRM."
      description="Practical reading about everyday customer work, drawn from the CRM workspace guides."
    >
      <div className="crm-toolbar mb-8">
        <label className="flex-1 max-w-lg">
          <span className="sr-only">Search articles</span>
          <input
            className="crm-input"
            placeholder="Search articles"
            value={query}
            onChange={(event) => {
              setQuery(event.target.value);
              setPage(0);
            }}
          />
        </label>
        <label>
          <span className="sr-only">Article category</span>
          <select
            className="crm-select"
            value={category}
            onChange={(event) => {
              setCategory(event.target.value);
              setPage(0);
            }}
          >
            {categories.map((value) => (
              <option key={value}>{value}</option>
            ))}
          </select>
        </label>
      </div>
      <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-6">
        {visible.map((article, index) => (
          <article key={article.id} className="crm-card overflow-hidden">
            <div
              className="h-36 flex items-center justify-center font-serif text-5xl"
              aria-hidden="true"
              style={{ background: index % 2 ? 'var(--crm-nested)' : 'var(--crm-accent)' }}
            >
              {String(page * 6 + index + 1).padStart(2, '0')}
            </div>
            <div className="crm-panel">
              <Badge>{article.category}</Badge>
              <h2 className="font-serif text-2xl mt-4 mb-3">{article.title}</h2>
              <p className="crm-muted mb-6">{article.excerpt}</p>
              <Button to={'/docs?article=' + article.id}>Read article</Button>
            </div>
          </article>
        ))}
      </div>
      {!results.length && (
        <EmptyState title="No articles found" description="Try a different phrase or category." />
      )}
      <div className="crm-toolbar justify-between mt-8">
        <span className="crm-muted text-sm">{results.length} articles</span>
        <div className="crm-toolbar">
          <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>
            Previous
          </Button>
          <span className="text-sm">
            Page {page + 1} of {Math.max(1, Math.ceil(results.length / 6))}
          </span>
          <Button
            disabled={(page + 1) * 6 >= results.length}
            onClick={() => setPage((value) => value + 1)}
          >
            Next
          </Button>
        </div>
      </div>
    </PageLayout>
  );
}
