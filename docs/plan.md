# Plan de trabajo

## Completado en local

1. Entorno: JDK 21, Podman/Compose, DynamoDB Local y AWS CLI comprobados.
2. Esqueleto backend: Maven Wrapper, ocho módulos y dos ZIP Lambda.
3. Colaboración: preferencias aprobadas, seis especialistas y cinco skills,
   documentación continua y limpieza de temporales propios.
4. Primer flujo: crear y consultar borradores privados, persistencia transaccional,
   identidad/parser simulados acotados a dev/test, contrato OpenAPI 0.2.0 y
   documentación. Ver features/private-recipe-draft.md para pruebas y límites.
5. Responsive React/Vite private-draft creation and read-only detail, reusable
   presentation components, local browser integration and independent source reviews.
   See features/private-recipe-ui.md for evidence and review/verification limits.

6. Private draft listing (Mis recetas), backend/frontend/OpenAPI/local setup and
   docs validated locally on `codex/private-recipe-list`. Java, frontend, desktop/
   mobile browser and migration checks passed. Independent architect/reviewer
   source reviews passed with access limits explicitly recorded in
   [the feature record](features/private-recipe-list.md). The user finished manual
   testing; no additional manual test outcomes were asserted.

## Documentation workflow validated locally

The documentation vault and [agent-context protocol](features/agent-vault-context.md)
are prepared on delivery branch `codex/obsidian-agent-memory`: focused retrieval, task checkpoints and
topic-level learning. The user approved the design on 2026-12-07. Repository checks,
synthetic resume evaluation and bounded independent source reviews passed; live
client/tool integration remains unverified. Application features below remain
separate proposals; no new application behavior is included.

## Latest local delivery

- [Edit and confirm private recipes](features/recipe-edit-confirm.md): authorized
  by the user on 2026-12-07 with delegated implementation decisions. Shared draft/
  saved editor, conditional mutations and saved catalog view are implemented and
  validated locally. Architecture, independent correctness and final documentation
  reviews passed after corrections. Git handoff is recorded in the feature record.
- GitHub is connected; main and the Obsidian branch were pushed. Do not rewrite
  main to recreate the historical Obsidian PR; the user declined that operation.

## Next proposed product deliveries

Recommended sequence after editing/confirmation; these are not delivered or
authorization to implement all subsequent features:

1. Delete owned recipes safely.
2. Reproducible AWS development environment, followed by real authentication/profile.
3. AI text interpretation with validation and approved security evaluation.
4. Generate, validate and persist Magimix Cook Expert adaptations.
5. Edit/regenerate adaptations and detect stale source content.
6. Publish/unpublish recipes, public catalog/detail and author profiles.
7. Independent private copies with attribution.
8. Account deletion and resumable cleanup.
9. Installable PWA with static-asset caching; full offline data is not required.

## Technical prerequisites for later deliveries

- Completar herramientas Terraform/SAM y comprobar compatibilidad con Podman.
- AWS dev reproducible y autenticación real con Cognito.
- IA real mediante Bedrock: diseño de seguridad y evaluación antes de implementar,
  con participación del especialista ai_security según el reparto que se apruebe.

No encadenar estas fases sin propuesta de diseño, reparto, hitos y pruebas aprobada.
Cada feature mantiene los Markdown afectados y su ficha actualizados, pasa revisión
independiente y limpia sus temporales. Cambios o despliegues AWS requieren además
aprobación explícita con plan e impacto/coste estimado.
