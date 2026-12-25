import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Menu, X } from 'lucide-react';
import { Button } from './ui/Primitives';

export default function Navbar() {
  const [open, setOpen] = useState(false);
  return (
    <header className="crm-public-header">
      <div className="crm-public-container flex items-center justify-between min-h-[72px] gap-5">
        <Link to="/" className="flex items-center gap-2 text-inherit font-medium text-lg">
          CRM
        </Link>
        <nav className="hidden md:flex items-center gap-1" aria-label="Website navigation">
          {[
            ['/#features', 'Product'],
            ['/integrations', 'Connections'],
            ['/docs', 'Resources'],
            ['/contact', 'Contact'],
          ].map(([to, label]) => (
            <Link key={to} to={to} className="crm-button crm-button-ghost">
              {label}
            </Link>
          ))}
        </nav>
        <div className="hidden md:flex items-center gap-2">
          <Button to="/login" variant="ghost">
            Log in
          </Button>
          <Button to="/signup" variant="primary">
            Get started
          </Button>
        </div>
        <button
          type="button"
          className="crm-icon-button md:hidden"
          aria-label={open ? 'Close menu' : 'Open menu'}
          aria-expanded={open}
          onClick={() => setOpen((value) => !value)}
        >
          {open ? <X size={21} /> : <Menu size={21} />}
        </button>
      </div>
      {open && (
        <nav
          aria-label="Mobile website navigation"
          className="crm-public-container pb-5 flex flex-col gap-2 md:hidden"
        >
          {[
            ['/#features', 'Product'],
            ['/integrations', 'Connections'],
            ['/docs', 'Resources'],
            ['/contact', 'Contact'],
            ['/login', 'Log in'],
            ['/signup', 'Get started'],
          ].map(([to, label]) => (
            <Link
              key={to}
              to={to}
              className="crm-button crm-button-secondary justify-start"
              onClick={() => setOpen(false)}
            >
              {label}
            </Link>
          ))}
        </nav>
      )}
    </header>
  );
}
