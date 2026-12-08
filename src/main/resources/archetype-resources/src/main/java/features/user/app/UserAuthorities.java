package ${package}.features.user.app;

/**
 * Authority constants shared by HTTP route guards and {@link UserUseCases}.
 */
public final class UserAuthorities {

    public static final String READ = "users:read";
    public static final String WRITE = "users:write";
    public static final String DELETE = "users:delete";

    private UserAuthorities() {
    }
}
