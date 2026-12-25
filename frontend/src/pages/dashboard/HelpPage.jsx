import { useState } from 'react';
import { Search, ArrowRight } from 'lucide-react';
import { Link } from 'react-router-dom';
import { PageHeader, Button, EmptyState } from '../../components/ui/Primitives';
import { findGuides } from '../../lib/guides';
export default function HelpPage() {
  const [query, setQuery] = useState('');
  const results = findGuides(query);
  return (
    <div className="crm-page">
      <PageHeader title="How can we help?" description="Find a guide for the task in front of you.">
        <Button to="/contact?subject=CRM%20support" variant="primary">
          Contact support
        </Button>
      </PageHeader>
      <label className="relative block max-w-2xl mb-8">
        <span className="sr-only">Search help articles</span>
        <Search size={18} className="absolute left-3 top-3" />
        <input
          className="crm-input pl-10"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Search guides and workflows"
        />
      </label>
      <div className="grid md:grid-cols-2 gap-5">
        {results.map((guide) => (
          <Link to={'/docs?article=' + guide.id} key={guide.id} className="crm-card crm-panel">
            <span className="crm-public-eyebrow">{guide.category}</span>
            <h2 className="font-serif text-xl mb-3">{guide.title}</h2>
            <p className="crm-muted mb-4">{guide.excerpt}</p>
            <span className="flex items-center gap-2 text-sm">
              Read guide
              <ArrowRight size={16} />
            </span>
          </Link>
        ))}
      </div>
      {!results.length && (
        <EmptyState
          title="No matching guides"
          description="Try another phrase or contact support."
        />
      )}
    </div>
  );
}
