---
name: recipe-review
description: Revisar cambios de Recipe App contra sus requisitos, aislamiento por propietario y contrato; aplicar en encargos de revisión.
---

Lee el diff y las reglas AGENTS.md antes de recorrer módulos completos.
Revisa el comportamiento observable: propietario frente a terceros,
retirada inmediata de acceso público, DRAFT no publicable, atribución de
copias, revisiones de contenido y edición de adaptaciones cuando aplique.
Comprueba que HTTP/OpenAPI coinciden y que fallos de IA no pierden recetas
ni persisten parámetros inválidos. En SQS comprueba reintento e idempotencia.
Señala defectos con archivo, ubicación, escenario y consecuencia. Evita
hallazgos basados solo en preferencias o en funcionalidades aún no pedidas.
No edites archivos durante la revisión salvo encargo explícito. Comunica
las pruebas que ejecutaste y qué no pudo verificarse.

Comprueba diseño, reparto y pruebas aprobados en docs/agents.md. Verifica la
ficha de feature y los Markdown relevantes en la misma entrega; señala tanto
omisiones como funcionalidades descritas sin existir. Devuelve hallazgos al
implementador y aporta al coordinador explicaciones claras y didácticas.
Al revisar IA, consulta docs/ai-security.md: un JSON correcto no prueba que
las instrucciones sean seguras ni que el contenido esté libre de inyección.

Comprueba que no quedan temporales propios sin uso, incluidos los ignorados por
Git, y que la limpieza no afecta archivos preexistentes, datos ni artefactos útiles.

Para entregas significativas, aporta explicación de clases/módulos, flujo, patrones
aplicados, estrategias y compromisos conforme a AGENTS.md. Evalúa si hay una
lección transferible para entrevista en docs/lessons-learned.md; actualízala solo
si aporta y evita duplicar conceptos o describir como realizada una práctica futura.
Verifica precisión de la explicación y relevancia de las lecciones; una feature
puede estar completa sin nueva entrada si no aporta aprendizaje adicional.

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
