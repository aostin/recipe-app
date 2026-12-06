type IconName = 'leaf' | 'arrow' | 'book' | 'lock' | 'plus' | 'check';
const paths: Record<IconName, string> = {
  leaf: 'M20 3C10 2 3 6 4 13c1 6 7 8 11 4 3-3 4-8 5-14ZM4 21l10-11M8 17l-1-6m1 6 6 1',
  arrow: 'M5 12h14m-6-6 6 6-6 6',
  book: 'M4 3h12a3 3 0 0 1 3 3v15H6a3 3 0 0 1-3-3V4a1 1 0 0 1 1-1Zm-1 15a3 3 0 0 1 3-3h13M8 7h7',
  lock: 'M7 10V7a5 5 0 0 1 10 0v3M5 10h14v11H5Zm7 5v2',
  plus: 'M12 5v14M5 12h14',
  check: 'm5 12 4 4L19 6',
};
export function Icon({ name, className = '' }: { name: IconName; className?: string }) {
  return <svg className={`icon ${className}`} width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[name]} /></svg>;
}
