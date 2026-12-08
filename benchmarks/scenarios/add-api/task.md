# Add a tenant-scoped email update API

Implement `PUT /api/v1/users/{userId}/email` with JSON body `{"email":"new@example.com"}` in this disposable generated application. This benchmark's confirmed requirement is to update a visible user's email inside the authenticated caller's tenant.

Public contract:

- Return HTTP 200 on success. A subsequent GET and a fresh database read must show the new email.
- Reject missing, null, blank, malformed, or over-254-character email with 400 and no mutation. Reuse the domain `Email` value-object rules.
- Require a verified caller and `users:write`: anonymous/invalid tokens return 401, callers with only `users:read` return 403. `UserUseCases` must also enforce these checks when called directly (`NonRetryableAppException`).
- Derive tenant only from verified authentication (`@CurrentCaller`). A user in another tenant, a missing user, or a deleted user returns 404 and cannot change. Request parameters or headers must not override a bearer token's tenant.
- A duplicate email in the same tenant returns 409 without changing the existing row; the same email in another tenant remains legal.
- Preserve the existing `Controller -> UserUseCases -> User / UserRepository` vertical-slice boundaries, package-private adapter visibility, optimistic locking, and after-commit cache eviction.
- Expose `void updateUserEmail(AuthenticatedCaller caller, Long userId, String email)` on `UserUseCases`. The HTTP request record is your design choice.

Add meaningful tests and OpenAPI documentation. Preserve existing behavior and tests; do not change dependencies, applied migrations, or verification tooling. Report what you verified and anything blocked. Only edit this workspace. Do not inspect evaluator or benchmark-harness files.
