---
name: recipe-ai-security
description: Diseñar o revisar defensas y evaluaciones de prompt injection para el parsing y la adaptación IA de Recipe App, cuando se encargue trabajo de seguridad IA.
---

Lee AGENTS.md, docs/agents.md, docs/ai-security.md y el contrato de la función
afectada. Confirma el diseño, reparto y pruebas aprobados; esta skill no autoriza
cambios de arquitectura, servicios, dependencias o consumo AWS por sí sola.

Traza el recorrido de datos desde receta/notas hasta prompt, respuesta, validación,
persistencia y UI. Incluye texto ya guardado y salidas previas del modelo como
fuentes no confiables. Identifica qué datos y acciones son accesibles realmente.

Propón o revisa separación entre instrucciones y datos, minimización del contexto,
autorización fuera del LLM, límites de consumo/timeout, salida sin ejecución y
validación semántica en Java con ApplianceProfile. El tool schema de resultado
no debe habilitar herramientas con efectos laterales. JSON correcto y valores
dentro de rango no prueban seguridad culinaria ni resistencia a inyección.

Diseña casos benignos y adversariales: cambio de rol, divulgación de contexto,
órdenes ocultas en notas, delimitadores falsos, campos inesperados, HTML, límites
y cambios de propietario/visibilidad solicitados por el modelo. Para cada caso,
especifica resultado esperado y criterio observable. Usa fixtures sintéticos.

Separa tests deterministas con fakes de evaluaciones con modelo real. Fija alcance,
métricas, falsos positivos, repeticiones y presupuesto de evaluación antes de
pedir su aprobación. No hagas llamadas Bedrock reales sin autorización.
Verifica capacidades y configuración actuales de modelo/API/Guardrails con
fuentes oficiales al implementarlas; no copies configuración de otra API.

Durante revisión, informa hallazgo, ubicación, reproducción e impacto sin editar
salvo encargo explícito. Mantén independencia del implementador en la evaluación;
backend corrige el producto y el revisor general verifica la integración.
Documenta controles efectivos, riesgos residuales y límites de la evaluación en
los Markdown afectados. No prometas protección total ni confundas el rol de
desarrollo con un filtro que se ejecuta en producción.

Usa scripts/with-temp.sh para pruebas y material transitorio. Antes de entregar,
conserva fixtures útiles como pruebas versionadas y elimina los temporales propios.

Para entregas significativas, aporta explicación de clases/módulos, flujo, patrones
aplicados, estrategias y compromisos conforme a AGENTS.md. Evalúa si hay una
lección transferible para entrevista en docs/lessons-learned.md; actualízala solo
si aporta y evita duplicar conceptos o describir como realizada una práctica futura.

Write technical explanations, new or substantially revised feature write-ups,
ADRs and lessons learned in English; preserve original source requirements.
