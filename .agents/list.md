# /list - Browse Project Contents

## Usage
```
/list [category]
```

## Categories
- `systems` - List all system designs
- `interviews` - List all documented Q&A
- `implementations` - List all code implementations
- `all` - Complete project inventory

## Examples
```
/list systems
/list interviews
/list implementations
/list all
```

---

## Action Steps

1. **Parse the category** from user input
2. **Scan the appropriate directories**
3. **Generate formatted list** with status indicators

---

## Output Formats

### /list systems
```markdown
# System Designs

| System | HLD | LLD | Implementation | Status |
|--------|-----|-----|----------------|--------|
| rate-limiter | ✅ | ✅ | ✅ | Complete |
| azure-blob-storage | ✅ | ✅ | ✅ | Complete |
| notification-system | ✅ | 🚧 | 🚧 | In Progress |
| payment-system | ✅ | ❌ | ❌ | Design Only |

**Legend:** ✅ Done | 🚧 In Progress | ❌ Not Started
```

### /list interviews
```markdown
# Interview Q&A Documentation

| Topic | File | Questions | Last Updated |
|-------|------|-----------|--------------|
| Java Concurrency | concurrency-java.md | 15 | 2024-01-15 |
| Kafka | kafka-internals.md | 12 | 2024-01-10 |
| Redis | redis-internals.md | 8 | 2024-01-08 |
| Distributed Systems | distributed-systems.md | 20 | 2024-01-12 |

**Total Questions:** 55
```

### /list implementations
```markdown
# Code Implementations

| Service | Language | Tech Stack | Tests | Docs |
|---------|----------|------------|-------|------|
| rate-limiter-service | Java | Spring Boot, Redis | ✅ | ✅ |
| azure-blob-upload-service | Java | Spring Boot, Azure SDK | ✅ | ✅ |
| notification-service | Java | Spring Boot, Kafka | 🚧 | 🚧 |
| payment-service | Java | Spring Boot | ❌ | ❌ |
```

### /list all
Combines all above sections into one comprehensive report.

---

## Directory Mappings

| Category | Directories to Scan |
|----------|---------------------|
| systems | `system-design/*/` |
| interviews | `interview-prep/*.md` |
| implementations | `implementations/*/` |
| all | All of the above + `reusable-components/` |

---

## Status Detection

| Indicator | Condition |
|-----------|-----------|
| ✅ | File/folder exists with content |
| 🚧 | File exists but incomplete (TODO markers, empty sections) |
| ❌ | File/folder doesn't exist |

