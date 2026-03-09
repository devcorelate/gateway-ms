# Corelate Gateway Server

A Spring Cloud Gateway microservice that serves as the API Gateway for the Corelate platform, providing routing, security, rate limiting, circuit breaking, and distributed tracing capabilities.

## Overview

The Gateway Server acts as a single entry point for all client requests, routing them to appropriate microservices while providing cross-cutting concerns like authentication, authorization, monitoring, and resilience patterns.

## Technology Stack

- **Java**: 21
- **Spring Boot**: 3.2.3
- **Spring Cloud**: 2023.0.2
- **Spring Cloud Gateway**: Reactive gateway for routing and filtering
- **Spring Security**: OAuth2 Resource Server with JWT
- **Keycloak**: Identity and Access Management (IAM)
- **Redis**: Rate limiting and caching
- **Resilience4j**: Circuit breaker pattern implementation
- **Eureka Client**: Service discovery
- **OpenTelemetry**: Distributed tracing (v1.32.0)
- **Micrometer**: Metrics collection with Prometheus registry
- **Maven**: Build tool
- **Docker**: Containerization

## Features

### 1. API Gateway Routing
Routes requests to backend microservices:
- `/corelate/accounts/**` → ACCOUNTS service
- `/corelate/forms/**` → FORMS service
- `/corelate/application/**` → APP service
- `/corelate/orchestrator/**` → ORCHESTRATOR service

### 2. Security
- OAuth2 Resource Server with JWT authentication
- Keycloak integration for identity management
- Custom role converter for Keycloak realm roles
- Path-based authorization (currently in demo mode with permitAll)
- CSRF protection disabled for API gateway

### 3. Resilience Patterns
- Circuit breaker for each microservice route
- Fallback mechanism redirecting to `/contactSupport` endpoint
- Configurable circuit breaker parameters:
  - Sliding window size: 10 requests
  - Failure rate threshold: 50%
  - Wait duration in open state: 10 seconds
  - Permitted calls in half-open state: 2

### 4. Rate Limiting
- Redis-based rate limiting
- User-based rate limiting (1 request per second per user)
- Anonymous user support

### 5. Distributed Tracing
- Automatic correlation ID generation and propagation
- Request and response trace filters
- OpenTelemetry Java agent integration
- Trace ID and Span ID in log patterns

### 6. Monitoring & Observability
- Spring Boot Actuator endpoints exposed
- Prometheus metrics export
- Gateway-specific actuator endpoints
- Health checks for Docker containers
- Custom response headers (X-Response-Time)

### 7. Service Discovery
- Eureka client integration
- Load balancing with `lb://` URI scheme
- Automatic service registration

## Prerequisites

- Java 21 or higher
- Maven 3.9+
- Redis server (for rate limiting)
- Keycloak server (for authentication)
- Spring Cloud Config Server (optional, runs without it)
- Eureka Server (for service discovery)

## Configuration

### Application Configuration (`application.yml`)

Key configuration properties:

```yaml
spring:
  application:
    name: gatewayserver
  config:
    import: "optional:configserver:http://localhost:8071/"
  cloud:
    gateway:
      discovery:
        locator:
          enabled: true
          lowerCaseServiceId: true
  data:
    redis:
      host: localhost
      port: 6379
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: "http://localhost:7080/realms/master/protocol/openid-connect/certs"
```

### Environment-Specific Configuration

The application supports two Keycloak configurations:
- **Local**: `http://localhost:7080/realms/master/protocol/openid-connect/certs`
- **Cloud**: `https://kcloak.corelate.xyz/realms/corelate-qa/protocol/openid-connect/certs` (commented)

## Building the Application

### Using Maven

```bash
# Build the project
./mvnw clean package

# Skip tests
./mvnw clean package -DskipTests

# Run locally
./mvnw spring-boot:run
```

### Using Docker

```bash
# Build Docker image
docker build -t corelate/gatewayserver:v1.1 .

# Run container
docker run -p 8072:8072 \
  -e SPRING_PROFILES_ACTIVE=default \
  corelate/gatewayserver:v1.1
```

### Using Jib (Containerize without Docker)

```bash
# Build and push to registry
./mvnw compile jib:build

# Build to Docker daemon
./mvnw compile jib:dockerBuild
```

