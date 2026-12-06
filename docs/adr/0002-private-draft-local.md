# ADR 0002: primer flujo local de borradores privados

Estado: diseño adoptado con aprobación del usuario el 19 de octubre de 2026.
La evidencia de implementación y pruebas se registra en ../features/private-recipe-draft.md.

## Contexto

El esqueleto ya compila dos Lambdas y DynamoDB Local está disponible. Necesitamos
validar el recorrido HTTP → aplicación → dominio → persistencia antes de añadir
pantallas, identidad real e inferencia. El contrato v1.3 ya define creación desde
texto y lectura privada: no hace falta un endpoint CRUD alternativo.

## Decisión

Implementar POST /api/v1/me/recipes/from-text y GET /api/v1/me/recipes/{recipeId}.
La receta inicial será DRAFT/PRIVATE, con version=1 y contentRevision=1. El actor
procede del contexto del servidor; el request no admite ownerId ni cambios de estado.

Persistir mediante una transacción DynamoDB que comprueba perfil ACTIVE, crea
Recipe/META y el marcador USER#owner/OWNED_RECIPE#recipeId. Usar lecturas consistentes
en tabla base para detalle. No añadir índices antes de implementar listados.

Desarrollo/pruebas usarán perfiles y parser explícitamente simulados. La cabecera
X-Dev-User no es autenticación real y nunca habilita acceso en producción. Mientras
no se implemente la integración de identidad real, los endpoints privados deben
rechazar peticiones fuera de los perfiles de simulación. El parser fake verifica
orquestación y puede devolver contenido parcial; no acredita interpretación IA.

Los errores usan Problem Details con códigos estables y los DTOs excluyen rawText
técnico de Recipe. Los rawText de ingredientes son datos distintos contemplados por
el dominio. Una receta inexistente y una privada ajena tienen la misma respuesta 404.

## Alternativa considerada

Construir backend y primera pantalla React en la misma entrega. Se aplaza para
reducir el alcance y estabilizar primero contrato, atomicidad y aislamiento.

## Consecuencias

El flujo se usará desde HTTP/terminal hasta incorporar UI. No cubre Cognito,
Bedrock, confirmación de recetas, publicación ni despliegues AWS. La preparación
local crea tabla/perfiles de prueba de forma idempotente y no sobrescribe perfiles
existentes ni borra datos. DynamoDB sigue en memoria y pierde datos al reiniciarse.

Se requieren pruebas puras, integración contra DynamoDB Local y HTTP mediante el
adapter Lambda, además de comprobar que las simulaciones no se activan en prod.
Los Markdown y el contrato se mantienen junto a la feature. No se añaden servicios
cloud ni consumo de inferencia en esta decisión.
