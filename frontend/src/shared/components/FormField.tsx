import { useId, type ReactNode } from 'react';

type ControlProps = { id: string; 'aria-describedby'?: string; 'aria-invalid'?: true };
export function FormField({ label, hint, error, meta, required, children }: {
  label: string; hint?: string; error?: string; meta?: string; required?: boolean;
  children: (props: ControlProps) => ReactNode;
}) {
  const id = useId();
  const description = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(' ') || undefined;
  return <div className="field">
    <div className="field__heading"><label htmlFor={id}>{label}{required && <span className="required" aria-hidden="true"> *</span>}</label>{meta && <span className="field__meta">{meta}</span>}</div>
    {children({ id, 'aria-describedby': description, 'aria-invalid': error ? true : undefined })}
    {hint && <p className="field__hint" id={`${id}-hint`}>{hint}</p>}
    {error && <p className="field__error" id={`${id}-error`}>{error}</p>}
  </div>;
}