## Running the Application

### Local Development

1. Start required services:
   ```bash
   # Redis
   docker run -d -p 6379:6379 redis:alpine
   
   # Keycloak (example)
   docker run -d -p 7080:8080 \
     -e KEYCLOAK_ADMIN=admin \
     -e KEYCLOAK_ADMIN_PASSWORD=admin \
     quay.io/keycloak/keycloak:latest start-dev
   ```

2. Start the gateway server:
   ```bash
   ./mvnw spring-boot:run
   ```

3. Access the application:
   - Gateway: http://localhost:8072
   - Actuator: http://localhost:8072/actuator
   - Health: http://localhost:8072/actuator/health

### Docker Deployment

The Dockerfile uses multi-stage builds for optimized image size:
- Build stage: Maven with Eclipse Temurin 21
- Runtime stage: Eclipse Temurin 21 JRE Alpine
- Includes OpenTelemetry Java agent
- Runs as non-root user (spring:spring)
- Health check configured

## API Endpoints

### Gateway Routes

| Path | Target Service | Circuit Breaker |
|------|---------------|-----------------|
| `/corelate/accounts/**` | ACCOUNTS | accountsCircuitBreaker |
| `/corelate/forms/**` | FORMS | formsCircuitBreaker |
| `/corelate/application/**` | APP | applicationCircuitBreaker |
| `/corelate/orchestrator/**` | ORCHESTRATOR | orchestratorCircuitBreaker |

### Fallback Endpoint

- `GET /contactSupport` - Returns error message when circuit breaker opens

### Actuator Endpoints

- `/actuator/health` - Health status
- `/actuator/metrics` - Application metrics
- `/actuator/prometheus` - Prometheus metrics
- `/actuator/gateway/routes` - Gateway route information
- `/actuator/info` - Application information

## Architecture Components

### Filters

1. **RequestTraceFilter** (`@Order(1)`)
   - Generates or propagates correlation IDs
   - Adds `corelate-correlation-id` header to requests
   - Logs correlation ID for tracing

2. **ResponseTraceFilter**
   - Adds correlation ID to response headers
   - Enables end-to-end request tracking

3. **FilterUtility**
   - Utility class for managing correlation IDs
   - Header manipulation helpers

### Security Components

1. **SecurityConfig**
   - Configures OAuth2 Resource Server
   - Path-based authorization rules
   - JWT authentication converter
   - CSRF disabled for API gateway

2. **KeycloakRoleConverter**
   - Extracts roles from Keycloak JWT tokens
   - Converts realm roles to Spring Security authorities
   - Adds `ROLE_` prefix to roles

### Controllers

1. **FallbackController**
   - Handles circuit breaker fallback requests
   - Returns user-friendly error messages

## Monitoring & Metrics

### Prometheus Metrics

The application exposes Prometheus metrics at `/actuator/prometheus` including:
- HTTP request metrics
- JVM metrics
- Circuit breaker metrics
- Gateway route metrics
- Custom application metrics tagged with service name

### Distributed Tracing

- OpenTelemetry Java agent automatically instruments the application
- Trace and span IDs included in logs
- Correlation IDs propagated across services
- Log pattern: `%5p [gatewayserver,%X{trace_id},%X{span_id}]`

### Health Checks

Docker health check configuration:
- Interval: 30 seconds
- Timeout: 3 seconds
- Start period: 60 seconds
- Retries: 3

## Development

### Project Structure

```
gatewayserver/
├── src/
│   ├── main/
│   │   ├── java/com/corelate/gatewayserver/
│   │   │   ├── config/
│   │   │   │   ├── KeycloakRoleConverter.java
│   │   │   │   └── SecurityConfig.java
│   │   │   ├── controller/
│   │   │   │   └── FallbackController.java
│   │   │   ├── filters/
│   │   │   │   ├── FilterUtility.java
│   │   │   │   ├── RequestTraceFilter.java
│   │   │   │   └── ResponseTraceFilter.java
│   │   │   └── GatewayserverApplication.java
│   │   └── resources/
│   │       └── application.yml
│   └── test/
│       └── java/com/corelate/gatewayserver/
│           └── GatewayserverApplicationTests.java
├── Dockerfile
├── pom.xml
└── README.md
```

