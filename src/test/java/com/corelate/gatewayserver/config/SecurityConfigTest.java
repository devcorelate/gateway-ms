package com.corelate.gatewayserver.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.util.stream.Stream;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

@SpringBootTest(
        classes = SecurityConfigTest.TestApplication.class,
        properties = {
                "spring.cloud.config.enabled=false",
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false",
                "spring.cloud.gateway.discovery.locator.enabled=false",
                "management.endpoint.health.probes.enabled=true",
                "management.health.redis.enabled=false"
        })
@AutoConfigureWebTestClient
class SecurityConfigTest {

    private static final SimpleGrantedAuthority PORTAL_WORKFLOW_RENDERER =
            new SimpleGrantedAuthority("ROLE_PORTAL_WORKFLOW_RENDERER");

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void anonymousRequestsCanAccessActuatorHealthEndpoint() {
        webTestClient
                .get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void anonymousRequestsCanAccessActuatorReadinessEndpoint() {
        webTestClient
                .get()
                .uri("/actuator/health/readiness")
                .exchange()
                .expectStatus().isOk();
    }

    @ParameterizedTest
    @MethodSource("rendererEndpoints")
    void anonymousRequestsCanAccessPublicRendererEndpoints(HttpMethod method, String path) {
        webTestClient
                .method(method)
                .uri(path)
                .exchange()
                .expectStatus().isOk();
    }

    @ParameterizedTest
    @MethodSource("publicPreflightEndpoints")
    void anonymousPreflightRequestsCanAccessRendererServiceAreas(String path) {
        webTestClient
                .method(HttpMethod.OPTIONS)
                .uri(path)
                .exchange()
                .expectStatus().isOk();
    }

    @ParameterizedTest
    @MethodSource("broadAdminEndpoints")
    void workflowRendererAuthorityCannotAccessBroadServiceEndpoints(HttpMethod method, String path) {
        exchangeWithAuthority(method, path, PORTAL_WORKFLOW_RENDERER)
                .expectStatus().isForbidden();
    }

    @Test
    void platformRolesContinueToAccessTheirServiceEndpoints() {
        exchangeWithAuthority(HttpMethod.GET, "/corelate/forms/builder/fetch/schema/form-123", "ROLE_FORM")
                .expectStatus().isOk();
        exchangeWithAuthority(HttpMethod.GET, "/corelate/forms/admin", "ROLE_FORM")
                .expectStatus().isOk();
        exchangeWithAuthority(HttpMethod.GET, "/corelate/orchestrator/v2/workflow/workflow-123", "ROLE_ORCHESTRATOR")
                .expectStatus().isOk();
        exchangeWithAuthority(HttpMethod.GET, "/corelate/orchestrator/admin", "ROLE_ORCHESTRATOR")
                .expectStatus().isOk();
        exchangeWithAuthority(HttpMethod.GET, "/corelate/application/admin", "ROLE_APP")
                .expectStatus().isOk();
        exchangeWithAuthority(HttpMethod.GET, "/corelate/accounts/admin", "ROLE_ACCOUNTS")
                .expectStatus().isOk();
    }

    @Test
    void anonymousRequestsCannotAccessProtectedServiceEndpoints() {
        webTestClient
                .get()
                .uri("/corelate/application/admin")
                .exchange()
                .expectStatus().isUnauthorized();
        webTestClient
                .get()
                .uri("/corelate/forms/admin")
                .exchange()
                .expectStatus().isUnauthorized();
        webTestClient
                .get()
                .uri("/corelate/orchestrator/admin")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    private WebTestClient.ResponseSpec exchangeWithAuthority(
            HttpMethod method,
            String path,
            String authority) {

        return exchangeWithAuthority(method, path, new SimpleGrantedAuthority(authority));
    }

    private WebTestClient.ResponseSpec exchangeWithAuthority(
            HttpMethod method,
            String path,
            SimpleGrantedAuthority authority) {

        return webTestClient
                .mutateWith(mockJwt().authorities(authority))
                .method(method)
                .uri(path)
                .exchange();
    }

    private static Stream<Arguments> rendererEndpoints() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/v2/workflow/workflow-123"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/v2/workflow/workflow-123/definition"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/corelate/studio/workflows/workflow-123/access"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/corelate/studio/workflows/folder/workflow-123/access"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/api/workflows/workflow-123/form-label-map"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/api/workflows/folder/workflow-123/form-label-map"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/api/render-workflow/context?ticket=ticket-123"),
                Arguments.of(HttpMethod.POST, "/corelate/orchestrator/api/render-workflow/actions"),
                Arguments.of(HttpMethod.GET, "/corelate/forms/builder/fetch/schema/form-123"),
                Arguments.of(HttpMethod.POST, "/corelate/forms/builder/fetch/labels"),
                Arguments.of(HttpMethod.GET, "/corelate/application/session-data/fetch/session-123"),
                Arguments.of(HttpMethod.GET, "/corelate/application/session-data/fetch/all"),
                Arguments.of(HttpMethod.POST, "/corelate/application/session-data/v2/add"),
                Arguments.of(HttpMethod.PUT, "/corelate/application/session-data/v2/update/session-123"),
                Arguments.of(HttpMethod.GET, "/corelate/application/session-element-data/fetch/data/workflow-123/with-label"),
                Arguments.of(HttpMethod.GET, "/corelate/application/mockapps/fetchall"),
                Arguments.of(HttpMethod.GET, "/corelate/application/mockapps/fetch/workflow-123/app-123"),
                Arguments.of(HttpMethod.POST, "/corelate/application/api/session-form-mappings/pair"),
                Arguments.of(HttpMethod.GET, "/corelate/application/api/session-form-mappings/session-123")
        );
    }

    private static Stream<String> publicPreflightEndpoints() {
        return Stream.of(
                "/corelate/application/session-data/v2/add",
                "/corelate/forms/builder/fetch/labels",
                "/corelate/orchestrator/v2/workflow/workflow-123"
        );
    }

    private static Stream<Arguments> broadAdminEndpoints() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/corelate/application/admin"),
                Arguments.of(HttpMethod.GET, "/corelate/forms/admin"),
                Arguments.of(HttpMethod.GET, "/corelate/orchestrator/admin"),
                Arguments.of(HttpMethod.GET, "/corelate/accounts/api/fetch/all/users")
        );
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(SecurityConfig.class)
    static class TestApplication {

        @Bean
        RouterFunction<ServerResponse> testRoutes() {
            return RouterFunctions.route(RequestPredicates.all(), request -> ServerResponse.ok().build());
        }

        @Bean
        ReactiveJwtDecoder reactiveJwtDecoder() {
            return token -> Mono.error(new JwtException("Only mock JWTs are used by security tests"));
        }
    }
}
