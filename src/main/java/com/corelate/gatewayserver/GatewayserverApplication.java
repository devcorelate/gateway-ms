package com.corelate.gatewayserver;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;

@SpringBootApplication
@EnableDiscoveryClient
public class GatewayserverApplication {

	public static void main(String[] args) {
		SpringApplication.run(GatewayserverApplication.class, args);
	}

	@Bean
	public RouteLocator corelateRouteConfig(RouteLocatorBuilder routeLocatorBuilder,
			@org.springframework.beans.factory.annotation.Value("${ACCOUNTS_SERVICE_URI:lb://ACCOUNTS}") String accountsUri,
			@org.springframework.beans.factory.annotation.Value("${FORMS_SERVICE_URI:lb://FORMS}") String formsUri,
			@org.springframework.beans.factory.annotation.Value("${APP_SERVICE_URI:lb://APP}") String appUri,
			@org.springframework.beans.factory.annotation.Value("${ORCHESTRATOR_SERVICE_URI:lb://ORCHESTRATOR}") String orchestratorUri) {
		return routeLocatorBuilder.routes()
				.route(p -> p
						.path("/corelate/accounts/**")
						.filters(f -> f.rewritePath("/corelate/accounts/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("accountsCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri(accountsUri))
				.route(p -> p
						.path("/corelate/forms/**")
						.filters(f -> f.rewritePath("/corelate/forms/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("formsCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri(formsUri))
				.route(p -> p
						.path("/corelate/application/**")
						.filters(f -> f.rewritePath("/corelate/application/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("applicationCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri(appUri))
				.route(p -> p
						.path("/corelate/orchestrator/**")
						.filters(f -> f.rewritePath("/corelate/orchestrator/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("orchestratorCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri(orchestratorUri))
				.build();
	}

	@Bean
	public Customizer<ReactiveResilience4JCircuitBreakerFactory> defaultCustomizer() {
		return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
				.circuitBreakerConfig(CircuitBreakerConfig.ofDefaults())
				.timeLimiterConfig(TimeLimiterConfig.custom().timeoutDuration(Duration.ofSeconds(10))
						.build()).build());
	}

	@Bean
	public RedisRateLimiter redisRateLimiter() {
		return new RedisRateLimiter(1, 1, 1);
	}

	@Bean
	KeyResolver userKeyResolver() {
		return exchange -> Mono.justOrEmpty(exchange.getRequest().getHeaders().getFirst("user"))
				.defaultIfEmpty("anonymous");
	}

}
