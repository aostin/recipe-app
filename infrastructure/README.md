# Infraestructura pendiente

Terraform: módulos compartidos y environments/dev y environments/prod con
estado separado. AWS dev se incorpora tras validar el primer vertical local.
Las Lambdas consumirán function.zip compilados; Terraform no ejecutará builds.
Terraform y SAM CLI aún no se han instalado/validado en este entorno.
No existen recursos cloud gestionados por este esqueleto.

The local draft catalog now requires `GSI1`: native partition attributes ownerId,
lifecycle, visibility; sort attributes updatedAt, recipeId; all strings, KEYS_ONLY
projection. `scripts/local-setup.py` creates/upgrades only DynamoDB Local. Future
Terraform must reproduce that schema and explicitly plan index backfill, IAM and
costs before deployment. This documentation is not a Terraform implementation or
an AWS deployment. See [ADR 0003](../docs/adr/0003-private-draft-list.md).
