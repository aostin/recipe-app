# Crear y consultar un borrador privado

Estado: implementada y validada en local el 19 de octubre de 2026. Diseño,
reparto y pruebas aprobados por el usuario antes de implementar. Sin despliegue AWS.

## Comportamiento entregado

- POST /api/v1/me/recipes/from-text crea una Recipe DRAFT/PRIVATE con version=1 y
  contentRevision=1. Responde 201, Location, ETag y detalle sin rawText técnico.
- GET /api/v1/me/recipes/{recipeId} devuelve el detalle propio con ETag. Una receta
  privada ajena y una inexistente responden con el mismo 404, salvo traceId.
- El servidor fija el propietario. El request rechaza campos desconocidos,
  ownerId, cambios de visibilidad y fuentes no admitidas en este flujo.
- Persistencia real DynamoDB: transacción con perfil ACTIVE, Recipe/META y marcador
  de propiedad. Un fallo no deja escrituras parciales. Lecturas consistentes.
- El texto no blanco tiene límite de 20.000 caracteres Unicode; metadatos y título
  respetan límites del contrato sin cortar emojis.
- Parser fake: primera línea como título, hasta 200 caracteres Unicode; ingredientes
  y pasos vacíos. No es interpretación IA ni confirmación de receta SAVED.

## Identidad, entorno y preparación

X-Dev-User admite dev-user-a/dev-user-b exclusivamente en ejecución dev/test,
excluyendo perfil prod y LaunchMode.NORMAL. Un artefacto empaquetado no habilita
el bypass aunque reciba perfil dev. Todavía no hay login Cognito ni JWT real.

Desde la raíz: ./scripts/local-db.sh up y python3 scripts/local-setup.py. El setup
crea recipe-app-local y perfiles mínimos de prueba solo si no existen. Se ejecutó
dos veces: la primera creó los perfiles; la segunda los conservó. No reactiva
cuentas DELETING/DELETED ni descarga URLs de procedencia. El contenedor sigue
siendo en memoria: los datos se pierden al reiniciarse.

Comandos de arranque, variables y ejemplos HTTP en ../../README.md. Contrato
0.2.0 en ../../openapi/api-v1.yaml; semántica en ../api.md y ../domain.md.
Arquitectura en ../architecture.md y decisión en ../adr/0002-private-draft-local.md.

## Reparto y revisión

El coordinador mantuvo contrato, documentación e integración. El especialista
backend preparó núcleo, adapter, API, setup y pruebas. Reviewer revisó de forma
independiente snapshots del código y resultados facilitados por el coordinador;
no ejecutó herramientas ni leyó íntegramente la documentación de forma independiente.

La revisión detectó un P2: los límites y el corte de título usaban posiciones
UTF-16, rechazando texto Unicode válido o partiendo emojis. Se corrigió con
codePointCount/offsetByCodePoints y regresiones. Reviewer confirmó la corrección
sin otros hallazgos concretos. La comprobación manual detectó también la ausencia
de pluginManagement del plugin Quarkus en el POM padre; se restauró y se comprobó
el comando documentado. No hay hallazgos funcionales conocidos pendientes.

## Validación ejecutada

Desde backend:

```bash
RECIPE_DYNAMODB_TESTS=true ./mvnw -B -ntp verify
```

BUILD SUCCESS tras la corrección Unicode: 24 pruebas, 0 fallos, 0 errores y
0 omitidas. Desglose: aplicación 7, adapter DynamoDB 5, API 11 y worker 1.
Se generaron ambos function.zip. La posterior restauración de pluginManagement
se validó arrancando la API desde el reactor con el comando del README.

Cobertura: borrador incompleto, versiones, propietario, procedencia, entrada
inválida, errores JSON, privacidad de respuesta, perfil no activo, cambio de
perfil durante parsing, colisión de marcador sin Recipe parcial, round-trip
DynamoDB, guardas dev/test/prod/NORMAL, códigos HTTP, Unicode y endpoint de estado.
Las pruebas de integración crean y eliminan tablas propias con UUID.

