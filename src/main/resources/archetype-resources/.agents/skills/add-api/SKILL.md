---
name: add-api
description: Add or modify an HTTP endpoint in a feature slice's package-private controller, including @CurrentCaller authorization, record contracts, OpenAPI, and API tests.
---

# Add an HTTP API

Read [application rules](../../../AGENTS.md), [object layering](../../../docs/object-layering.md), and [HTTP workflow](../../../docs/usage-guide.md#add-an-http-endpoint). Run commands from the generated project root.

1. Define the HTTP method, `/api/v1/...` path, command/query/view `record` contracts in `features.<feature>.app`, Bean Validation annotations, and error status outcomes. Never expose domain entities, `tenantId`, `passwordHash`, or caller identity fields in request/response records.
2. Resolve the caller exclusively via `@Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller` on the controller method and pass it to `*UseCases`. The use case enforces authority and extracts `TenantId` via `CommandTemplate` or `QueryTemplate` (`CallerGuard`).
3. Declare matching route authorities in the feature's package-private `ApiRouteAuthorization` bean using the same authority constants as the use case. Grant new authorities in `conf/application-dev.yml` and `src/test/resources/application-test.yml` only when needed for local/test actors; never weaken production JWT security.
4. Keep the controller **package-private** inside `features.<feature>.adapter`, returning typed view records or `void` directly (`RestExceptionAdvice` maps `DomainException` and `AppException` to `ApiError`). Add concise `@Operation` / `@ApiResponses` metadata without logging or echoing secrets.
5. Add tests covering valid input, `400` validation rejections, `401` anonymous/invalid token, `403` missing authority, `404` cross-tenant isolation, `409` uniqueness/version conflicts, and `/v3/api-docs` schema changes.
6. Verify with [verify-change](../verify-change/SKILL.md); authentication, route authorization, and tenant routing changes require `make agent-check SCOPE=full` (Docker).

Acceptance: route and use-case authorities match; caller/tenant cannot be spoofed; responses and OpenAPI match; regression tests cover valid and forbidden paths.