### Adding New Routes

To add a new microservice route, update the `corelateRouteConfig` bean in `GatewayserverApplication.java`:

```java
.route(p -> p
    .path("/corelate/newservice/**")
    .filters(f -> f.rewritePath("/corelate/newservice/(?<segment>.*)", "/${segment}")
        .addResponseHeader("X-Response-Time", ZonedDateTime.now().toString())
        .circuitBreaker(config -> config.setName("newserviceCircuitBreaker")
            .setFallbackUri("forward:/contactSupport")))
    .uri("lb://NEWSERVICE"))
```

### Configuring Security

Update `SecurityConfig.java` to add path-based authorization:

```java
.pathMatchers("/corelate/newservice/**")
    .hasRole("NEWSERVICE_USER")
```

## Configuration Properties

### Circuit Breaker Configuration

```yaml
resilience4j.circuitbreaker:
  configs:
    default:
      slidingWindowSize: 10
      permittedNumberOfCallsInHalfOpenState: 2
      failureRateThreshold: 50
      waitDurationInOpenState: 10000
```

### Gateway Configuration

```yaml
spring.cloud.gateway:
  httpclient:
    connect-timeout: 5000
    response-timeout: 60000
```

### Redis Configuration

```yaml
spring.data.redis:
  connect-timeout: 2s
  host: localhost
  port: 6379
  timeout: 1s
```

## Troubleshooting

### Common Issues

1. **Connection refused to Config Server**
   - Config import is optional, gateway will start without it
   - Check Config Server is running on port 8071

2. **Redis connection errors**
   - Ensure Redis is running on localhost:6379
   - Check Redis connection timeout settings

3. **JWT validation errors**
   - Verify Keycloak is running and accessible
   - Check `jwk-set-uri` configuration matches your Keycloak setup
   - Ensure realm name is correct

4. **Service not found (503 errors)**
   - Verify target microservices are registered with Eureka
   - Check service names match the `lb://` URIs in routes
   - Enable discovery locator in gateway configuration

5. **Circuit breaker always open**
   - Check backend service health
   - Review circuit breaker configuration
   - Monitor `/actuator/metrics` for circuit breaker state

### Debug Logging

Enable debug logging for gateway components:

```yaml
logging:
  level:
    com.corelate.gatewayserver: DEBUG
    org.springframework.cloud.gateway: DEBUG
    org.springframework.security: DEBUG
```

## Performance Tuning

### JVM Options (Docker)

The Dockerfile includes optimized JVM settings:
- `-XX:+UseContainerSupport` - Container-aware resource limits
- `-XX:MaxRAMPercentage=75.0` - Use 75% of container memory
- `-Djava.security.egd=file:/dev/./urandom` - Faster random number generation

### Gateway Timeouts

Adjust timeouts based on your backend services:
- `connect-timeout`: Time to establish connection
- `response-timeout`: Time to receive complete response

### Rate Limiting

Adjust Redis rate limiter configuration in `GatewayserverApplication.java`:

```java
// replenishRate, burstCapacity, requestedTokens
return new RedisRateLimiter(1, 1, 1);
```

## Security Considerations

1. **CSRF Protection**: Currently disabled for API gateway pattern
2. **CORS**: Configure CORS policies if needed for browser clients
3. **Rate Limiting**: Implement per-user and per-IP rate limiting
4. **JWT Validation**: Ensure proper JWT signature validation
5. **HTTPS**: Use HTTPS in production environments
6. **Secrets Management**: Use environment variables or secret managers for sensitive data

## Version Information

- **Version**: 1.1.0
- **Group ID**: com.corelate
- **Artifact ID**: gatewayserver
- **Docker Image**: devcorelate01/gatewayserver:v1.1

## License

[Add your license information here]

## Support

For issues or questions, contact the support team or use the fallback endpoint message system.

## Contributing

[Add contribution guidelines here]

## Changelog

### Version 1.1.0
- Initial release with core gateway functionality
- OAuth2/Keycloak integration
- Circuit breaker implementation
- Redis rate limiting
- OpenTelemetry tracing
- Prometheus metrics export
