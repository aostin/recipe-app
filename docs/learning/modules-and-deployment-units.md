# Code modules and deployment units solve different problems

**Project decision.** A modular monolith shares domain/application and adapters
between an API Lambda and an account-cleanup worker. Shared code is resolved at
build time through Maven; two deployable artifacts do not require microservices.

**Trade-off.** Module boundaries control dependencies. Deployment boundaries can
separate entry points and operational permissions once AWS is configured. Shared
code also couples evolution and requires validating both packages. The worker
remains a placeholder: the ZIPs have been generated, not deployed.

**Practice question.** “What would justify extracting a service?” Reason about
responsibilities, teams, deployment, isolation and measured load. Use this project
as an example of explicit decisions without claiming operational or scaling
experience that has not happened.

**Evidence.** [Architecture](../architecture.md) and [local baseline ADR](../adr/0001-base-local.md).

[Learning index](../lessons-learned.md)
