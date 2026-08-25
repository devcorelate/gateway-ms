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
import java.time.ZonedDateTime;

@SpringBootApplication
@EnableDiscoveryClient
public class GatewayserverApplication {

	public static void main(String[] args) {
		SpringApplication.run(GatewayserverApplication.class, args);
	}

	@Bean
	public RouteLocator corelateRouteConfig(
			RouteLocatorBuilder routeLocatorBuilder,
			RedisRateLimiter redisRateLimiter,
			KeyResolver userOrIpKeyResolver) {
		return routeLocatorBuilder.routes()
				.route(p -> p
						.path("/corelate/accounts/**")
						.filters(f -> f.requestRateLimiter(config -> config
										.setRateLimiter(redisRateLimiter)
										.setKeyResolver(userOrIpKeyResolver))
								.rewritePath("/corelate/accounts/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("accountsCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri("lb://ACCOUNTS"))
				.route(p -> p
						.path("/corelate/forms/**")
						.filters(f -> f.requestRateLimiter(config -> config
										.setRateLimiter(redisRateLimiter)
										.setKeyResolver(userOrIpKeyResolver))
								.rewritePath("/corelate/forms/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("formsCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri("lb://FORMS"))
				.route(p -> p
						.path("/corelate/application/**")
						.filters(f -> f.requestRateLimiter(config -> config
										.setRateLimiter(redisRateLimiter)
										.setKeyResolver(userOrIpKeyResolver))
								.rewritePath("/corelate/application/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("applicationCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri("lb://APP")) // Ensure this matches the registered service name
				.route(p -> p
						.path("/corelate/orchestrator/**")
						.filters(f -> f.requestRateLimiter(config -> config
										.setRateLimiter(redisRateLimiter)
										.setKeyResolver(userOrIpKeyResolver))
								.rewritePath("/corelate/orchestrator/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("orchestratorCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri("lb://ORCHESTRATOR"))
				.route(p -> p
						.path("/corelate/data/**")
						.filters(f -> f.requestRateLimiter(config -> config
										.setRateLimiter(redisRateLimiter)
										.setKeyResolver(userOrIpKeyResolver))
								.rewritePath("/corelate/data/(?<segment>.*)", "/${segment}")
								.addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
								.circuitBreaker(config -> config.setName("dataORchestratorCircuitBreaker")
										.setFallbackUri("forward:/contactSupport")))
						.uri("lb://DATAORCHESTRATOR"))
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
		return new RedisRateLimiter(10, 20, 1);
	}

	@Bean
	KeyResolver userOrIpKeyResolver() {
		return exchange -> exchange.getPrincipal()
				.map(principal -> "user:" + principal.getName())
				.switchIfEmpty(Mono.defer(() -> {
					var remoteAddress = exchange.getRequest().getRemoteAddress();

					if (remoteAddress != null && remoteAddress.getAddress() != null) {
						return Mono.just("ip:" + remoteAddress.getAddress().getHostAddress());
					}

					return Mono.just("anonymous");
				}));
	}

}
