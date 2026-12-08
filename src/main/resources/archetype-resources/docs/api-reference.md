# HTTP API reference

This document describes the bundled `features.user` vertical-slice example (`make clean-sample` removes it). In development, OpenAPI JSON is served at `/v3/api-docs` and Swagger UI at `/swagger-ui/index.html`.

## Authentication

All `/api/v1/users/**` routes require an authenticated principal with a positive actor ID and tenant ID:

- **Production**: `Authorization: Bearer <jwt>` verified against the configured issuer.
- **Local dev / test** (only under `(dev | test) & !prod` when `ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true`): `X-Dev-User-Id` and `X-Dev-Tenant-Id` positive integer headers.

## Endpoints

| Method and path | Required authority | Request | Success response (`200`) |
| --- | --- | --- | --- |
| `POST /api/v1/users` | `users:write` | `CreateUserCommand` JSON | `UserView` JSON |
| `GET /api/v1/users/{userId}` | `users:read` | Positive path `userId` | `UserView` JSON |
| `GET /api/v1/users` | `users:read` | `UserQuery` query params | `PageResult<UserView>` JSON |
| `PUT /api/v1/users/{userId}/status` | `users:write` | `status` query param (`ACTIVE`, `INACTIVE`, `LOCKED`) | Empty body |
| `DELETE /api/v1/users/{userId}` | `users:delete` | Positive path `userId` | Empty body |

### `CreateUserCommand` payload

```json
{
  "username": "alice_01",
  "email": "alice@example.com",
  "phoneNumber": "+8613800138000",
  "password": "Password123",
  "realName": "Alice Example"
}
```

Passwords must be 8–128 characters containing both letters and digits, are hashed with BCrypt outside the DB transaction, and never appear in responses or logs. Phone numbers use E.164 format and are returned only as `maskedPhoneNumber` (e.g. `+861******8000`). `UserView` never exposes `tenantId`.

### `GET /api/v1/users` pagination & filters

Query parameters: `page` (default `1`, `>= 1`), `size` (default `20`, `1..100`), optional `username`, `email`, and `status` (`ACTIVE`, `INACTIVE`, `LOCKED`). Soft-deleted users (`DELETED`) are excluded.

Response shape (`PageResult<UserView>`):

```json
{
  "items": [ { "id": 1, "username": "alice_01", "status": "ACTIVE" } ],
  "total": 1,
  "page": 1,
  "size": 20,
  "totalPages": 1
}
```

## Error response (`ApiError`)

```json
{
  "errCode": "DE01B1001302",
  "errMsg": "Username already exists",
  "requestId": "6f9c2d10-..."
}
```

| HTTP status | Condition |
| --- | --- |
| `400` | Bean validation failure or `InvalidValueException` |
| `401` | Missing or invalid credentials |
| `403` | Authenticated caller lacks the required `users:*` authority |
| `404` | User does not exist, belongs to another tenant, or is soft-deleted |
| `409` | Duplicate username/email in tenant, optimistic-lock `version` conflict, or lock timeout |
| `422` | Domain transition rule violation (`UserDomainException`, e.g. deleting an admin or setting `DELETED` via status update) |
| `500` | Unexpected internal error (details masked; correlate with `X-Request-Id` in server logs) |