Comprobación adicional con la API arrancada en WSL: POST 201, GET propio 200,
ajeno/inexistente 404 indistinguibles, anónimo 401 e intento de fijar ownerId 400.
Se verificó por HTTP texto largo con emojis, fuente de 200 emojis, título de
199 letras más emoji sin partir y rechazo de 20.001 emojis. Se retiraron los dos
borradores sintéticos y sus marcadores y se detuvo la API temporal al terminar.

## Límites y siguientes pasos

No se han implementado ni probado UI, PWA, Cognito/Bedrock reales, confirmación,
edición, eliminación, publicación, listados, índices de catálogo ni despliegues.
No se certifica seguridad de prompts con un parser fake. El worker de cleanup
sigue rechazando invocaciones hasta tener su caso de uso real.

Rama local codex/private-recipe-draft. No hay PR: GitHub aún no está conectado ni
se ha realizado una fusión. Fixtures útiles, ZIPs y cachés de build se conservan;
material de staging, logs y procesos temporales se limpian al cerrar la tarea.
La siguiente feature requiere nueva propuesta y aprobación conforme a AGENTS.md.

La comprobación por defecto sin RECIPE_DYNAMODB_TESTS también pasó con endpoint
DynamoDB deliberadamente no disponible: las pruebas de integración se omiten,
como indica el README. La suite completa anterior con el flag activado ejecutó
las 24 pruebas sin omisiones.

## Code and architecture explanation

The request flows through RecipeResource → RecipeService → RecipeRepository port
→ DynamoRecipeRepository. RecipeWiring composes dependencies at the boundary; the
core uses interfaces and imports neither SDKs nor Quarkus. Recipe represents a draft
with immutable data and basic identity/revision invariants.

| Pattern or strategy | Implementation and purpose | Trade-off or limit |
| --- | --- | --- |
| Ports and adapters / dependency inversion | The core defines repository and parser ports; DynamoDB implements persistence | Additional interfaces and mappings to maintain |
| Repository | RecipeService expresses intent without keys or SDK calls | This bounded flow groups account-state reads and recipe creation in one port |
| Dependency composition | RecipeWiring provides the repository, fake parser, Clock and ID supplier | Local wiring does not represent production IAM/Bedrock configuration |
| Single table and denormalized relationship | Recipe/META and an ownership marker support concrete accesses | Representations must remain consistent; listings and GSIs are pending |
| Conditional transaction | ACTIVE profile and both writes are checked atomically | A prior read alone does not protect against a later race |
| Owner-based authorization | Server-derived actor and 404 for foreign private recipes | Local identity is simulated; Cognito integration is pending |
| Layered testing | Fakes, DynamoDB Local, HTTP and startup from WSL | Each layer leaves different deployed-cloud behavior unverified |

We stabilized the backend for two operations before adding UI. The modular monolith
retains two Lambda deployment units without new cloud services. The contract was
fixed before implementation; application failure codes are mapped to HTTP without
returning internal exception messages. version/contentRevision and ETag are prepared;
optimistic updates have not yet been implemented.

See [lessons learned](../lessons-learned.md) for transferable decisions, evidence and
practice questions. That collection does not require an entry for every change.

## Maintainability follow-up

The user identified unexplained limits and revision literals in createFromText.
The application limit now has a meaningful name. Recipe.draft owns initial
version/contentRevision values, timestamps and default provenance. The domain
owns and validates the title limit, which the local parser also reuses. Provenance
limits have field-specific names, and local DynamoDB timeouts are named Duration
defaults in wiring. HTTP limits/default behavior remain unchanged.

This makes rule ownership explicit rather than moving all numbers into a shared
constants class. Existing creation, Unicode and persistence tests remain relevant;
a new boundary test verifies that the title limit is enforced in the domain even
when construction bypasses the local parser. Follow-up validation is recorded below.

Validation: `RECIPE_DYNAMODB_TESTS=true ./mvnw -B -ntp verify` passed
with 25 tests, zero failures/errors/skips, including DynamoDB Local integration.
The independent reviewer found no concrete issue in the supplied refactor snapshot;
that review did not inspect files or execute tests independently. Agent TOML files
were parsed successfully. Scratch logs were removed by the temporary wrapper.
