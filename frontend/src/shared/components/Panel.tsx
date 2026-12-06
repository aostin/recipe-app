import type { HTMLAttributes } from 'react';

export function Panel({ className = '', ...props }: HTMLAttributes<HTMLElement>) {
  return <section className={`panel ${className}`} {...props} />;
}
export function Badge({ children, muted = false }: { children: React.ReactNode; muted?: boolean }) {
  return <span className={`badge ${muted ? 'badge--muted' : ''}`}>{children}</span>;
}
