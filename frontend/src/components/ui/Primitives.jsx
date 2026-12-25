import { Dialog, DialogPanel, DialogTitle } from '@headlessui/react';
import { AlertCircle, Loader2, X, Inbox } from 'lucide-react';
import { Link } from 'react-router-dom';

const buttonVariants = {
  primary: 'crm-button-primary',
  secondary: 'crm-button-secondary',
  ghost: 'crm-button-ghost',
  danger: 'crm-button-danger',
};
export function Button({ children, variant = 'secondary', to, className = '', ...props }) {
  const classes =
    'crm-button ' + (buttonVariants[variant] || buttonVariants.secondary) + ' ' + className;
  return to ? (
    <Link className={classes} to={to} {...props}>
      {children}
    </Link>
  ) : (
    <button type="button" className={classes} {...props}>
      {children}
    </button>
  );
}
export function IconButton({ label, children, ...props }) {
  return (
    <button type="button" className="crm-icon-button" aria-label={label} title={label} {...props}>
      {children}
    </button>
  );
}
export function ErrorMessage({ children, retry }) {
  if (!children) return null;
  return (
    <div className="crm-error" role="alert">
      <AlertCircle size={18} />
      <div className="flex-1">{children}</div>
      {retry && (
        <button type="button" onClick={retry} className="underline">
          Retry
        </button>
      )}
    </div>
  );
}
export function Loading({ label = 'Loading records…' }) {
  return (
    <div className="crm-empty" role="status">
      <Loader2 className="animate-spin" size={24} />
      <span>{label}</span>
    </div>
  );
}
export function EmptyState({ title, description, action }) {
  return (
    <div className="crm-empty">
      <Inbox size={32} />
      <h2 className="text-lg font-medium mb-2" style={{ color: 'var(--crm-text)' }}>
        {title}
      </h2>
      <p className="mb-5">{description}</p>
      {action}
    </div>
  );
}
export function PageHeader({ title, description, children }) {
  return (
    <div className="crm-page-header">
      <div>
        <h1 className="crm-heading">{title}</h1>
        {description && <p>{description}</p>}
      </div>
      <div className="crm-toolbar">{children}</div>
    </div>
  );
}
export function Badge({ children, accent = false }) {
  return <span className={'crm-badge' + (accent ? ' crm-badge-accent' : '')}>{children}</span>;
}
export function Modal({ open, onClose, title, children, footer, wide = false }) {
  return (
    <Dialog open={open} onClose={onClose} className="fixed inset-0 z-[100]">
      <div className="crm-modal-backdrop">
        <DialogPanel className="crm-modal" style={wide ? { width: 'min(960px, 100%)' } : undefined}>
          <div className="crm-modal-header">
            <DialogTitle className="crm-heading text-xl">{title}</DialogTitle>
            <IconButton label="Close dialog" onClick={onClose}>
              <X size={18} />
            </IconButton>
          </div>
          <div className="crm-panel">{children}</div>
          {footer && <div className="crm-modal-footer">{footer}</div>}
        </DialogPanel>
      </div>
    </Dialog>
  );
}
