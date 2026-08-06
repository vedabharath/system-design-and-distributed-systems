# /connect - Link Concepts to Implementations

## Usage
```
/connect [concept] to [implementation]
```

## Purpose
Document how theoretical concepts are applied in actual implementations, creating bidirectional references.

## Examples
```
/connect Token Bucket to rate-limiter-service
/connect Saga Pattern to payment-service
/connect Circuit Breaker to notification-service
/connect CQRS to order-service
```

---

## Action Steps

1. **Identify the concept** - Find or create documentation
2. **Locate the implementation** - Find the code that applies it
3. **Create cross-references:**
   - Add "Implementation" section to concept docs
   - Add "Concepts Applied" section to implementation README
4. **Document the mapping** with specific file/class references

---

## Update Locations

### For Concepts (interview-prep/ or system-design/)
Add section:
```markdown
## Implementation in This Repo

**Service:** `implementations/[service-name]/`

### Where It's Applied
| File | Class/Method | How Concept Is Used |
|------|--------------|---------------------|
| `src/.../TokenBucket.java` | `tryConsume()` | Implements token bucket algorithm |
| `src/.../RateLimiter.java` | `isAllowed()` | Applies rate limiting logic |

### Key Code Snippet
```java
// Actual code from implementation showing concept
```
```

### For Implementations (README.md)
Add section:
```markdown
## Concepts Applied

| Concept | Documentation | How It's Used Here |
|---------|---------------|-------------------|
| Token Bucket | [→ interview-prep/rate-limiting.md] | Core rate limiting algorithm |
| Redis Lua Scripts | [→ interview-prep/redis-internals.md] | Atomic operations |

### Learn More
- [Token Bucket Algorithm Explained](../interview-prep/rate-limiting.md#token-bucket)
- [HLD for Rate Limiter](../system-design/rate-limiter/HLD.md)
```

---

## Connection Registry

Maintain a registry in `system-design/concept-map.md`:

```markdown
# Concept to Implementation Map

| Concept | Implementation | Status |
|---------|----------------|--------|
| Token Bucket | rate-limiter-service | ✅ Implemented |
| Saga Pattern | payment-service | ✅ Implemented |
| Circuit Breaker | notification-service | 🚧 Planned |
| CQRS | order-service | ❌ Not started |
```

---

## Quality Checklist

- [ ] Concept documentation exists or created
- [ ] Implementation README updated
- [ ] Specific file paths referenced (not just folders)
- [ ] Code snippets show actual usage
- [ ] Bidirectional links work
- [ ] concept-map.md updated

