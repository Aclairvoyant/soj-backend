# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a Spring Boot backend project for an online judge system (SOJ - Simple Online Judge). Built on Java 8 and Spring Boot 2.7.10, it features user management, problem solving, contest system, unified messaging, and forum functionality.

## Development Commands

### Build & Run
```bash
# Run the application  
mvn spring-boot:run

# Build the project
mvn clean package

# Run tests
mvn test

# Skip tests during build
mvn clean package -DskipTests
```

### Database Setup
1. Execute `sql/create_table.sql` to create the database schema
2. Configure database connection in `application.yml`
3. Execute `sql/unified_message_schema.sql` for message system tables

### Access Points
- API Documentation: `http://localhost:8081/api/doc.html` (Knife4j/Swagger)
- Base API URL: `http://localhost:8081/api`

## Architecture Overview

### Core System Architecture

**Multi-Layer Architecture**
- Controller Layer: REST API endpoints with authentication/authorization
- Service Layer: Business logic with interface/implementation pattern
- Data Access Layer: MyBatis Plus with custom XML mappers
- Infrastructure Layer: External integrations (Redis, RabbitMQ, ES, etc.)

**Key Subsystems**

**Contest System** - Complete competitive programming platform
- Contest management with ACM/OI/IOI modes
- Real-time ranking with caching
- Rating system with ELO-based calculations
- Virtual participation support
- Subtask-based judging for complex problems

**Judge System** - Code execution and evaluation
- Sandboxed code execution via OpenFeign
- Multiple language support with strategy pattern
- Subtask scoring with dependency resolution
- Real-time judge status updates via WebSocket

**Unified Message System** - Comprehensive messaging platform
- Admin broadcast messaging to all users
- Real-time push notifications via WebSocket
- Message aggregation and templating
- Emergency notification system
- User preference management

**Real-time Communication**
- WebSocket handlers for different contexts (general, contest)
- Session management for online users
- Broadcast and targeted messaging capabilities

### Data Layer Considerations

**Redis Usage Patterns**
- Session storage (String serialization)
- Cache storage (JSON serialization) 
- User preferences (Hash operations - ensure String values only)
- Real-time data like contest rankings

**Database Design**
- Logical deletion pattern (isDelete field)
- Audit fields (createTime, updateTime) on all entities
- Contest-specific tables for isolation
- Message system with template support

### Critical Integration Points

**External Services**
- Code sandbox via OpenFeign (judge-service)
- File storage: Tencent COS primary, Aliyun OSS backup
- Email notifications for system events
- WeChat integration for social login

**Message Queue Architecture**
- RabbitMQ for asynchronous processing
- Code judge queue for submission processing
- Message broadcasting for notifications
- Event-driven architecture with custom events

**Search Infrastructure**  
- Elasticsearch for post search with auto-sync jobs
- Redis caching layer for question data
- Scheduled tasks for data synchronization

### Common Development Patterns

**Authentication Flow**
- Session-based auth with Redis storage
- Custom annotations: `@AuthCheck`, `@LoginCheck`
- Role-based access control (user/admin/ban)
- AOP interceptors for logging and security

**API Response Pattern**
- All endpoints return `BaseResponse<T>` wrapper
- Consistent error handling via `GlobalExceptionHandler`
- Standard HTTP codes with custom business codes

**Service Layer Pattern**
- Interface-implementation separation
- Transaction management with `@Transactional`
- Event publishing for cross-service communication

### Development Considerations

**Redis Serialization Issues**
- Hash operations require String values - convert Boolean/Integer to String
- Use Jackson for complex object serialization
- Different serializers for different data types

**Contest System Complexity**
- Three distinct contest modes (ACM/OI/IOI) with different scoring
- Real-time ranking requires careful caching strategy
- Rating calculations are computationally intensive

**WebSocket Management**
- Session lifecycle management across server restarts
- Message broadcasting to specific user groups
- Connection pooling and cleanup

**Performance Optimization**
- Database connection pooling configured
- Redis cluster support with Redisson
- Elasticsearch bulk operations for large datasets
- Async processing for non-critical operations