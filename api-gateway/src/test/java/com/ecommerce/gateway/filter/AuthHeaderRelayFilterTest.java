package com.ecommerce.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthHeaderRelayFilterTest {

    private final AuthHeaderRelayFilter filter = new AuthHeaderRelayFilter();

    @Test
    void filter_authenticatedUser_addsAllHeaders() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/test").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "user-123", "user@example.com",
                List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"), new SimpleGrantedAuthority("ROLE_ADMIN")));

        Mono<Void> result = filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(
                        Mono.just(new SecurityContextImpl(auth))));

        StepVerifier.create(result).verifyComplete();

        // Capture all invocations - the authenticated path should produce headers
        var captor = org.mockito.ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain, atLeastOnce()).filter(captor.capture());

        // Find the exchange that has X-User-Id header (authenticated path)
        ServerWebExchange authedExchange = captor.getAllValues().stream()
                .filter(e -> e.getRequest().getHeaders().getFirst("X-User-Id") != null)
                .findFirst()
                .orElse(null);

        assertThat(authedExchange).isNotNull();
        HttpHeaders headers = authedExchange.getRequest().getHeaders();
        assertThat(headers.getFirst("X-User-Id")).isEqualTo("user-123");
        assertThat(headers.getFirst("X-User-Email")).isEqualTo("user@example.com");
        assertThat(headers.getFirst("X-User-Roles")).isEqualTo("CUSTOMER,ADMIN");
        assertThat(headers.getFirst("X-Trace-Id")).isNotBlank();
    }

    @Test
    void filter_unauthenticated_addsOnlyTraceId() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/test").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        Mono<Void> result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();

        var captor = org.mockito.ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());

        HttpHeaders headers = captor.getValue().getRequest().getHeaders();
        assertThat(headers.getFirst("X-Trace-Id")).isNotBlank();
        assertThat(headers.getFirst("X-User-Id")).isNull();
        assertThat(headers.getFirst("X-User-Email")).isNull();
    }

    @Test
    void filter_orderIsMostNegative() {
        assertThat(filter.getOrder()).isEqualTo(-1);
    }
}
