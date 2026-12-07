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

## Siguientes propuestas, pendientes de aprobación

- Edit and confirm a draft as SAVED/PRIVATE, with domain validation, versioned
  updates and saved-recipe visibility in Mis recetas. Define the concrete design,
  concurrency behavior and scope before implementation; it is not delivered yet.
- Conectar GitHub y preparar el flujo de PRs (no hay remoto ni PR actualmente).
- Completar herramientas Terraform/SAM y comprobar compatibilidad con Podman.
- AWS dev reproducible y autenticación real con Cognito.
- Confirmación/edición de recetas y resto del MVP en entregas delimitadas.
- IA real mediante Bedrock: diseño de seguridad y evaluación antes de implementar,
  con participación del especialista ai_security según el reparto que se apruebe.

No encadenar estas fases sin propuesta de diseño, reparto, hitos y pruebas aprobada.
Cada feature mantiene los Markdown afectados y su ficha actualizados, pasa revisión
independiente y limpia sus temporales. Cambios o despliegues AWS requieren además
aprobación explícita con plan e impacto/coste estimado.
