package com.corelate.gatewayserver.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.PathMatcher;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String ROLE_ACCOUNTS = "ACCOUNTS";
    private static final String ROLE_APP = "APP";
    private static final String ROLE_FORM = "FORM";
    private static final String ROLE_DATA = "DATAORCHESTRATOR";
    private static final String ROLE_MESSAGE = "MESSAGE";
    private static final String ROLE_ORCHESTRATOR = "ORCHESTRATOR";
    private static final String AUTHORITY_APP = "ROLE_" + ROLE_APP;
    private static final String AUTHORITY_APPLICATION_SESSION_READ = "ROLE_APPLICATION_SESSION_READ";
    private static final String AUTHORITY_CAN_VIEW_WORKFLOW_SESSIONS = "CAN_VIEW_WORKFLOW_SESSIONS";
    private static final PathMatcher PATH_MATCHER = new AntPathMatcher();

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity serverHttpSecurity) {
        serverHttpSecurity.authorizeExchange(exchanges -> exchanges
                .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                .pathMatchers("/corelate/accounts/api/p/**").permitAll()

                .pathMatchers(HttpMethod.OPTIONS, "/corelate/application/**").permitAll()
                .pathMatchers(HttpMethod.OPTIONS, "/corelate/forms/**").permitAll()
                .pathMatchers(HttpMethod.OPTIONS, "/corelate/orchestrator/**").permitAll()

                .pathMatchers(HttpMethod.GET, "/corelate/orchestrator/v2/workflow/**").permitAll()
                .matchers(antPathMatcher(HttpMethod.GET, "/corelate/orchestrator/corelate/studio/workflows/**/access"))
                    .permitAll()
                .matchers(antPathMatcher(HttpMethod.GET, "/corelate/orchestrator/api/workflows/**/form-label-map"))
                    .permitAll()
                .pathMatchers(HttpMethod.GET, "/corelate/orchestrator/api/render-workflow/context").permitAll()
                .pathMatchers(HttpMethod.POST, "/corelate/orchestrator/api/render-workflow/actions").permitAll()

                .pathMatchers(HttpMethod.GET, "/corelate/application/mockapps/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/corelate/application/session-data/**").permitAll()
                .pathMatchers(HttpMethod.POST, "/corelate/application/session-data/**").permitAll()
                .pathMatchers(HttpMethod.PUT, "/corelate/application/session-data/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/corelate/application/session-element-data/**").permitAll()
                .pathMatchers(HttpMethod.GET, "/corelate/application/api/session-form-mappings/**").permitAll()
                .pathMatchers(HttpMethod.POST, "/corelate/application/api/session-form-mappings/**").permitAll()

                .pathMatchers(HttpMethod.GET, "/corelate/forms/builder/fetch/schema/**").permitAll()
                .pathMatchers(HttpMethod.POST, "/corelate/forms/builder/fetch/labels")
                    .permitAll()

                .pathMatchers("/corelate/accounts/**").hasRole(ROLE_ACCOUNTS)
                .pathMatchers("/corelate/application/**")
                    .hasAnyAuthority(
                            AUTHORITY_APP,
                            AUTHORITY_APPLICATION_SESSION_READ,
                            AUTHORITY_CAN_VIEW_WORKFLOW_SESSIONS)
                .pathMatchers("/corelate/forms/**").hasRole(ROLE_FORM)
                .pathMatchers(HttpMethod.GET, "/corelate/data/api/theme").permitAll()
                .pathMatchers("/corelate/data/**").hasRole(ROLE_DATA)
                .pathMatchers("/corelate/message/**", "/corelate/messages/**").hasRole(ROLE_MESSAGE)
                .pathMatchers("/corelate/orchestrator/**").hasRole(ROLE_ORCHESTRATOR)
                .anyExchange().denyAll()
                )
                .oauth2ResourceServer(oAuth2ResourceServerSpec -> oAuth2ResourceServerSpec
                        .jwt(jwtSpec -> jwtSpec.jwtAuthenticationConverter(grantedAuthoritiesExtractor())));
        serverHttpSecurity.csrf(csrfSpec -> csrfSpec.disable());
        return serverHttpSecurity.build();
    }

    private Converter<Jwt, Mono<AbstractAuthenticationToken>> grantedAuthoritiesExtractor() {
        JwtAuthenticationConverter jwtAuthenticationConverter =
                new JwtAuthenticationConverter();
        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter
                (new KeycloakRoleConverter());
        return new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter);
    }

    private static ServerWebExchangeMatcher antPathMatcher(HttpMethod method, String pattern) {
        return exchange -> {
            String path = exchange.getRequest().getPath().pathWithinApplication().value();
            boolean matches = method.equals(exchange.getRequest().getMethod()) && PATH_MATCHER.match(pattern, path);

            return matches
                    ? ServerWebExchangeMatcher.MatchResult.match()
                    : ServerWebExchangeMatcher.MatchResult.notMatch();
        };
    }

}
