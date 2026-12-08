---
title: Technology Stack
description: "Comprehensive overview of the technology stack, dependencies, and development practices."
inclusion: always
---

# SOJ Backend - Technology Stack

## Core Framework & Language
- **Java 8**: Primary programming language
- **Spring Boot 2.7.10**: Main application framework
- **Maven**: Dependency management and build tool

## Web Framework & API
- **Spring Web**: REST API development
- **Knife4j 4.4.0**: API documentation (Swagger/OpenAPI)
- **Spring AOP**: Aspect-oriented programming for cross-cutting concerns
- **Freemarker**: Template engine for email and document generation

## Database & Persistence
- **MySQL 8.0.33**: Primary relational database
- **MyBatis Plus 3.5.2**: ORM framework with enhanced MyBatis features
- **MyBatis 2.2.2**: SQL mapping framework
- **P6Spy 1.8.1**: SQL monitoring and logging

## Caching & Session Management
- **Redis**: Primary caching solution and session storage
- **Spring Session Data Redis**: Distributed session management
- **Redisson 3.21.3**: Advanced Redis client with distributed features
- **Spring Cache**: Caching abstraction layer

## Message Queue & Async Processing
- **RabbitMQ**: Message queue for asynchronous processing
- **Spring AMQP**: RabbitMQ integration
- **Spring Boot Async**: Asynchronous method execution

## Search & Analytics
- **Elasticsearch**: Full-text search for posts and content
- **Spring Data Elasticsearch**: Elasticsearch integration

## Real-time Communication
- **WebSocket**: Real-time bidirectional communication
- **Spring WebSocket**: WebSocket support for live updates

## External Integrations
- **OpenFeign 3.1.4**: HTTP client for microservice communication (judge service)
- **WeChat SDK 4.4.0**: WeChat integration for social login
- **Tencent COS**: Primary cloud object storage
- **Aliyun OSS**: Backup cloud object storage
- **JavaMail 1.6.2**: Email notifications

## Utilities & Libraries
- **Lombok**: Boilerplate code reduction
- **Hutool 5.8.8**: Java utility library
- **Apache Commons Lang3**: Common utility functions
- **Gson 2.9.1**: JSON serialization/deserialization
- **FastJSON 1.2.83**: Alternative JSON processing
- **EasyExcel 3.1.1**: Excel file processing

## Development & Testing
- **Spring Boot DevTools**: Development-time features
- **Spring Boot Test**: Testing framework
- **JUnit**: Unit testing (via Spring Boot Test)

## Configuration Management
- **YAML Configuration**: Application configuration via application.yml
- **Spring Profiles**: Environment-specific configurations (dev, test, prod)
- **Spring Boot Configuration Processor**: Configuration metadata generation

## Database Configuration
```yaml
Database: MySQL 8.0.33
Connection Pool: Default HikariCP (via Spring Boot)
ORM: MyBatis Plus with logical deletion
Transaction: Spring Transaction Management
```

## Redis Configuration
```yaml
Usage Patterns:
- Session Storage: String serialization
- Cache Storage: JSON serialization  
- User Preferences: Hash operations (String values only)
- Real-time Data: Contest rankings, live updates
```

## Build & Deployment
- **Maven**: Build lifecycle management
- **Spring Boot Maven Plugin**: Application packaging
- **Docker**: Containerization support (Dockerfile present)

## Development Commands
```bash
# Development
mvn spring-boot:run

# Build
mvn clean package
mvn clean package -DskipTests

# Testing
mvn test
```

## Architecture Patterns
- **Multi-layer Architecture**: Controller → Service → Mapper → Database
- **Interface-Implementation Pattern**: Service layer abstraction
- **Strategy Pattern**: Multiple judging strategies for different contest types
- **Factory Pattern**: Code sandbox implementations
- **Observer Pattern**: Event-driven messaging system
- **Proxy Pattern**: Code sandbox proxy for enhanced functionality

## Security & Authentication
- **Session-based Authentication**: Redis-backed sessions
- **Custom Annotations**: @AuthCheck, @LoginCheck for authorization
- **AOP Interceptors**: Security and logging aspects
- **Role-based Access Control**: User roles (user, admin, ban)

## Performance Optimizations
- **Connection Pooling**: Database connection management
- **Redis Clustering**: Distributed caching with Redisson
- **Async Processing**: Non-blocking operations for heavy tasks
- **Elasticsearch**: Optimized search with bulk operations
- **Caching Strategy**: Multi-level caching (Redis + local cache)

## Monitoring & Logging
- **P6Spy**: SQL execution monitoring
- **Custom Logging**: AOP-based request/response logging
- **Spring Boot Actuator**: (Can be added for production monitoring)

## External Service Dependencies
- **Judge Service**: External code execution sandbox (via OpenFeign)
- **Email Server**: SMTP configuration for notifications
- **Cloud Storage**: Tencent COS (primary), Aliyun OSS (backup)
- **WeChat API**: Social login integration