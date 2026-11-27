package com.coditas.visitor.user;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.coditas.visitor.audit.AuditService;
import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.security.CurrentUser;
import com.coditas.visitor.user.UserDtos.CreateUserRequest;
import com.coditas.visitor.user.UserDtos.UpdateUserRequest;
import com.coditas.visitor.user.UserDtos.UserResponse;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, AuditService audit) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        List<AppUser> result = role == null ? users.findAllByOrderByFullNameAsc() : users.findByRoleOrderByFullNameAsc(role);
        return result.stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("A user with this email already exists");
        }
        AppUser user = users.save(new AppUser(req.fullName().trim(), email, passwordEncoder.encode(req.password()),
                req.role(), blankToNull(req.phone())));
        audit.log(CurrentUser.id(), "USER_CREATED", "USER", user.getId(), email + " as " + req.role());
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req) {
        AppUser user = find(id);
        String email = req.email().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(email) && users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("A user with this email already exists");
        }
        Long me = CurrentUser.id();
        if (user.getId().equals(me) && (!req.active() || req.role() != Role.TA)) {
            throw ApiException.badRequest("You cannot deactivate yourself or change your own role");
        }
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setRole(req.role());
        user.setPhone(blankToNull(req.phone()));
        user.setActive(req.active());
        audit.log(me, "USER_UPDATED", "USER", id, email + " role=" + req.role() + " active=" + req.active());
        return UserResponse.from(user);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        AppUser user = find(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        audit.log(CurrentUser.id(), "USER_PASSWORD_RESET", "USER", id, null);
    }

    @Transactional
    public void changeOwnPassword(Long id, String currentPassword, String newPassword) {
        AppUser user = find(id);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        audit.log(id, "PASSWORD_CHANGED", "USER", id, null);
    }

    AppUser find(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
