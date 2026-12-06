---
name: recipe-backend
description: Implementar casos de uso y adaptadores Java/Quarkus de Recipe App, manteniendo sus límites de dominio y contrato REST.
---

Lee AGENTS.md, docs/domain.md y las secciones de requisitos relevantes.
Identifica si cambia dominio, aplicación, adapter o entrada HTTP/SQS.
Mantén domain/application sin framework. Define puertos en el núcleo y
realiza wiring CDI en el deployable, sin SDKs en resources/handlers.
Para escritura verifica propietario, versión y contentRevision según el
contrato; prueba denegación a otro usuario además del camino correcto.
Actualiza OpenAPI si cambia HTTP; no inventes campos desde este resumen.
Usa fakes para IA y DynamoDB Local cuando se necesite verificar persistencia.
Desde backend ejecuta ./mvnw -B -pl <modulo-afectado> -am test; si cambia el
empaquetado, ejecuta verify. Informa comandos y límites de la validación.

Antes de implementar, confirma la aprobación del diseño, reparto y alcance
de pruebas descritos en docs/agents.md. Actualiza la ficha de feature y los
Markdown afectados junto al código; registra evidencia y limitaciones de
validación. Si cambia el diseño acordado, consúltalo antes de ejecutarlo.
Para tareas IA lee docs/ai-security.md, distingue propuestas de controles
implementados y presenta las defensas y evaluación para aprobación.

Para entregas significativas, aporta explicación de clases/módulos, flujo, patrones
aplicados, estrategias y compromisos conforme a AGENTS.md. Evalúa si hay una
lección transferible para entrevista en docs/lessons-learned.md; actualízala solo
si aporta y evita duplicar conceptos o describir como realizada una práctica futura.

Write technical explanations, new or substantially revised feature write-ups,
ADRs and lessons learned in English; preserve original source requirements.

Review maintainability and rule ownership: name policy limits and operational
defaults, centralize domain construction/invariants in domain factories, and keep
HTTP, application and infrastructure responsibilities separate. Check duplicated
constraints against OpenAPI. Do not replace every arithmetic/test literal with a
constant or create a global constants dump. Record concrete design issues alongside
behavior/security findings; passing tests alone does not establish design quality.

Apply docs/engineering-quality.md and coordinate with architect on significant changes.
Record source inspection, findings and correction evidence in the feature write-up.
Use suitable JDK APIs or existing direct dependencies; do not add a utility dependency
solely to shorten an already clear guard. Summary-only reviews remain partial.
