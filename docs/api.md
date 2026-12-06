# API v1: borradores privados

Contrato técnico: ../openapi/api-v1.yaml (versión 0.2.0). Implementación y evidencia
local de esta entrega en features/private-recipe-draft.md. Cognito y Bedrock aún
no están integrados; los endpoints de confirmación/publicación/listado no existen.

## Operaciones

| Método y ruta | Resultado |
| --- | --- |
| GET /api/v1/status | 200, estado del proceso, sin consultar DynamoDB |
| POST /api/v1/me/recipes/from-text | 201, borrador DRAFT/PRIVATE, Location y ETag |
| GET /api/v1/me/recipes/{recipeId} | 200, detalle privado propio y ETag |

La creación acepta text no blanco (máximo 20.000 caracteres) y source opcional.
Sin source se usa ORIGINAL; también se acepta EXTERNAL con URL opcional mientras
sea DRAFT. Si hay URL debe ser HTTP/HTTPS; no se descarga ni se sigue. INTERNAL_COPY
solo corresponde al futuro caso de uso de copia y no se admite aquí.

Se rechazan campos desconocidos, incluyendo ownerId, lifecycle y visibility en
el cuerpo de creación. El servidor fija la propiedad según su contexto de actor.
Los detalles no devuelven el rawText técnico de Recipe; Ingredient.rawText es el
texto de cada ingrediente y es un campo distinto del modelo.

## Identidad local y límites

La cabecera X-Dev-User selecciona el usuario de prueba únicamente en perfiles de
Quarkus dev/test. No hay usuario por defecto. Los perfiles locales dev-user-a y
dev-user-b permiten comprobar el aislamiento. Esta simulación no es login ni
validación JWT. Fuera de dev/test las rutas privadas deben fallar cerradas con
401 mientras Cognito siga pendiente. No hay configuración para habilitar el
bypass en producción.

El parser fake es determinista y devuelve una estructura parcial para recorrer
el flujo. El resultado no acredita interpretación inteligente ni una receta
confirmada. El contenido completo de entrada se conserva técnicamente en DynamoDB.

## Errores y lectura privada

Errores de aplicación en application/problem+json: type, title, status, code,
detail y traceId. No incluir stack traces ni contenido de la receta en el error.

| HTTP | Código | Semántica |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | Entrada/JSON/campos inválidos |
| 401 | UNAUTHENTICATED | Falta contexto de identidad válido |
| 404 | NOT_FOUND | Receta inexistente o privada ajena; respuesta indistinguible |
| 409 | PROFILE_REQUIRED | El actor no tiene perfil de aplicación |
| 409 | ACCOUNT_DELETING | El perfil está en proceso de borrado |
| 409 | ACCOUNT_INACTIVE | El perfil ya no está activo |
| 503 | STORAGE_UNAVAILABLE | No se puede acceder a la persistencia |
| 500 | INTERNAL_ERROR | Error inesperado sin detalles internos |

La receta recién creada devuelve version=1 y contentRevision=1. ETag expresa la
version entre comillas. Las mutaciones futuras usarán If-Match, pero todavía no
se implementan en esta feature.

La ejecución empaquetada (LaunchMode.NORMAL) también rechaza la identidad
simulada aunque se configure con perfil dev/test. Ver validación en la ficha
de feature; no existe autenticación de producción en esta entrega.
