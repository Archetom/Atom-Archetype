# Optional development hints

Inspect the Flyway migration in `src/main/resources/db/migration/`, `User.UserSnapshot`, `JdbcUserRepository` SQL and row mappers, and `UserView` as one cohesive persistence contract. Verify both aggregate reconstruction (`UserRepository.findById`) and lightweight read projections (`UserQueryRepository`); a fresh-schema test alone does not prove an existing database can upgrade.
