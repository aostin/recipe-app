# Arquitectura

Monorepo y monolito modular con dos unidades Lambda JVM ZIP: API HTTP y
cleanup asíncrono de cuentas. application depende de domain; adapters dependen
de application; las Lambdas componen adapters y casos de uso.

## Flujo local de borradores privados

HTTP → caso de uso → dominio/puertos → adapter DynamoDB. El núcleo permanece
libre de SDKs, CDI, Quarkus y HTTP. lambda-api realiza DTO mapping y wiring CDI;
los resources no llaman directamente a los SDKs.

El adapter DynamoDB escribe Recipe/META y USER#owner/OWNED_RECIPE#recipeId con
TransactWriteItems y ConditionCheck del perfil ACTIVE. La creación de la receta
es condicional para evitar sobrescrituras. Las lecturas privadas son consistentes
en la tabla base y comprueban propiedad; no se usan scans ni índices para detalle.

Private draft listing now uses native multi-attribute GSI1 (ownerId/lifecycle/
visibility, then updatedAt/recipeId) with KEYS_ONLY projection. A bounded descending
query discovers candidates; strongly consistent canonical summary reads reconcile
owner, identity, state and timestamp. It does not scan or refill filtered pages.
The cursor follows LastEvaluatedKey even when every candidate was filtered. Stored
updatedAt uses fixed nine-digit UTC fractions for lexical ordering, preserving its
logical Instant and revisions. See [ADR 0003](adr/0003-private-draft-list.md) for
alternatives, local migration and eventual-consistency limits.

En local se usa DynamoDB Local y un parser determinista fake. Solo dev/test
pueden usar identidad simulada por X-Dev-User; el comportamiento fuera de esos
perfiles es rechazar rutas privadas hasta implementar identidad real. El endpoint
de estado no consulta dependencias y no exige autenticación.

La tabla/perfiles locales se preparan explícitamente sin borrar datos ni reactivar
cuentas existentes. Se conserva el modo en memoria del contenedor; los datos se
pierden al reiniciarlo. La evidencia de pruebas se recoge en
features/private-recipe-draft.md y la decisión en adr/0002-private-draft-local.md.

## Empaquetado y funcionalidades pendientes

La API usa quarkus-amazon-lambda-http y Quarkus REST; el worker usa
quarkus-amazon-lambda. Cada extensión genera function.zip en su deployable.
El worker sigue siendo un placeholder que falla explícitamente para no confirmar
mensajes de borrado no procesados. No conectarlo a una cola real todavía.

Los adapters Bedrock, SQS y Cognito siguen reservados. No hay llamadas de inferencia,
login real ni recursos AWS desplegados. Seguridad IA propuesta en
ai-security.md. Terraform consumirá ZIPs compilados; no ejecutará Maven ni npm.

Referencias:
- https://quarkus.io/guides/aws-lambda-http/
- https://quarkus.io/guides/aws-lambda/

La ejecución empaquetada (LaunchMode.NORMAL) también rechaza la identidad
simulada aunque se configure con perfil dev/test. Ver validación en la ficha
de feature; no existe autenticación de producción en esta entrega.

## Local frontend boundary

The approved React/TypeScript/Vite UI uses React Router for canonical creation and
list/detail URLs, and native fetch for the REST DTOs. Vite's loopback-only dev
server proxies relative `/api` requests to the local Quarkus API. This is local
tooling; it does not add a cloud service or establish
production hosting. Frontend private operations are disabled in production builds.

The in-memory development session has no default actor. Actor changes synchronously
invalidate previous requests and remount private screen state. AbortController,
generation checks and route-ID matching prevent stale results from reappearing.
Private requests use `cache: no-store`; no browser-storage persistence or service
worker is introduced. Backend owner checks remain authoritative.

Shared presentation components are independent of recipe screens. Recipe features
own form state, transport validation and error messages; the HTTP module owns DTOs
and request decoding. Business invariants and persistence remain in the backend.
See [the UI feature record](features/private-recipe-ui.md) for validation and review
status, and [frontend usage](../frontend/README.md) for local operation.
The [listing record](features/private-recipe-list.md) covers the new collection
endpoint, read model, cursor and refresh/append concurrency strategy.

## Private recipe mutation boundary

The [editing/confirmation delivery](features/recipe-edit-confirm.md) adds full-form
replacement and atomic confirmation without adding services or deployment units.
`RecipeResource` maps strict editable JSON and strong If-Match headers into
`RecipeService.update`. The service checks ownership/account policy and aggregate
input budget; immutable `Recipe.Content` and `Recipe` own value/state invariants
and culinary revision comparison. The `RecipeRepository` port leaves transaction
details to the DynamoDB adapter.

An ACTIVE profile ConditionCheck and a conditional recipe Put execute together.
Owner, entity, version, previous lifecycle and private visibility must still match;
an earlier read is not the concurrency guarantee. The ownership marker is retained.
No-op saves use the same transaction, advancing version while preserving
contentRevision. See [ADR 0004](adr/0004-recipe-edit-confirm.md).

The existing GSI serves both draft and saved private views with contextual cursors.
The frontend retains the actual detail ETag, submits it with the edited form, and
does not retry mutations automatically. The editor disables fields during writes,
protects dirty navigation and actor changes, and retains data after conflicts or
ambiguous outcomes. Data-router navigation uses the already installed React Router;
no new dependency or browser persistence is added. Abort/stale-response guards remain
necessary because cancelling a browser request does not undo a committed write.
