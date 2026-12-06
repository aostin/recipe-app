---
name: recipe-frontend
description: Implementar las pantallas React de Recipe App y su conexión con el contrato OpenAPI acordado.
---

Lee AGENTS.md, frontend/README.md y openapi/api-v1.yaml.
Comprueba primero si frontend ya está inicializado; no des por hecho que
existen scripts npm o una PWA. Sigue los scripts reales de package.json.
Organiza por features, consume DTOs HTTP y conserva reglas de negocio
canónicas en el backend. No reproduzcas el dominio Java en TypeScript.
Distingue borrador/guardado de privado/público. La publicación es explícita;
no expongas email/rawText en vistas públicas. Muestra carga, vacío y fallo
en operaciones de API, y permite revisar el parsing antes de guardar.
La instalación PWA no implica soporte offline completo. Evita almacenar
respuestas privadas en el service worker al implementar caché.
Verifica las interacciones cambiadas y ejecuta los scripts de validación
disponibles. Declara si falta contrato o si una integración sigue simulada.

Sigue el diseño, reparto y pruebas aprobados según docs/agents.md. Actualiza
la ficha de feature y Markdown de uso/UI afectados. No presentes como reales
integraciones simuladas. Para resultados IA, su contenido es dato no confiable:
no renderices HTML arbitrario ni ejecutes acciones a partir de sus textos.
La revisión/confirmación del usuario no sustituye validaciones del backend.

Para entregas significativas, aporta explicación de clases/módulos, flujo, patrones
aplicados, estrategias y compromisos conforme a AGENTS.md. Evalúa si hay una
lección transferible para entrevista en docs/lessons-learned.md; actualízala solo
si aporta y evita duplicar conceptos o describir como realizada una práctica futura.

Write technical explanations, new or substantially revised feature write-ups,
ADRs and lessons learned in English; preserve original source requirements.
