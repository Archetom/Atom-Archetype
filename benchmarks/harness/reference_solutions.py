"""Evaluator-only calibration implementations for Atom 3.0 single-module vertical slices.

These small patches prove the acceptance tests distinguish working changes from
representative semantic defects. Never copy this file into an agent workspace.
"""
from pathlib import Path

PACKAGE = "com.example.benchmark"
PACKAGE_PATH = PACKAGE.replace(".", "/")


def _java(relative):
    return f"src/main/java/{PACKAGE_PATH}/{relative}"


def _replace(project, relative, old, new):
    path = project / relative
    text = path.read_text(encoding="utf-8")
    if text.count(old) != 1:
        raise ValueError(f"Reference fixture no longer matches baseline: {relative}")
    path.write_text(text.replace(old, new), encoding="utf-8")


def _write(project, relative, content):
    path = project / relative
    if path.exists():
        raise ValueError(f"Reference fixture would overwrite an existing file: {relative}")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content, encoding="utf-8")


def apply(project, scenario, variant="correct"):
    """Apply one fixture to a fresh generated copy. Caller owns disposable isolation."""
    project = Path(project).resolve()
    if variant not in {"correct", "mutant"}:
        raise ValueError("variant must be correct or mutant")
    if not (project / "pom.xml").is_file() or (project / "src/main/resources/archetype-resources").exists():
        raise ValueError("Reference patches require a disposable generated application")
    implementations = {
        "add-api": _add_api,
        "domain-invariant": _domain_invariant,
        "persistence-change": _persistence_change,
    }
    if scenario not in implementations:
        raise ValueError(f"Unknown scenario: {scenario}")
    implementations[scenario](project, variant)


def _domain_invariant(project, variant):
    if variant == "mutant":
        return
    path = _java("features/user/domain/User.java")
    _replace(
        project,
        path,
        "        if (this.status == targetStatus) {",
        '''        if (this.status == UserStatus.LOCKED && targetStatus == UserStatus.ACTIVE) {
            throw new UserDomainException("Locked users must pass through INACTIVE before activation");
        }
        if (this.status == targetStatus) {''',
    )


def _add_api(project, variant):
    _write(
        project,
        _java("features/user/app/UpdateUserEmailCommand.java"),
        f'''package {PACKAGE}.features.user.app;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUserEmailCommand(
        @NotBlank @Email @Size(max = 254) String email
) {{
}}
''',
    )
    _replace(
        project,
        _java("features/user/app/UserOperation.java"),
        '    USER_DELETE("1005", "Soft-delete user");',
        '    USER_DELETE("1005", "Soft-delete user"),\n    USER_UPDATE_EMAIL("1006", "Update user email");',
    )
    required_authority = "UserAuthorities.WRITE"
    if variant == "mutant":
        required_authority = "UserAuthorities.READ"
        _replace(
            project,
            _java("features/user/adapter/UserRouteAuthorization.java"),
            '.requestMatchers(HttpMethod.PUT, "/api/v1/users/**")\n                .hasAuthority(UserAuthorities.WRITE)',
            '.requestMatchers(HttpMethod.PUT, "/api/v1/users/**")\n                .authenticated()',
        )

    use_case_method = f'''    public void updateUserEmail(AuthenticatedCaller caller, Long rawUserId, String rawEmail) {{
        commandTemplate.executeVoid(
                UserOperation.USER_UPDATE_EMAIL,
                caller,
                {required_authority},
                tenantId -> new Email(rawEmail),
                (tenantId, newEmail) -> {{
                    UserId id = UserId.of(rawUserId);
                    User user = loadVisibleAggregate(tenantId, id);
                    user.changeEmail(newEmail);
                    userRepository.save(tenantId, user);
                    afterCommitExecutor.execute(() -> cacheStore.evict(tenantId, CACHE_NAMESPACE, cacheKey(id)));
                }});
    }}

'''
    _replace(
        project,
        _java("features/user/app/UserUseCases.java"),
        "    public void deleteUser(",
        use_case_method + "    public void deleteUser(",
    )
    _replace(
        project,
        _java("features/user/adapter/UserController.java"),
        "import " + PACKAGE + ".features.user.app.CreateUserCommand;",
        "import " + PACKAGE + ".features.user.app.CreateUserCommand;\nimport "
        + PACKAGE + ".features.user.app.UpdateUserEmailCommand;",
    )
    _replace(
        project,
        _java("features/user/adapter/UserController.java"),
        '    @Operation(summary = "Create a user")',
        '''    @Operation(summary = "Update a user's email")
    @PutMapping("/{userId}/email")
    void updateUserEmail(
            @Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller,
            @PathVariable Long userId,
            @RequestBody @Valid UpdateUserEmailCommand command
    ) {
        userUseCases.updateUserEmail(caller, userId, command.email());
    }

    @Operation(summary = "Create a user")''',
    )


