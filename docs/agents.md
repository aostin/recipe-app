# Trabajo con agentes

Estado: preferencias aprobadas por el usuario el 19 de octubre de 2026.
Incluye el requisito de documentación Markdown actualizada con cada feature.

## Acuerdo de trabajo

El coordinador principal es el único interlocutor y explica las decisiones con
propósito didáctico. Los especialistas son architect, backend, frontend, infrastructure,
reviewer y ai_security, definidos en .codex/agents/*.toml. Heredan el modelo de la sesión;
estos archivos no inician trabajos ni despliegues automáticamente.
Skills compartidas en .agents/skills/, reglas generales en AGENTS.md.

1. Proponer diseño antes de programar: comparar alternativas relevantes y
   recomendar una, explicando los conceptos y las consecuencias.
2. Presentar reparto, archivos, paralelismo, hitos y alcance de pruebas. El usuario
   aprueba el conjunto antes de que comience la implementación.
3. Trabajar por hitos y continuar sin nuevas aprobaciones para detalles menores
   dentro del acuerdo. Consultar cambios de arquitectura, dependencias, coste
   o comportamiento antes de ejecutarlos.
4. Investigar bloqueos primero. Si no se resuelven dentro del diseño, presentar
   evidencia, intentos y alternativas. Proponer mejoras fuera de alcance en el
   siguiente hito y esperar decisión.
5. Actualizar docs con cada feature y pasar revisión independiente. El autor
   corrige los problemas antes de entregar; el coordinador integra y valida.
6. Presentar resultado, pruebas, límites y explicación de cambios importantes.
   Fusionar la PR solo cuando el usuario lo indique explícitamente.

## Focused vault context

For project starts, resumes and handoffs, use the explicitly selected
[recipe-context skill](../.agents/skills/recipe-context/SKILL.md) and
[context map](agent-context/README.md). Role files point to the same procedure.
The map routes to existing canonical sources; it is not a global memory dump.
[Task checkpoints](work/README.md) hold concise resumable state with assigned
owners, source scope and freshness information. Notes do not replace user approval,
mandatory repository rules, actual source inspection or current validation.
No running Obsidian instance or MCP service is needed. Missing tool access must
be reported; supplied source snapshots support only explicitly bounded reviews.

## Propuesta antes de implementar

- Problema, resultado esperado, alcance y exclusiones.
- Alternativas, conceptos necesarios, ventajas/inconvenientes y recomendación.
- Cambios previstos de dominio, API, datos, infraestructura y documentación.
- Agentes participantes, responsabilidad/archivos y orden o paralelismo.
- Hitos y criterios de aceptación.
- Pruebas propuestas, entorno necesario y lo que quedará sin comprobar.
- Dependencias nuevas y, si aplica AWS, plan e impacto de coste.
- Decisiones que necesita aprobar el usuario.

No hace falta comparar variantes artificiales de cada detalle de implementación.
Una aprobación del diseño autoriza sus tareas, no cualquier ampliación futura.

## Responsabilidades

| Rol | Responsabilidad |
| --- | --- |
| Coordinador | Propuesta, interlocución didáctica, reparto, integración y entrega |
| Architect | Independent design review, implementation conformance and maintainability; findings and trade-offs |
| Backend | Dominio, casos de uso, adaptadores y HTTP/SQS; docs y pruebas asociadas |
| Frontend | Pantallas, estados e integración con contrato; docs y pruebas asociadas |
| Infraestructura | Terraform, configuración operativa, IAM y estimaciones de coste |
| Revisor | Hallazgos independientes sobre corrección, seguridad, pruebas y docs |
| Seguridad IA | Amenazas, defensas y evaluación adversarial bajo demanda; backend implementa |

Un archivo compartido, como OpenAPI o el POM padre, tiene un único editor durante
cada reparto. El coordinador asigna también quién integra documentación común.
El revisor no edita durante la revisión salvo petición explícita; devuelve los
hallazgos al implementador y verifica correcciones cuando sea necesario.

## Git, herramientas y AWS

Trabajar en una rama codex/<tarea> por entrega y abrir una PR cuando GitHub esté
conectado. El remoto es `https://github.com/aostin/recipe-app`; main y la rama de
Obsidian ya están subidas. Verificar remoto y divergencia antes de abrir PRs.
El coordinador ejecuta la fusión solo con autorización explícita para esa PR.
Los agentes heredan el modelo; no establecer modelos fijos en los archivos TOML.
Las skills externas se seleccionan, se revisan y se explican antes de instalar.

Cada cambio o despliegue AWS requiere aprobación: preparar primero configuración
y plan revisables, explicar impacto y coste estimado, y entonces pedir permiso.
Esta aprobación es distinta de aprobar una feature para desarrollo local.

## Documentación continua

Cada feature incluye docs/features/<feature>.md con el estado real y actualiza
los Markdown relevantes en la misma rama/PR. Usar features/template.md como guía,
adaptando su extensión al cambio. La ficha describe el comportamiento y enlaza
las fuentes canónicas; no copia el código ni todo OpenAPI.

- README.md: uso local, comandos, requisitos y estado del producto.
- docs/domain.md: reglas e invariantes.
- docs/api.md y openapi/api-v1.yaml: semántica y contrato HTTP, respectivamente.
- docs/architecture.md y docs/adr/: arquitectura y decisiones significativas.
- docs/ai-security.md: propuesta y, al implementarse IA, controles y evaluación.
- docs/plan.md: hitos terminados y siguientes pasos.

El revisor comprueba que documentación, implementación y resultados de pruebas
concuerdan. El coordinador presenta los cambios documentales junto con la entrega.
La extracción del DOCX original se conserva sin modificaciones como referencia.

## Especialista de seguridad de IA

El usuario aprobó incorporar ai_security el 19 de octubre de 2026. Su rol está en
.codex/agents/ai-security.toml y su skill en .agents/skills/recipe-ai-security/.
Participa bajo demanda en diseño de amenazas, revisión de controles y evaluación
adversarial de las features IA. Su participación y paralelismo se incluyen en cada
propuesta; añadir el rol no inicia agentes. Ver ai-security.md para el diseño de
producto, todavía propuesto. No es un filtro ejecutado por cada petición.

## Fuentes de configuración

- https://learn.chatgpt.com/docs/agent-configuration/subagents
- https://learn.chatgpt.com/docs/build-skills


## Repositorio limpio y temporales

Los agentes limpian automáticamente sus temporales que ya no se necesiten
antes de cerrar la tarea, también tras intentos fallidos. El revisor verifica
el inventario y el coordinador confirma que no quedan residuos propios.

Para ejecutar herramientas con espacio temporal privado:

```bash
./scripts/with-temp.sh bash -c 'printf "dato de prueba\n" > "$TMPDIR/prueba.txt"'
```

El wrapper crea un directorio privado fuera del repo, configura TMPDIR/TMP/TEMP
y lo elimina con trap al salir conservando el código de salida del comando.
Solo limpia su propio directorio. No captura archivos que una herramienta
escriba expresamente en otra ruta; esos temporales se registran y eliminan
por su ruta conocida. SIGKILL o un apagado no permiten garantizar el trap.

Revisar git status --short --untracked-files=all y temporales propios ignorados.
Conservar archivos preexistentes o de propiedad incierta, lockfiles, fixtures,
artefactos y cachés que sigan siendo útiles. No ejecutar git clean ni limpiar
archivos por patrones amplios. Esta regla no es un servicio de borrado global.

## Technical delivery explanations and interview preparation

The user wants to understand and defend software architecture, AWS, storage and
engineering decisions as part of interview preparation. Technical explanations,
new or substantially updated feature write-ups, ADRs and lessons learned use English.
Preserve source requirements in their original language. Existing unrelated documents
can be migrated when relevant rather than triggering a broad translation project.

For significant deliveries, explain the code flow, class/module responsibilities,
implemented patterns, strategies, relevant alternatives, trade-offs and validation
limits in the conversation. Preserve the maintainable explanation in the feature
write-up, linking code and ADRs. Specialists provide rationale, the coordinator
explains the result, and the reviewer verifies the claims.

Review docs/lessons-learned.md at delivery time. Add content only for a transferable
lesson: a defensible decision, instructive failure, real trade-off or useful concept.
If there is no new learning, add no entry or empty section. Deepen an existing entry
when appropriate. Keep this collection distinct from a changelog or copied manuals.

Practice questions are learning prompts, not questions attributed to Revolut or
another company. Distinguish local implementation, simulations, proposed exercises
and actual AWS experience. Learning value alone does not authorize expanding a feature.

## Rule ownership and maintainability review

The architect provides independent design and implementation review; the coordinator
integrates decisions and remains accountable for delivery. The reviewer checks
correctness, security, maintainability, tests and documentation. Neither role replaces
the other. Passing tests is not sufficient evidence of sound design.

For significant changes, involve the architect before presenting the design for user
approval and again after implementation. For a small correction, record why a separate
design pass is unnecessary; retain the relevant implementation review. This standing
instruction authorizes the architect review within the approved task scope, not extra
implementation, parallel editing, dependencies, cloud actions or product scope.

Before delivery, apply [the engineering quality gate](engineering-quality.md).
Record the reviewed source scope, findings, corrections and verification in the feature
write-up. Significant changes require both architect and reviewer evidence. Review the
actual affected sources and relevant callers/contracts; a coordinator summary alone
is preliminary evidence and cannot close the gate. When access is unavailable, report
the review as pending or partial. Do not claim completion of an unperformed review.
Unresolved correctness, security, contract or material maintainability findings block
delivery as complete. Cosmetic suggestions do not block delivery. The coordinator
checks corrections and asks the originating specialist to re-review material findings.

Use meaningful names for policy limits and operational defaults. Place domain
invariants/factories in the domain, input/orchestration limits in application, and
operational settings in configuration or wiring. Avoid a generic global constants
class or naming every obvious arithmetic literal. Equal current values do not
necessarily represent the same rule. Keep contract limits aligned with OpenAPI;
independent boundary literals in tests may deliberately anchor that contract.
