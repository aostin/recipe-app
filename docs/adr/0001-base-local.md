# ADR 0001: base local y empaquetado

Estado: adoptado para el esqueleto.

Java 21 y Maven Wrapper 3.9.16. Quarkus 3.40.1 estable, con BOM y plugin
alineados. Maven multi-módulo y dos Lambdas JVM ZIP siguen requisitos v1.3.
Podman remoto y podman-compose ejecutan DynamoDB Local ya validado por el usuario.
No se añade otro motor de contenedores ni servicios AWS.

El endpoint de estado permite comprobar HTTP sobre la integración Lambda.
El worker falla explícitamente hasta implementar cleanup; no confirma mensajes
sin procesar. Frontend/Terraform se incorporarán en sus fases, sin simularlos.

Las versiones están fijadas y se revisarán mediante cambios explícitos.
La imagen de DynamoDB conserva latest, tal como estaba en el entorno validado;
fijar un tag/digest antes de convertirla en una dependencia de CI reproducible.
