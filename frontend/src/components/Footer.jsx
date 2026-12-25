import { Link } from 'react-router-dom';
import ThemeToggle from './ThemeToggle';

const columns = [
  {
    title: 'Product',
    links: [
      ['Features', '/#features'],
      ['Explore the demo', '/demo'],
      ['Connections', '/integrations'],
      ['Updates', '/changelog'],
      ['Documentation', '/docs'],
    ],
  },
  {
    title: 'Company',
    links: [
      ['About', '/#about'],
      ['Careers', '/careers'],
      ['Journal', '/blog'],
      ['Contact', '/contact'],
      ['Partners', '/partners'],
    ],
  },
  {
    title: 'Information',
    links: [
      ['Privacy', '/privacy'],
      ['Terms', '/terms'],
      ['Cookies', '/cookies'],
      ['Security', '/security'],
    ],
  },
];
export default function Footer() {
  return (
    <footer className="crm-public-footer">
      <div className="crm-public-container">
        <div className="grid md:grid-cols-[2fr_1fr_1fr_1fr] gap-10 py-14">
          <div>
            <Link to="/" className="text-lg font-medium text-inherit">
              CRM
            </Link>
            <p className="crm-muted mt-4 text-sm max-w-xs">
              A considered workspace for your customers, conversations, and the work ahead.
            </p>
          </div>
          {columns.map((column) => (
            <div key={column.title}>
              <h2 className="text-sm font-medium mb-4">{column.title}</h2>
              <ul className="space-y-3">
                {column.links.map(([label, to]) => (
                  <li key={to}>
                    <Link to={to} className="crm-muted text-sm hover:underline">
                      {label}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
        <div
          className="py-5 border-t flex items-center justify-between gap-4 flex-wrap"
          style={{ borderColor: 'var(--crm-border)' }}
        >
          <p className="crm-muted text-xs m-0">
            © {new Date().getFullYear()} CRM. All rights reserved.
          </p>
          <div className="flex items-center gap-4">
            <span className="crm-muted text-xs">Your company’s workspace</span>
            <ThemeToggle />
          </div>
        </div>
      </div>
    </footer>
  );
}
