---
title: Project Structure
description: "Detailed overview of the codebase organization, package structure, and architectural patterns."
inclusion: always
---

# SOJ Backend - Project Structure

## Root Directory Structure
```
soj-backend/
├── src/main/java/com/sjdddd/sojbackend/    # Main application code
├── src/main/resources/                      # Configuration and resources
├── src/test/java/                          # Test code
├── sql/                                    # Database scripts
├── doc/                                    # Documentation
├── pom.xml                                # Maven configuration
├── Dockerfile                             # Container configuration
└── *.md                                   # API documentation files
```

## Main Package Structure

### Core Application
```
com.sjdddd.sojbackend/
├── MainApplication.java                    # Spring Boot main class
├── annotation/                            # Custom annotations
│   ├── AuthCheck.java                     # Authorization annotation
│   └── LoginCheck.java                    # Login validation annotation
├── aop/                                   # Aspect-oriented programming
│   ├── AuthInterceptor.java               # Authorization interceptor
│   ├── LogInterceptor.java                # Logging interceptor
│   └── LoginCheckInterceptor.java         # Login check interceptor
├── common/                                # Common utilities and responses
│   ├── BaseResponse.java                  # Standard API response wrapper
│   ├── DeleteRequest.java                 # Standard delete request DTO
│   ├── ErrorCode.java                     # Error code constants
│   ├── PageRequest.java                   # Pagination request DTO
│   └── ResultUtils.java                   # Response utility methods
```

### Configuration Layer
```
config/
├── AsyncConfig.java                       # Async processing configuration
├── CorsConfig.java                        # CORS configuration
├── Knife4jConfig.java                     # API documentation config
├── MessageQueueConfig.java                # RabbitMQ configuration
├── MyBatisPlusConfig.java                 # Database ORM configuration
├── RedisConfig.java                       # Redis configuration
├── RedissonConfig.java                    # Redisson distributed features
├── WebSocketConfig.java                   # WebSocket configuration
└── WxOpenConfig.java                      # WeChat integration config
```

### Constants & Enums
```
constant/
├── CommonConstant.java                    # General application constants
├── ContestConstant.java                   # Contest-specific constants
├── ContestEnum.java                       # Contest enumeration values
├── FileConstant.java                      # File handling constants
├── MqConstant.java                        # Message queue constants
├── MsgConstant.java                       # Messaging constants
└── UserConstant.java                      # User-related constants
```

### Controller Layer (REST API Endpoints)
```
controller/
├── ContestController.java                 # Contest management APIs
├── ContestRankingController.java          # Contest ranking APIs
├── ContestRegistrationController.java     # Contest registration APIs
├── ContestSubmitController.java           # Contest submission APIs
├── ContestVirtualController.java          # Virtual participation APIs
├── QuestionController.java                # Problem management APIs
├── RatingController.java                  # User rating APIs
├── UnifiedMessageController.java          # Messaging system APIs
├── UserController.java                    # User management APIs
├── WebSocketController.java               # WebSocket connection APIs
├── PostController.java                    # Forum post APIs
├── FileController.java                    # File upload/download APIs
└── AdminEmergencyNoticeController.java    # Emergency notification APIs
```

### Data Models
```
model/
├── dto/                                   # Data Transfer Objects
│   ├── contest/                           # Contest-related DTOs
│   ├── question/                          # Problem-related DTOs
│   ├── user/                              # User-related DTOs
│   ├── message/                           # Messaging DTOs
│   └── emergency/                         # Emergency notification DTOs
├── entity/                                # Database entities
│   ├── Contest.java                       # Contest entity
│   ├── Question.java                      # Problem entity
│   ├── User.java                          # User entity
│   ├── ContestRanking.java                # Contest ranking entity
│   ├── UnifiedMessage.java                # Message entity
│   └── [other entities]
├── enums/                                 # Enumeration classes
│   ├── ContestStatusEnum.java             # Contest status values
│   ├── ContestTypeEnum.java               # Contest type values
│   ├── JudgeInfoMessageEnum.java          # Judge result messages
│   └── MessageType.java                   # Message type classifications
├── event/                                 # Event classes for messaging
│   ├── MessageEvent.java                  # Generic message events
│   ├── AdminMessageEvent.java             # Admin message events
│   └── ContestRatingChangedEvent.java     # Rating change events
└── vo/                                    # View Objects (response DTOs)
    ├── contest/                           # Contest-related VOs
    ├── QuestionVO.java                    # Problem view object
    ├── UserVO.java                        # User view object
    └── UnifiedMessageVO.java              # Message view object
```

### Service Layer (Business Logic)
```
service/
├── [ServiceName].java                     # Service interfaces
└── impl/
    └── [ServiceName]Impl.java             # Service implementations

Key Services:
├── ContestService.java                    # Contest management
├── ContestRankingService.java             # Contest ranking logic
├── ContestRatingService.java              # Rating calculations
├── QuestionService.java                   # Problem management
├── QuestionSubmitService.java             # Submission handling
├── UserService.java                       # User management
├── UnifiedMessageService.java             # Messaging system
├── WebSocketService.java                  # Real-time communication
└── MessageEventPublisher.java             # Event publishing
```

