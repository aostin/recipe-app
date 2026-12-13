# Recipe App

MVP de recetas privadas/públicas y adaptación para Magimix Cook Expert.
Referencia: requisitos v1.3 aportados por el usuario (5 de octubre de 2026).

## Estado

Java 21/Maven backend with a local private-recipe workflow and a responsive
React/TypeScript/Vite UI. Editing/confirmation delivery status and evidence:
[docs/features/recipe-edit-confirm.md](docs/features/recipe-edit-confirm.md).
Listing evidence is recorded in
[docs/features/private-recipe-list.md](docs/features/private-recipe-list.md). Original backend evidence is recorded in
docs/features/private-recipe-draft.md; UI progress and review evidence are in
docs/features/private-recipe-ui.md. Identity and parsing are explicit simulations.
El worker se empaqueta, pero rechaza las invocaciones porque el borrado de
cuentas aún no está implementado. No debe conectarse a una cola real.
Infrastructure deployment remains pending.

## Requisitos locales

WSL, JDK 21, curl o wget para la primera descarga del Wrapper, Podman y
podman-compose. Node/npm están previstos para React/Vite. AWS CLI v2 permite
comprobar DynamoDB local. Terraform y SAM siguen pendientes; no son necesarios
para compilar ni ejecutar esta base local.

## DynamoDB Local

Desde la raíz:

```bash
./scripts/local-db.sh up
./scripts/local-db.sh check
python3 scripts/local-setup.py
# Para detenerlo al terminar: ./scripts/local-db.sh down
```

Se conserva local/docker-compose.yml con el modo -inMemory: los datos se pierden
al detener DynamoDB. Los comandos check usan credenciales ficticias solo para
ese proceso y fuerzan http://127.0.0.1:8000. No requieren aws configure.

## Compilar, probar y empaquetar

```bash
cd backend
./mvnw -B verify
```

Artefactos resultantes:

- backend/lambdas/api/target/function.zip
- backend/lambdas/account-cleanup/target/function.zip

No se despliega infraestructura ni se consumen servicios AWS durante el build.
La ejecución anterior no requiere DynamoDB y omite los tests de integración.
Para la comprobación completa, con el contenedor local en ejecución:

```bash
cd backend
RECIPE_DYNAMODB_TESTS=true ./mvnw -B verify
```

Los tests crean tablas con identificadores únicos y las eliminan al terminar;
no usan ni borran recipe-app-local. No necesitan perfiles de desarrollo previos.

## Arrancar la API

```bash
cd backend
# Primera vez: instalar los módulos compartidos en el repositorio Maven local.
./mvnw -B -pl lambdas/api -am install -DskipTests
./mvnw -pl lambdas/api -am quarkus:dev
```

Si cambian módulos compartidos, repite el paso install antes de arrancar la API.

En otra terminal:

```bash
curl -fsS http://localhost:8080/api/v1/status
```

Respuesta: {"status":"UP"}. Es una comprobación del proceso HTTP/Lambda,
no de conectividad con DynamoDB ni de preparación funcional del producto.

## Mapa del repositorio

- backend/domain: modelo e invariantes, independiente del framework.
- backend/application: casos de uso y puertos.
- backend/adapters/dynamodb: persistencia del flujo local de borradores.
- backend/adapters/{bedrock,sqs,cognito}: módulos reservados de salida.
- backend/lambdas/api: HTTP, DTOs y composición.
- backend/lambdas/account-cleanup: entrada SQS y composición.
- frontend: responsive React/Vite recipe UI; PWA remains pending.
- infrastructure: siguiente fase Terraform, dev/prod separados.
- openapi/api-v1.yaml: contrato implementado hasta el momento.
- docs: requisitos, decisiones y plan de implementación.
- .agents/skills: procedimientos reutilizables del proyecto.
- .codex/agents: roles de agentes para clientes Codex compatibles.

## Agentes y siguiente paso

Lee docs/agents.md para repartir trabajo y docs/plan.md para las fases.
La presencia de archivos de roles no inicia agentes ni trabajos en segundo plano.
El contrato del primer flujo de borradores privados está en openapi/api-v1.yaml.
The React UI includes the private catalog and consumes OpenAPI 0.4.0.
See frontend/README.md for its startup commands and current limitations.


## Acuerdo de desarrollo y documentación

Antes de cada feature se aprueban diseño, reparto de agentes y pruebas; los
avances se presentan por hitos. Revisión independiente y explicación didáctica
antes de entregar. Cada feature actualiza su documentación Markdown en la misma
rama/PR. Ver docs/agents.md y docs/features/template.md.
La propuesta inicial de seguridad IA está en docs/ai-security.md; todavía no
hay integración Bedrock ni controles IA implementados.


