# Optional development hints

Use the generated `llms.txt`, `AGENTS.md`, and testing guide to locate application rules. Existing User status updates in `features.user` demonstrate `@CurrentCaller` controller-to-use-case wiring; inspect `Email` value validation, `TenantJdbcSupport` persistence, and `AfterCommitExecutor` cache eviction before editing. Run `make agent-check SCOPE=fast` first, then `SCOPE=full` for authentication and persistence verification.