### Data Access Layer
```
mapper/
├── [EntityName]Mapper.java                # MyBatis mapper interfaces
└── [corresponding XML files in resources/mapper/]

Key Mappers:
├── ContestMapper.java                     # Contest data access
├── QuestionMapper.java                    # Problem data access
├── UserMapper.java                        # User data access
├── ContestRankingMapper.java              # Ranking data access
└── UnifiedMessageMapper.java              # Message data access
```

### Judge System Architecture
```
judge/
├── JudgeManager.java                      # Judge orchestration
├── JudgeService.java                      # Judge service interface
├── JudgeServiceImpl.java                  # Judge service implementation
├── codesandbox/                           # Code execution sandbox
│   ├── CodeSandBox.java                   # Sandbox interface
│   ├── CodeSandBoxFactory.java            # Sandbox factory
│   ├── CodeSandBoxProxy.java              # Sandbox proxy
│   ├── impl/                              # Sandbox implementations
│   │   ├── RemoteSandBoxImpl.java         # Remote sandbox (production)
│   │   ├── ExampleSandBoxImpl.java        # Example implementation
│   │   └── ThirdPartySandBoxImpl.java     # Third-party integration
│   └── model/                             # Sandbox data models
│       ├── ExecuteCodeRequest.java        # Code execution request
│       ├── ExecuteCodeResponse.java       # Code execution response
│       └── JudgeInfo.java                 # Judge result information
└── strategy/                              # Judging strategies
    ├── JudgeStrategy.java                 # Strategy interface
    ├── DefaultJudgeStrategy.java          # Default judging logic
    ├── ContestJudgeStrategy.java          # Contest-specific judging
    ├── SubtaskScoreCalculator.java        # Subtask scoring
    └── SubtaskDependencyResolver.java     # Subtask dependencies
```

### Background Jobs & Scheduling
```
job/
├── cycle/                                 # Scheduled recurring jobs
│   ├── ContestRankingScheduler.java       # Contest ranking updates
│   ├── ContestStatusScheduler.java        # Contest status updates
│   ├── IncSyncPostToEs.java               # Incremental post sync to ES
│   └── IncSyncQuestionToRedis.java        # Question cache sync
└── once/                                  # One-time initialization jobs
    ├── FullSyncContestRanking.java        # Full ranking sync
    ├── FullSyncPostToEs.java              # Full post sync to ES
    └── FullSyncQuestionToRedis.java       # Full question sync
```

### Message Queue & Event Processing
```
mq/
├── CodeMqConsumer.java                    # Code submission consumer
├── CodeMqProducer.java                    # Code submission producer
├── CodeMqInitMain.java                    # MQ initialization
└── RecommendConfig.java                   # Recommendation configuration

listener/
├── MessageEventListener.java              # Message event handler
└── MessagePushEventListener.java          # Push notification handler
```

### Real-time Communication
```
websocket/
├── ContestWebSocketHandler.java           # Contest-specific WebSocket
└── GeneralWebSocketHandler.java           # General WebSocket handler

manager/
├── WebSocketSessionManager.java           # WebSocket session management
├── CosManager.java                        # Cloud storage management
└── RedisLimiterManager.java               # Rate limiting
```

### Utilities & Infrastructure
```
utils/
├── ApplicationContextUtils.java           # Spring context utilities
├── MailUtils.java                         # Email utilities
├── NetUtils.java                          # Network utilities
├── SpringContextUtils.java                # Spring utilities
└── SqlUtils.java                          # SQL utilities

exception/
├── BusinessException.java                 # Business logic exceptions
├── GlobalExceptionHandler.java            # Global exception handling
└── ThrowUtils.java                        # Exception utilities

feign/
└── UserFeignClient.java                   # External service client
```

## Resource Structure
```
src/main/resources/
├── application.yml                        # Main configuration
├── application-[env].yml                  # Environment-specific configs
├── mapper/                                # MyBatis XML mappers
│   ├── ContestMapper.xml
│   ├── QuestionMapper.xml
│   └── [other mapper XMLs]
├── banner.txt                             # Application startup banner
└── mail.setting                           # Email configuration
```

## Naming Conventions

### Package Naming
- Follow reverse domain notation: `com.sjdddd.sojbackend`
- Use lowercase with descriptive names
- Separate concerns into distinct packages

### Class Naming
- **Entities**: Singular nouns (e.g., `Contest`, `User`, `Question`)
- **DTOs**: Purpose + "Request/Response" (e.g., `ContestAddRequest`)
- **VOs**: Entity + "VO" (e.g., `ContestVO`, `UserVO`)
- **Services**: Entity + "Service" (e.g., `ContestService`)
- **Controllers**: Entity + "Controller" (e.g., `ContestController`)
- **Mappers**: Entity + "Mapper" (e.g., `ContestMapper`)

### Database Conventions
- **Table Names**: Lowercase with underscores (e.g., `contest`, `user_rating`)
- **Column Names**: Lowercase with underscores, meaningful names
- **Logical Deletion**: `isDelete` field (0=active, 1=deleted)
- **Audit Fields**: `createTime`, `updateTime` on all entities
- **Primary Keys**: `id` field with auto-generation

### API Conventions
- **REST Endpoints**: Follow RESTful principles
- **Response Format**: Consistent `BaseResponse<T>` wrapper
- **Error Handling**: Standardized error codes and messages
- **Authentication**: Session-based with custom annotations

This structure supports a scalable, maintainable architecture with clear separation of concerns and consistent patterns throughout the codebase.