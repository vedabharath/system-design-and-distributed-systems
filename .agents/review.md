# /review - Architecture Review

## Usage
```
/review [system-name or file-path]
```

## Purpose
Review existing designs for improvements, scalability issues, or missing components.

## Examples
```
/review rate-limiter
/review system-design/payment-system/
/review implementations/notification-service/
```

---

## Action Steps

1. **Locate the system** in `system-design/` and/or `implementations/`
2. **Read all related files** - HLD, LLD, code
3. **Analyze against checklist** below
4. **Generate review report** with actionable items

---

## Review Checklist

### Architecture
- [ ] Clear separation of concerns
- [ ] Appropriate design patterns used
- [ ] Single points of failure identified
- [ ] Horizontal scalability possible

### API Design
- [ ] RESTful conventions followed
- [ ] Proper HTTP status codes
- [ ] Versioning strategy
- [ ] Rate limiting considered

### Data Layer
- [ ] Appropriate database choice
- [ ] Indexes for query patterns
- [ ] Caching strategy defined
- [ ] Data consistency model clear

### Reliability
- [ ] Error handling comprehensive
- [ ] Retry mechanisms with backoff
- [ ] Circuit breakers where needed
- [ ] Graceful degradation planned

### Scalability
- [ ] Stateless services where possible
- [ ] Async processing for heavy tasks
- [ ] Database sharding considered
- [ ] CDN for static content

### Security
- [ ] Authentication/Authorization
- [ ] Input validation
- [ ] Secrets management
- [ ] HTTPS/TLS

### Observability
- [ ] Logging strategy
- [ ] Metrics collection
- [ ] Distributed tracing
- [ ] Health check endpoints

---

## Review Report Format

```markdown
# Architecture Review: [System Name]

**Date:** [Date]  
**Scope:** [What was reviewed]

## Summary
[2-3 sentence overall assessment]

## Strengths ✅
1. **[Strength 1]** - [Why it's good]
2. **[Strength 2]** - [Why it's good]

## Areas for Improvement ⚠️

### High Priority
| Issue | Impact | Recommendation |
|-------|--------|----------------|
| ... | ... | ... |

### Medium Priority
| Issue | Impact | Recommendation |
|-------|--------|----------------|
| ... | ... | ... |

### Nice to Have
- [ ] Enhancement 1
- [ ] Enhancement 2

## Missing Components 🔴
- [ ] Component 1 - [Why needed]
- [ ] Component 2 - [Why needed]

## Scalability Analysis

| Metric | Current | Target | Gap |
|--------|---------|--------|-----|
| RPS | ... | ... | ... |
| Latency p99 | ... | ... | ... |
| Storage | ... | ... | ... |

## Recommended Next Steps
1. [Action 1]
2. [Action 2]
3. [Action 3]
```

