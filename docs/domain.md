# Dominio

Fuente completa: requirements-source-v1.3.txt. Este resumen distingue el alcance
del primer flujo de las reglas que deberán mantenerse en futuras funcionalidades.

## Primer flujo: creación y consulta privada

Recipe nace como DRAFT/PRIVATE con propietario único, identificador propio,
version=1 y contentRevision=1. El borrador admite título, ingredientes y pasos
incompletos. El texto original es metadata técnica y no sale en el detalle HTTP.
La procedencia ORIGINAL o EXTERNAL se captura desde la creación; la validación
más estricta de fuentes y contenido pertenece a la futura publicación.

La aplicación orquesta parser y repositorio a través de puertos. La identidad se
recibe del servidor; el cliente no puede fijar ownerId desde el body. La consulta
solo devuelve recetas propias y no revela si existe una receta privada ajena.

Recipe y su marcador de propiedad se crean juntos. La persistencia verifica dentro
de la transacción que el perfil continúa ACTIVE; una cuenta DELETING/DELETED o
un perfil ausente no puede crear borradores. Los marcadores son un detalle del
adapter DynamoDB, no una entidad ni un repositorio del dominio.

El núcleo Java no depende de Quarkus, HTTP, CDI, AWS ni DynamoDB. Los fakes sirven
para verificar orquestación; no representan capacidades de interpretación IA.

## Private draft listing

The list is a read operation over the actor's DRAFT/PRIVATE recipes. The application
requires an ACTIVE account and returns a thin summary read model. It does not
introduce domain entities, change state or increment version/contentRevision.
Storage timestamp normalization changes only representation, not the Instant.
Index/cursor details belong to the adapter; see [ADR 0003](adr/0003-private-draft-list.md).

## Reglas para la evolución del MVP

- El lifecycle DRAFT/SAVED es independiente de visibility PRIVATE/PUBLIC.
- Solo el propietario modifica, borra o publica; un DRAFT nunca se publica.
- La publicación exige contenido mínimo, displayName y procedencia válida.
- Una copia interna es privada, independiente y conserva atribución.
- RecipeAdaptation es un recurso separado, ligado a contentRevision.
- version controla concurrencia; contentRevision cambia con el contenido culinario.
- Los emails y el rawText técnico no pertenecen a las vistas públicas.

Confirmación, edición, publicación, copias y adaptaciones siguen fuera de la primera
entrega. No deducir que estas transiciones están implementadas por aparecer aquí.
