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
- **Jib**: Containerization with distroless base image
- **AWS ECR**: Container registry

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
- Distroless base image (95% CVE reduction)
- Immutable image tags for audit trail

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
- AWS CLI configured (for ECR deployment)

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

### Using Jib (Recommended for Production)

The project uses Google Jib with a distroless base image for optimal security and performance.

```bash
# Build and push to ECR (requires AWS authentication)
mvn clean compile jib:build

# Build to local Docker daemon
mvn clean compile jib:dockerBuild

# Run the local image
docker run -p 8072:8072 \
  689635266888.dkr.ecr.ap-southeast-1.amazonaws.com/bpmn/corelate_gateway_ms:latest
```

### Distroless Base Image Benefits

- **Security**: 95% CVE reduction compared to standard JRE images
- **Size**: ~30MB smaller than eclipse-temurin images
- **Production-ready**: Minimal attack surface, no shell utilities
- **Note**: No shell access - use Spring Boot Actuator for debugging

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

### CI/CD with GitHub Actions

The project includes automated builds and deployments:

**Triggers:**
- Push to `main` or `develop` branches
- Manual workflow dispatch

**Authentication:**
- AWS OIDC (no long-lived credentials)
- IAM Role: `arn:aws:iam::689635266888:role/GitHubActionsECRRole`

**Image Tags (all immutable):**
- Full commit SHA
- Short commit SHA (7 characters)
- branch-timestamp
- version-buildnumber-sha

**Required GitHub Secret:**
- `AWS_ROLE_ARN`: `arn:aws:iam::689635266888:role/GitHubActionsECRRole`

### ECR Configuration

- **Region**: ap-southeast-1
- **Registry**: 689635266888.dkr.ecr.ap-southeast-1.amazonaws.com
- **Repository**: bpmn/corelate_gateway_ms
- **Tag Immutability**: Enabled (recommended)
- **Image Scanning**: Recommended to enable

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

All actuator endpoints are exposed (required for distroless debugging):
- `/actuator/health` - Health status
- `/actuator/metrics` - Application metrics
- `/actuator/prometheus` - Prometheus metrics
- `/actuator/gateway/routes` - Gateway route information
- `/actuator/info` - Application information
- `/actuator/env` - Environment variables
- `/actuator/threaddump` - Thread dump for debugging
- `/actuator/heapdump` - Heap dump for memory analysis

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

### Debugging Without Shell Access

Since the distroless image has no shell, use actuator endpoints:

```bash
# Health check
curl http://localhost:8072/actuator/health

# View metrics
curl http://localhost:8072/actuator/metrics

# Get thread dump
curl http://localhost:8072/actuator/threaddump

# Download heap dump
curl http://localhost:8072/actuator/heapdump -O

# View environment
curl http://localhost:8072/actuator/env
```

## Development

### Project Structure

```
gatewayserver/
├── .github/
│   └── workflows/
│       └── build.yml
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

6. **Jib build failures**
   - Ensure AWS credentials are configured
   - Verify ECR repository exists
   - Check network connectivity to ECR
   - Verify IAM role has ECR push permissions

7. **Distroless container issues**
   - Cannot use `docker exec` - no shell available
   - Use actuator endpoints for debugging
   - Check logs via `docker logs` command
   - Verify all environment variables are set correctly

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

### JVM Options

The distroless image automatically configures optimal JVM settings for containers. Additional tuning can be done via environment variables:

```bash
# Example: Set max heap size
docker run -e JAVA_TOOL_OPTIONS="-Xmx512m" \
  689635266888.dkr.ecr.ap-southeast-1.amazonaws.com/bpmn/corelate_gateway_ms:latest
```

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

### Security Best Practices Implemented

✅ Distroless base image (no shell, minimal packages)  
✅ Non-root container user  
✅ Immutable image tags for audit trail  
✅ OIDC authentication (no static credentials)  
✅ IAM role with least privilege  
✅ OAuth2 JWT validation  
✅ Circuit breakers for resilience  
✅ 95% CVE reduction vs standard images  

### Recommended Additional Security

1. **Enable ECR image scanning** - Automatic vulnerability detection
2. **Set up vulnerability alerts** - Monitor for new CVEs
3. **Regular dependency updates** - Use Dependabot or similar
4. **Implement API rate limiting** - Per client/IP protection
5. **Use AWS WAF** - Additional layer of protection
6. **HTTPS in production** - TLS/SSL for all traffic
7. **Secrets management** - AWS Secrets Manager for sensitive data
8. **CORS configuration** - If serving browser clients
9. **Enable tag immutability** - Prevent image tag overwrites

### Current Security Status

⚠️ **Note**: Role-based restrictions are currently disabled (`.permitAll()`) for demo purposes. In production, uncomment the role checks:

```java
.pathMatchers("/corelate/accounts/**")
    .hasRole("ACCOUNTS")
```

## Version Information

- **Version**: 0.0.1-SNAPSHOT
- **Group ID**: com.corelate
- **Artifact ID**: gatewayserver
- **ECR Repository**: 689635266888.dkr.ecr.ap-southeast-1.amazonaws.com/bpmn/corelate_gateway_ms
- **Base Image**: gcr.io/distroless/java21-debian12

## Dependencies

Key dependencies and versions:
- Spring Boot: 3.2.3
- Spring Cloud: 2023.0.2
- OpenTelemetry: 1.32.0
- Jib Maven Plugin: 3.4.1
- JSR-305: 3.0.2 (for clean builds)

## License

[Add your license information here]

## Support

For issues or questions, contact the support team or use the fallback endpoint message system.

## Contributing

1. Follow Spring Boot coding conventions
2. Add tests for new features
3. Update documentation for configuration changes
4. Ensure circuit breakers are configured for new routes
5. Add appropriate security rules for new endpoints
6. Test with distroless image before pushing

## Changelog

### Version 0.0.1-SNAPSHOT
- Initial release with core gateway functionality
- OAuth2/Keycloak integration
- Circuit breaker implementation
- Redis rate limiting
- OpenTelemetry tracing
- Prometheus metrics export
- Distroless base image migration
- GitHub Actions CI/CD with ECR
- Immutable image tagging strategy
