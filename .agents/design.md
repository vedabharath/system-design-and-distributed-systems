# /design - System Design Implementation

## Usage
```
/design [system-name]
```

## Purpose
Start or continue implementing a system design with HLD, LLD, and working code.

## Examples
```
/design url-shortener
/design notification-system
/design chat-application
/design payment-gateway
```

---

## Action Steps

1. **Check if system exists** in `system-design/[system-name]/`
2. **If new:** Create full folder structure and documents
3. **If exists:** Review current state and continue from where it left off
4. **Create/update implementation** in `implementations/[system-name]-service/`

---

## Folder Structure to Create

```
system-design/[system-name]/
├── HLD.md                  # High-Level Design
├── LLD.md                  # Low-Level Design  
├── capacity-estimation.md  # Scale calculations
└── interview-qa.md         # Common questions about this system

implementations/[system-name]-service/
├── src/
│   └── main/
│       ├── java/com/systemdesign/[name]/
│       │   ├── Application.java
│       │   ├── controller/
│       │   ├── service/
│       │   ├── model/
│       │   ├── repository/
│       │   └── config/
│       └── resources/
│           └── application.yml
├── build.gradle
├── Dockerfile
├── docker-compose.yml
└── README.md
```

---

## HLD.md Template

```markdown
# [System Name] - High Level Design

## 1. Requirements

### Functional Requirements
- FR1: ...
- FR2: ...

### Non-Functional Requirements
- NFR1: Scalability - handle X requests/sec
- NFR2: Availability - 99.9% uptime
- NFR3: Latency - p99 < 100ms

## 2. Capacity Estimation
- DAU: X million
- Read:Write ratio: X:1
- Storage: X TB/year
- Bandwidth: X Gbps

## 3. High-Level Architecture

```
[Client] → [Load Balancer] → [API Gateway] → [Services] → [Database]
```

## 4. Core Components
| Component | Responsibility |
|-----------|---------------|
| ... | ... |

## 5. Data Flow
1. Step 1
2. Step 2
3. Step 3

## 6. Technology Choices
| Component | Choice | Reason |
|-----------|--------|--------|
| Database | PostgreSQL | ACID compliance |
| Cache | Redis | Low latency |
| Queue | Kafka | High throughput |
```

---

## LLD.md Template

```markdown
# [System Name] - Low Level Design

## 1. API Design

### Endpoints
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/v1/... | Create ... |
| GET | /api/v1/... | Get ... |

### Request/Response Examples
...

## 2. Database Schema

### Tables
```sql
CREATE TABLE ... (
    id BIGSERIAL PRIMARY KEY,
    ...
);
```

### Indexes
...

## 3. Class Diagrams
...

## 4. Sequence Diagrams
...

## 5. Caching Strategy
- What to cache
- TTL policies
- Invalidation strategy

## 6. Error Handling
...

## 7. Security Considerations
...
```

---

## Implementation Standards

- **Language:** Java 17+ with Spring Boot 3.x
- **Build:** Gradle
- **Testing:** JUnit 5 + Mockito
- **Containerization:** Docker + docker-compose
- **Documentation:** README.md with setup instructions

