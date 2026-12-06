import { RecipeApiError } from '../../shared/api/recipes';
import { Feedback } from '../../shared/components/Feedback';

const messages: Record<string, string> = {
  VALIDATION_ERROR: 'Revisa el texto y la procedencia. La API no ha aceptado los datos.',
  UNAUTHENTICATED: 'Selecciona un usuario de desarrollo válido y usa la API en modo dev.',
  NOT_FOUND: 'No encontramos este borrador entre tus recetas. Comprueba el identificador y el usuario seleccionado.',
  PROFILE_REQUIRED: 'Este usuario necesita un perfil local. Ejecuta el script de preparación local.',
  ACCOUNT_DELETING: 'La cuenta está en proceso de eliminación. No se pueden crear borradores.',
  ACCOUNT_INACTIVE: 'La cuenta no está activa. No se pueden crear borradores.',
  STORAGE_UNAVAILABLE: 'La API no puede acceder a la base de datos. Comprueba que DynamoDB Local está arrancado.',
  INTERNAL_ERROR: 'La API no pudo completar la operación.',
};
export function RecipeError({ error, creating = false, listing = false }: { error: unknown; creating?: boolean; listing?: boolean }) {
  const apiError = error instanceof RecipeApiError ? error : null;
  const uncertain = creating && apiError?.kind !== 'problem';
  const message = apiError?.problem ? (Object.hasOwn(messages, apiError.problem.code) ? messages[apiError.problem.code] : 'La API ha rechazado la operación.')
    : uncertain ? 'No hemos podido confirmar el resultado. Es posible que el borrador se haya creado. No reintentamos automáticamente para evitar duplicados.'
      : listing ? 'No hemos podido cargar tus recetas. Comprueba la conexión y que la API está arrancada.'
        : 'No hemos podido cargar el borrador. Comprueba la conexión y que la API está arrancada.';
  return <Feedback tone="error" title={uncertain ? 'Resultado sin confirmar' : creating ? 'No se pudo crear el borrador' : listing ? 'No se pudieron cargar tus recetas' : 'No se pudo abrir el borrador'}>
    <p>{message}</p>
    {apiError?.problem?.traceId && <details><summary>Referencia para diagnóstico</summary><code>{apiError.problem.traceId}</code></details>}
  </Feedback>;
}
