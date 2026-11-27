package com.coditas.visitor.user;

import java.time.Instant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class UserDtos {

    private UserDtos() {}

    static final String PHONE_REGEX = "^$|^[+0-9][0-9 \\-]{6,19}$";

    public record UserResponse(Long id, String fullName, String email, Role role, String phone, boolean active,
                               Instant createdAt) {
        public static UserResponse from(AppUser u) {
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.getPhone(), u.isActive(),
                    u.getCreatedAt());
        }
    }

    /** Minimal public view of a staff member (used inside other responses). */
    public record UserSummary(Long id, String fullName, String email, String phone) {
        public static UserSummary from(AppUser u) {
            return u == null ? null : new UserSummary(u.getId(), u.getFullName(), u.getEmail(), u.getPhone());
        }
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotNull Role role,
            @Pattern(regexp = PHONE_REGEX, message = "Invalid phone number") String phone,
            @NotBlank @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String password) {}

    public record UpdateUserRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotNull Role role,
            @Pattern(regexp = PHONE_REGEX, message = "Invalid phone number") String phone,
            boolean active) {}

    public record ResetPasswordRequest(
            @NotBlank @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String newPassword) {}
}
