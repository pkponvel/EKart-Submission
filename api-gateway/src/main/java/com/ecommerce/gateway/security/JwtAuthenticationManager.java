package com.ecommerce.gateway.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationManager implements ReactiveAuthenticationManager {

    private final JwtUtil jwtUtil;

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        String token = authentication.getCredentials().toString();

        return Mono.just(token)
                .filter(jwtUtil::isTokenValid)
                .map(validToken -> {
                    String userId = jwtUtil.extractUserId(validToken);
                    String email = jwtUtil.extractEmail(validToken);
                    List<String> roles = jwtUtil.extractRoles(validToken);

                    List<SimpleGrantedAuthority> authorities = roles != null
                            ? roles.stream()
                                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                                .collect(Collectors.toList())
                            : List.of();

                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(userId, email, authorities);
                    auth.setDetails(validToken);
                    return (Authentication) auth;
                })
                .switchIfEmpty(Mono.error(new RuntimeException("Invalid or expired token")));
    }
}
