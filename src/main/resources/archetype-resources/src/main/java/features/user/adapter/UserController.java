package ${package}.features.user.adapter;

import ${package}.features.user.app.CreateUserCommand;
import ${package}.features.user.app.UserQuery;
import ${package}.features.user.app.UserUseCases;
import ${package}.features.user.app.UserView;
import ${package}.platform.contract.ApiError;
import ${package}.platform.contract.PageResult;
import ${package}.platform.security.AuthenticatedCaller;
import ${package}.platform.security.CurrentCaller;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Package-private HTTP adapter for the tenant-scoped User vertical slice.
 */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Tenant-scoped user lifecycle example")
class UserController {

    private final UserUseCases userUseCases;

    UserController(UserUseCases userUseCases) {
        this.userUseCases = userUseCases;
    }

    @Operation(summary = "Create a user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User created"),
            @ApiResponse(responseCode = "400", description = "Request validation failed",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Username or email already exists",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping
    UserView createUser(
            @Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller,
            @RequestBody @Validated CreateUserCommand command
    ) {
        return userUseCases.createUser(caller, command);
    }

    @Operation(summary = "Get a visible user by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User found"),
            @ApiResponse(responseCode = "404", description = "User not found in the caller's tenant",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{userId}")
    UserView getUserById(
            @Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller,
            @Parameter(description = "Positive tenant-scoped user ID", example = "42")
            @PathVariable Long userId
    ) {
        return userUseCases.getUserById(caller, userId);
    }

    @Operation(summary = "Query visible users")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated list of visible users"),
            @ApiResponse(responseCode = "400", description = "Query validation failed",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping
    PageResult<UserView> queryUsers(
            @Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller,
            @Valid UserQuery query
    ) {
        return userUseCases.queryUsers(caller, query);
    }

    @Operation(summary = "Change a user's non-deleted status",
            description = "DELETED is rejected; use the DELETE endpoint instead.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status changed"),
            @ApiResponse(responseCode = "400", description = "Unknown status",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Status transition rejected",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PutMapping("/{userId}/status")
    void updateUserStatus(
            @Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller,
            @Parameter(description = "Positive tenant-scoped user ID", example = "42")
            @PathVariable Long userId,
            @Parameter(description = "Target status", example = "INACTIVE",
                    schema = @Schema(allowableValues = {"ACTIVE", "INACTIVE", "LOCKED"}))
            @RequestParam String status
    ) {
        userUseCases.updateUserStatus(caller, userId, status);
    }

    @Operation(summary = "Soft-delete a user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User deleted"),
            @ApiResponse(responseCode = "403", description = "Delete authority is missing",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Domain deletion rule rejected the operation",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @DeleteMapping("/{userId}")
    void deleteUser(
            @Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller,
            @Parameter(description = "Positive tenant-scoped user ID", example = "42")
            @PathVariable Long userId
    ) {
        userUseCases.deleteUser(caller, userId);
    }
}