El equipo incluye un especialista ai_security bajo demanda con su skill de
seguridad IA. Los agentes limpian sus temporales al cerrar cada tarea; para
herramientas transitorias usan scripts/with-temp.sh. Reglas y límites en
AGENTS.md y docs/agents.md.

## Crear y consultar un borrador privado (desarrollo)

Desde la raíz, python3 scripts/local-setup.py prepara recipe-app-local y los
perfiles dev-user-a/dev-user-b de manera idempotente, sin sobrescribir existentes.
Si un perfil ya estaba DELETING/DELETED, se conserva y la creación será rechazada.
El script solo admite endpoint HTTP de loopback y usa credenciales ficticias.

Setup also adds the KEYS_ONLY multi-attribute GSI1 required for listing. It preserves
the existing table, profiles and recipes, conditionally normalizing stored update
timestamps without changing their Instant or revisions. Run setup before starting
the updated API; do not restart the in-memory container to upgrade the index.

Variables opcionales, compartidas con la API:

| Variable | Valor por defecto |
| --- | --- |
| RECIPE_DYNAMODB_ENDPOINT | http://127.0.0.1:8000 |
| RECIPE_DYNAMODB_TABLE | recipe-app-local |
| RECIPE_DYNAMODB_REGION | eu-south-2 |

Con DynamoDB Local y la API arrancados y los perfiles preparados:

```bash
curl -i http://localhost:8080/api/v1/me/recipes/from-text \
  -H 'Content-Type: application/json' \
  -H 'X-Dev-User: dev-user-a' \
  --data '{"text":"Lentejas\n300 g de lentejas\nCocer con verduras.","source":{"type":"ORIGINAL"}}'
```

La respuesta creada incluye recipeId, Location y ETag. Consulta el identificador
recibido (sustituye ID_RECIBIDO):

```bash
curl -i http://localhost:8080/api/v1/me/recipes/ID_RECIBIDO \
  -H 'X-Dev-User: dev-user-a'
```

Con dev-user-b la misma consulta debe devolver 404; sin X-Dev-User devuelve 401.
La cabecera solo funciona en dev/test y no representa autenticación de producción.
The fake parser produces only a title. The editor lets you fill ingredients/steps,
save incomplete drafts and confirm complete recipes as SAVED/PRIVATE. Identity and
parsing remain simulations. Contract and errors: [docs/api.md](docs/api.md).

## Try the local UI

With DynamoDB Local prepared and the API running as above, open another WSL terminal:

```bash
source ~/.nvm/nvm.sh
cd frontend
npm ci
npm run dev
```

Open http://127.0.0.1:5173/recipes and select a development user. Create a draft to
open its editor. Add ingredients and preparation steps, then use `Guardar borrador`
or `Confirmar receta`. Open `Guardadas` in Mis recetas to find confirmed recipes;
their detail has `Editar receta` for later corrections. `Cargar más` continues the catalog and
`Actualizar` restarts it; recent writes can take a moment to appear in the index.
Reloading requires selecting the user again.
Leaving a dirty editor asks before discarding changes. A version conflict or
uncertain write preserves the form and requires explicit reload before another save.
The static production build disables private operations until real authentication
is implemented. Full setup and checks: [frontend/README.md](frontend/README.md).

## Documentation in Obsidian

Open `docs/` as an existing Obsidian vault, then open [the documentation index](docs/README.md).
The same Markdown files remain editable in VS Code and tracked in Git. Relative
Markdown link settings are shared; personal Obsidian state stays local.
See [the setup guide](docs/obsidian.md) for Linux/Windows WSL paths, built-in tools
and limitations, and [the delivery record](docs/features/obsidian-vault.md) for checks.
Agents start from [the context map](docs/agent-context/README.md), retrieve relevant
notes and actual sources, and use [task checkpoints](docs/work/README.md) for handoffs.

## Technical explanations and lessons learned

Significant deliveries include an English explanation of code, architecture,
patterns, strategies and trade-offs in the conversation and feature write-up.
Interview preparation material is curated in
[docs/lessons-learned.md](docs/lessons-learned.md): add content only when useful,
with evidence and practice prompts, distinguishing local work from real AWS experience.

The architect role reviews significant designs and implementations independently.
See [the engineering quality gate](docs/engineering-quality.md) for review evidence,
maintainability criteria and dependency/utility decisions.
