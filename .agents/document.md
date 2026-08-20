# /document - Interview Q&A Documentation

## Usage
```
/document [question]
```

## Purpose
Document interview questions with comprehensive answers for future reference. **Each question gets its own dedicated file** for easy navigation and focused study.

## Examples
```
/document What is the difference between optimistic and pessimistic locking?
/document How does Kafka ensure message ordering?
/document Explain the CAP theorem
```

---

## Action Steps

1. **Parse the question** from user input
2. **Identify the topic** to determine target folder
3. **Generate filename** from question (kebab-case, max 50 chars)
4. **Create the Q&A file** using the format below with colors
5. **Save to:** `interview-prep/[topic]/[question-slug].md`

---

## File Structure (One File Per Question)

```
interview-prep/
├── databases/
│   ├── optimistic-vs-pessimistic-locking.md
│   ├── database-concurrency-handling.md
│   └── acid-properties-explained.md
├── kafka/
│   ├── message-ordering-guarantees.md
│   ├── consumer-group-rebalancing.md
│   └── exactly-once-semantics.md
├── redis/
│   ├── cache-invalidation-strategies.md
│   └── redis-cluster-vs-sentinel.md
├── distributed-systems/
│   ├── cap-theorem-explained.md
│   └── consistency-models.md
├── concurrency-java/
│   ├── synchronized-vs-reentrantlock.md
│   └── volatile-keyword-usage.md
└── rate-limiting/
    ├── token-bucket-algorithm.md
    └── sliding-window-rate-limiter.md
```

---

## Folder Routing

| Topic Keywords | Target Folder |
|----------------|---------------|
| Java, Thread, Lock, Concurrent, synchronized, volatile | `interview-prep/concurrency-java/` |
| Kafka, partition, consumer, producer, offset, broker | `interview-prep/kafka/` |
| Redis, cache, TTL, eviction, pub/sub | `interview-prep/redis/` |
| SQL, database, index, transaction, ACID, locking | `interview-prep/databases/` |
| CAP, consensus, replication, distributed | `interview-prep/distributed-systems/` |
| Rate limit, throttle, token bucket, sliding window | `interview-prep/rate-limiting/` |
| New/Other topic | `interview-prep/[topic-name]/` |

---

## Filename Convention

Convert question to kebab-case slug:
- "What is optimistic locking?" → `optimistic-locking.md`
- "How does Kafka handle partitioning?" → `kafka-partitioning.md`
- "Explain CAP theorem" → `cap-theorem-explained.md`

---

## Q&A Entry Format (With Colors & Formatting)

```markdown
# 🎯 [Question Text]

> **Topic:** [Category] | **Difficulty:** 🟢 Easy / 🟡 Medium / 🔴 Hard  
> **Tags:** `#tag1` `#tag2` `#tag3`

---

## ⚡ Quick Answer (30 seconds)

> 💡 **TL;DR:** A concise 2-3 sentence answer for quick recall during interviews.

---

## 📚 Detailed Answer

### 🔑 Key Concepts

| Concept | Description |
|---------|-------------|
| **Concept 1** | Brief description |
| **Concept 2** | Brief description |
| **Concept 3** | Brief description |

---

### 📖 Explanation

[Detailed explanation with how it works, why it matters, trade-offs]

Use formatting:
- **Bold** for important terms
- `code` for technical terms
- > Blockquotes for key insights

---

### 💻 Code Example

```java
// Well-commented code example
```

<details>
<summary>🔍 Click to see alternative approach</summary>

```java
// Alternative implementation
```

</details>

---

### 🌍 Real-World Use Cases

| Use Case | How It Applies |
|----------|----------------|
| 🛒 E-commerce | Description |
| 🏦 Banking | Description |
| 📱 Social Media | Description |

---

### 🎤 Follow-up Questions to Expect

| # | Question | Quick Hint |
|---|----------|------------|
| 1️⃣ | Follow-up question 1? | Brief hint |
| 2️⃣ | Follow-up question 2? | Brief hint |
| 3️⃣ | Follow-up question 3? | Brief hint |

---

### ⚠️ Common Mistakes to Avoid

| ❌ Mistake | ✅ Instead |
|-----------|-----------|
| Wrong approach | Correct approach |
| Wrong approach | Correct approach |

---

### 🔗 Related

- 📁 **Implementation:** `implementations/[relevant-service]/`
- 📄 **Design Doc:** `system-design/[relevant-design]/`
- 🔗 **Related Q&A:** `interview-prep/[topic]/[related-question].md`

---

<div align="center">

**Navigation**

[⬅️ Previous]() | [📑 All Questions](../README.md) | [Next ➡️]()

</div>
```

---

## Color Legend

| Symbol | Meaning |
|--------|---------|
| 🟢 | Easy difficulty |
| 🟡 | Medium difficulty |
| 🔴 | Hard difficulty |
| 💡 | Key insight / TL;DR |
| ⚡ | Quick answer |
| 🔑 | Key concepts |
| 💻 | Code example |
| ⚠️ | Warning / Mistake to avoid |
| ✅ | Correct approach |
| ❌ | Wrong approach |
| 🎯 | Main question |
| 📚 | Detailed content |
| 🌍 | Real-world application |
| 🎤 | Interview follow-up |
| 🔗 | Related links |

---

## Quality Checklist

Before completing, ensure:
- [ ] File saved in correct topic folder
- [ ] Filename is descriptive kebab-case
- [ ] Quick answer is under 30 seconds to speak
- [ ] Tables used for structured comparisons
- [ ] Code example is complete and runnable
- [ ] At least 3 follow-up questions included
- [ ] Emojis used consistently per section
- [ ] Related links point to actual files (if they exist)
