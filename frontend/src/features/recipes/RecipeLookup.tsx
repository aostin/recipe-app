import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useDevelopmentSession } from '../../app/DevelopmentSession';
import { Button } from '../../shared/components/Button';
import { FormField } from '../../shared/components/FormField';
import { Icon } from '../../shared/components/Icon';

export function RecipeLookup() {
  const [id, setId] = useState('');
  const { session } = useDevelopmentSession();
  const navigate = useNavigate();
  function open(event: FormEvent) {
    event.preventDefault();
    if (id.trim() && session.actor) navigate(`/recipes/${encodeURIComponent(id.trim())}`);
  }
  return <form onSubmit={open} className="lookup">
    <FormField label="Identificador del borrador" hint="Puedes usar el identificador devuelto al crear una receta.">
      {props => <input {...props} value={id} onChange={event => setId(event.target.value)} placeholder="Pega el identificador" autoComplete="off" required disabled={!session.actor} />}
    </FormField>
    <Button type="submit" variant="secondary" disabled={!session.actor || !id.trim()}>Abrir borrador <Icon name="arrow" /></Button>
  </form>;
}
