package com.ecommerce.auth.service;

import com.ecommerce.auth.domain.entity.*;
import com.ecommerce.auth.domain.enumtype.AuthProvider;
import com.ecommerce.auth.domain.enumtype.UserStatus;
import com.ecommerce.auth.dto.request.*;
import com.ecommerce.auth.dto.response.AuthResponse;
import com.ecommerce.auth.dto.response.MessageResponse;
import com.ecommerce.auth.dto.response.UserResponse;
import com.ecommerce.auth.exception.AuthenticationException;
import com.ecommerce.auth.exception.DuplicateResourceException;
import com.ecommerce.auth.exception.InvalidTokenException;
import com.ecommerce.auth.exception.ResourceNotFoundException;
import com.ecommerce.auth.mapper.UserMapper;
import com.ecommerce.auth.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    public AuthService(UserRepository userRepository,
                       UserProfileRepository userProfileRepository,
                       RoleRepository roleRepository,
                       UserRoleRepository userRoleRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       OutboxEventRepository outboxEventRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email already registered: " + request.email());
        }

        User user = User.builder()
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .status(UserStatus.ACTIVE)
                .emailVerified(false)
                .authProvider(AuthProvider.LOCAL)
                .build();
        userRepository.save(user);

        UserProfile profile = UserProfile.builder()
                .user(user)
                .firstName(request.firstName())
                .lastName(request.lastName())
                .build();
        userProfileRepository.save(profile);
        user.setProfile(profile);

        // Assign default CUSTOMER role
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() -> new ResourceNotFoundException("Default role CUSTOMER not found"));
        UserRole userRole = UserRole.builder().user(user).role(customerRole).build();
        userRoleRepository.save(userRole);
        user.getUserRoles().add(userRole);

        // Generate tokens
        List<String> roles = List.of("CUSTOMER");
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roles);
        String rawRefreshToken = jwtService.generateRefreshToken(user.getId());
        saveRefreshToken(user, rawRefreshToken);

        // Publish event
        publishOutboxEvent("User", user.getId(), "USER_REGISTERED",
                "{\"userId\":\"" + user.getId() + "\",\"email\":\"" + user.getEmail() + "\",\"firstName\":\"" + request.firstName() + "\"}");

        UserResponse userResponse = userMapper.toUserResponse(user);
        return new AuthResponse(accessToken, rawRefreshToken, jwtService.getAccessTokenExpirationMs(), userResponse);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailWithRoles(request.email())
                .orElseThrow(() -> new AuthenticationException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthenticationException("Invalid email or password");
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AuthenticationException("Account is not active");
        }

        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        List<String> roles = user.getUserRoles().stream().map(ur -> ur.getRole().getName()).toList();
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roles);
        String rawRefreshToken = jwtService.generateRefreshToken(user.getId());
        saveRefreshToken(user, rawRefreshToken);

        // Load profile for response
        User fullUser = userRepository.findByIdWithProfile(user.getId()).orElse(user);
        fullUser.setUserRoles(user.getUserRoles());
        UserResponse userResponse = userMapper.toUserResponse(fullUser);
        return new AuthResponse(accessToken, rawRefreshToken, jwtService.getAccessTokenExpirationMs(), userResponse);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        String tokenHash = hashToken(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        if (!stored.isValid()) {
            throw new InvalidTokenException("Refresh token is expired or revoked");
        }

        // Rotate: revoke old, issue new
        stored.setRevokedAt(Instant.now());
        refreshTokenRepository.save(stored);

        User user = stored.getUser();
        List<String> roles = userRoleRepository.findByUserId(user.getId()).stream()
                .map(ur -> ur.getRole().getName()).toList();

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roles);
        String newRefreshToken = jwtService.generateRefreshToken(user.getId());
        saveRefreshToken(user, newRefreshToken);

        User fullUser = userRepository.findByIdWithProfile(user.getId()).orElse(user);
        fullUser.setUserRoles(user.getUserRoles());
        UserResponse userResponse = userMapper.toUserResponse(fullUser);
        return new AuthResponse(accessToken, newRefreshToken, jwtService.getAccessTokenExpirationMs(), userResponse);
    }

    @Transactional
    public MessageResponse logout(String userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
        return new MessageResponse("Logged out successfully");
    }

    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest request) {
        User user = userRepository.findByEmail(request.email()).orElse(null);
        // Always return success to prevent email enumeration
        if (user == null) {
            return new MessageResponse("If the email exists, a reset link will be sent");
        }

        String rawToken = UUID.randomUUID().toString();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(hashToken(rawToken))
                .expiresAt(Instant.now().plusSeconds(3600)) // 1 hour
                .build();
        passwordResetTokenRepository.save(resetToken);

        publishOutboxEvent("User", user.getId(), "USER_PASSWORD_RESET_REQUESTED",
                "{\"userId\":\"" + user.getId() + "\",\"email\":\"" + user.getEmail() + "\",\"resetToken\":\"" + rawToken + "\"}");

        return new MessageResponse("If the email exists, a reset link will be sent");
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        String tokenHash = hashToken(request.token());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid reset token"));

        if (!resetToken.isValid()) {
            throw new InvalidTokenException("Reset token is expired or already used");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);

        // Revoke all refresh tokens for security
        refreshTokenRepository.revokeAllByUserId(user.getId());

        return new MessageResponse("Password reset successfully");
    }

    private void saveRefreshToken(User user, String rawToken) {
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(rawToken))
                .expiresAt(Instant.now().plusMillis(jwtService.getRefreshTokenExpirationMs()))
                .build();
        refreshTokenRepository.save(refreshToken);
    }

    private void publishOutboxEvent(String aggregateType, String aggregateId, String eventType, String payload) {
        OutboxEvent event = OutboxEvent.builder()
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(payload)
                .build();
        outboxEventRepository.save(event);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
