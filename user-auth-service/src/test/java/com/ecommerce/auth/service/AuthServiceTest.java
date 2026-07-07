package com.ecommerce.auth.service;

import com.ecommerce.auth.domain.entity.*;
import com.ecommerce.auth.domain.enumtype.AuthProvider;
import com.ecommerce.auth.domain.enumtype.UserStatus;
import com.ecommerce.auth.dto.request.LoginRequest;
import com.ecommerce.auth.dto.request.RefreshTokenRequest;
import com.ecommerce.auth.dto.request.RegisterRequest;
import com.ecommerce.auth.dto.response.AuthResponse;
import com.ecommerce.auth.exception.AuthenticationException;
import com.ecommerce.auth.exception.DuplicateResourceException;
import com.ecommerce.auth.exception.InvalidTokenException;
import com.ecommerce.auth.mapper.UserMapper;
import com.ecommerce.auth.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;

    private AuthService authService;
    private UserMapper userMapper;

    @BeforeEach
    void setUp() {
        userMapper = new UserMapper();
        authService = new AuthService(userRepository, userProfileRepository, roleRepository,
                userRoleRepository, refreshTokenRepository, passwordResetTokenRepository,
                outboxEventRepository, passwordEncoder, jwtService, userMapper);
    }

    @Test
    void register_shouldSucceed_whenEmailIsNew() {
        RegisterRequest request = new RegisterRequest("test@example.com", "password123", "John", "Doe");

        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("user-id-1");
            u.setCreatedAt(Instant.now());
            u.setUpdatedAt(Instant.now());
            return u;
        });
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(roleRepository.findByName("CUSTOMER")).thenReturn(Optional.of(
                Role.builder().id("role-1").name("CUSTOMER").build()));
        when(userRoleRepository.save(any(UserRole.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateAccessToken(any(), any(), any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.register(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.user().email()).isEqualTo("test@example.com");
        verify(userRepository).save(any(User.class));
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    void register_shouldThrow_whenEmailExists() {
        RegisterRequest request = new RegisterRequest("existing@example.com", "password123", "John", "Doe");
        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void login_shouldSucceed_withValidCredentials() {
        LoginRequest request = new LoginRequest("test@example.com", "password123");

        User user = User.builder()
                .id("user-id-1")
                .email("test@example.com")
                .passwordHash("hashed")
                .status(UserStatus.ACTIVE)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        UserRole userRole = UserRole.builder().role(Role.builder().name("CUSTOMER").build()).build();
        user.setUserRoles(List.of(userRole));

        when(userRepository.findByEmailWithRoles("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(jwtService.generateAccessToken(any(), any(), any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findByIdWithProfile("user-id-1")).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.user().email()).isEqualTo("test@example.com");
    }

    @Test
    void login_shouldThrow_withInvalidPassword() {
        LoginRequest request = new LoginRequest("test@example.com", "wrong");

        User user = User.builder()
                .id("user-id-1")
                .email("test@example.com")
                .passwordHash("hashed")
                .status(UserStatus.ACTIVE)
                .authProvider(AuthProvider.LOCAL)
                .build();
        user.setUserRoles(List.of());

        when(userRepository.findByEmailWithRoles("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void login_shouldThrow_whenUserNotFound() {
        LoginRequest request = new LoginRequest("nonexistent@example.com", "password123");

        when(userRepository.findByEmailWithRoles("nonexistent@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void login_shouldThrow_whenAccountInactive() {
        LoginRequest request = new LoginRequest("test@example.com", "password123");

        User user = User.builder()
                .id("user-id-1")
                .email("test@example.com")
                .passwordHash("hashed")
                .status(UserStatus.INACTIVE)
                .authProvider(AuthProvider.LOCAL)
                .build();
        user.setUserRoles(List.of());

        when(userRepository.findByEmailWithRoles("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(AuthenticationException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void refresh_shouldThrow_whenTokenNotFound() {
        RefreshTokenRequest request = new RefreshTokenRequest("invalid-token");

        when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(request))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void refresh_shouldThrow_whenTokenExpired() {
        RefreshTokenRequest request = new RefreshTokenRequest("some-refresh-token");

        RefreshToken expiredToken = RefreshToken.builder()
                .id("rt-1")
                .user(User.builder().id("user-1").email("test@example.com").build())
                .tokenHash("hash")
                .expiresAt(Instant.now().minusSeconds(3600))
                .build();

        when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(expiredToken));

        assertThatThrownBy(() -> authService.refresh(request))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired or revoked");
    }

    @Test
    void refresh_shouldThrow_whenTokenRevoked() {
        RefreshTokenRequest request = new RefreshTokenRequest("some-refresh-token");

        RefreshToken revokedToken = RefreshToken.builder()
                .id("rt-1")
                .user(User.builder().id("user-1").email("test@example.com").build())
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revokedAt(Instant.now().minusSeconds(60))
                .build();

        when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> authService.refresh(request))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired or revoked");
    }
}