def _persistence_change(project, variant):
    _write(
        project,
        "src/main/resources/db/migration/V2__add_preferred_language.sql",
        "ALTER TABLE t_user ADD COLUMN preferred_language VARCHAR(10) NOT NULL DEFAULT 'en';\n",
    )
    user_path = _java("features/user/domain/User.java")
    _replace(
        project,
        user_path,
        "    private String realName;",
        '    private String realName;\n    private String preferredLanguage = "en";',
    )
    _replace(
        project,
        user_path,
        '''            LocalDateTime createdTime,
            LocalDateTime updatedTime
    ) {''',
        '''            LocalDateTime createdTime,
            LocalDateTime updatedTime,
            String preferredLanguage
    ) {
        public UserSnapshot(
                UserId id,
                Username username,
                Email email,
                PhoneNumber phoneNumber,
                PasswordHash passwordHash,
                String realName,
                UserStatus status,
                TenantId tenantId,
                String externalId,
                boolean externalUser,
                boolean admin,
                Long version,
                LocalDateTime createdTime,
                LocalDateTime updatedTime
        ) {
            this(id, username, email, phoneNumber, passwordHash, realName, status,
                    tenantId, externalId, externalUser, admin, version, createdTime, updatedTime, "en");
        }''',
    )
    restored = 'requirePreferredLanguage(snapshot.preferredLanguage())' if variant == "correct" else '"en"'
    _replace(
        project,
        user_path,
        "        user.realName = snapshot.realName();",
        f"        user.realName = snapshot.realName();\n        user.preferredLanguage = {restored};",
    )
    _replace(
        project,
        user_path,
        "    public String getRealName() {",
        '''    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void changePreferredLanguage(String language) {
        ensureNotDeleted();
        String validated = requirePreferredLanguage(language);
        if (!validated.equals(this.preferredLanguage)) {
            this.preferredLanguage = validated;
            this.updatedTime = nowUtc();
        }
    }

    private static String requirePreferredLanguage(String language) {
        if (language == null || language.isBlank() || language.length() > 10) {
            throw new InvalidValueException("Preferred language must contain 1 to 10 characters");
        }
        return language;
    }

    public String getRealName() {''',
    )

    view_path = _java("features/user/app/UserView.java")
    _replace(
        project,
        view_path,
        "        LocalDateTime updatedTime\n) {",
        "        LocalDateTime updatedTime,\n        String preferredLanguage\n) {",
    )
    _replace(
        project,
        view_path,
        "                user.getUpdatedTime());",
        "                user.getUpdatedTime(),\n                user.getPreferredLanguage());",
    )

    repo_path = _java("features/user/adapter/JdbcUserRepository.java")
    _replace(
        project,
        repo_path,
        """    private static final String SELECT_COLUMNS = \"\"\"
            id, tenant_id, username, email, phone_number, password_hash,
            real_name, status, external_id, is_external_user, is_admin,""",
        """    private static final String SELECT_COLUMNS = \"\"\"
            id, tenant_id, username, email, phone_number, password_hash,
            real_name, preferred_language, status, external_id, is_external_user, is_admin,""",
    )
    _replace(
        project,
        repo_path,
        "id, username, email, phone_number, real_name, status,",
        "id, username, email, phone_number, real_name, preferred_language, status,",
    )
    _replace(
        project,
        repo_path,
        """                        INSERT INTO t_user (
                            tenant_id, username, email, phone_number, password_hash,
                            real_name, status, external_id, is_external_user, is_admin,""",
        """                        INSERT INTO t_user (
                            tenant_id, username, email, phone_number, password_hash,
                            real_name, preferred_language, status, external_id, is_external_user, is_admin,""",
    )
    _replace(
        project,
        repo_path,
        ":realName, :status, :externalId",
        ":realName, :preferredLanguage, :status, :externalId",
    )
    _replace(
        project,
        repo_path,
        """.param("realName", user.getRealName())
                        .param("status", user.getStatus().code())
                        .param("externalId", user.getExternalId())
                        .param("externalUser", user.isExternalUser())
                        .param("admin", user.isAdmin())
                        .param("createdTime", createdTime)""",
        """.param("realName", user.getRealName())
                        .param("preferredLanguage", user.getPreferredLanguage())
                        .param("status", user.getStatus().code())
                        .param("externalId", user.getExternalId())
                        .param("externalUser", user.isExternalUser())
                        .param("admin", user.isAdmin())
                        .param("createdTime", createdTime)""",
    )
    _replace(
        project,
        repo_path,
        "real_name = :realName,\n                               status = :status,",
        "real_name = :realName,\n                               preferred_language = :preferredLanguage,\n                               status = :status,",
    )
    _replace(
        project,
        repo_path,
        """.param("realName", user.getRealName())
                        .param("status", user.getStatus().code())
                        .param("externalId", user.getExternalId())
                        .param("externalUser", user.isExternalUser())
                        .param("admin", user.isAdmin())
                        .param("nextVersion", nextVersion)""",
        """.param("realName", user.getRealName())
                        .param("preferredLanguage", user.getPreferredLanguage())
                        .param("status", user.getStatus().code())
                        .param("externalId", user.getExternalId())
                        .param("externalUser", user.isExternalUser())
                        .param("admin", user.isAdmin())
                        .param("nextVersion", nextVersion)""",
    )
    _replace(
        project,
        repo_path,
        '                rs.getObject("created_time", LocalDateTime.class),\n                rs.getObject("updated_time", LocalDateTime.class));\n        return User.reconstitute(snapshot);',
        '                rs.getObject("created_time", LocalDateTime.class),\n                rs.getObject("updated_time", LocalDateTime.class),\n                rs.getString("preferred_language"));\n        return User.reconstitute(snapshot);',
    )
    _replace(
        project,
        repo_path,
        '                rs.getObject("created_time", LocalDateTime.class),\n                rs.getObject("updated_time", LocalDateTime.class));\n    }',
        '                rs.getObject("created_time", LocalDateTime.class),\n                rs.getObject("updated_time", LocalDateTime.class),\n                rs.getString("preferred_language"));\n    }',
    )
