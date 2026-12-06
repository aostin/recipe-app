import type { ReactNode } from 'react';
import { Icon } from './Icon';

export function Feedback({ title, children, tone = 'info' }: { title: string; children?: ReactNode; tone?: 'info' | 'error' }) {
  return <div className={`feedback feedback--${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
    <strong>{title}</strong>{children && <div className="feedback__body">{children}</div>}
  </div>;
}
export function EmptyState({ title, children }: { title: string; children: ReactNode }) {
  return <div className="empty-state"><span className="empty-state__icon"><Icon name="book" /></span><strong>{title}</strong><p>{children}</p></div>;
}
