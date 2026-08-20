# /explain - Code/Concept Explanation

## Usage
```
/explain [file-path or concept]
```

## Purpose
Provide deep dive explanation of existing implementations or theoretical concepts.

## Examples
```
/explain implementations/rate-limiter-service/
/explain Token Bucket Algorithm
/explain Saga Pattern
/explain system-design/payment-system/saga-pattern.md
```

---

## Action Steps

### For Code Paths
1. **Read the code** at the specified path
2. **Analyze the structure** - classes, methods, dependencies
3. **Explain with sections:**
   - What it does (overview)
   - How it works (step-by-step)
   - Why decisions were made (trade-offs)
   - How to use it (examples)

### For Concepts
1. **Research the concept**
2. **Check if implemented** in this repo
3. **Explain with sections:**
   - Definition
   - How it works
   - When to use
   - Pros/Cons
   - Code example
   - Link to implementation if exists

---

## Explanation Format

```markdown
# Explanation: [Topic/Path]

## Overview
Brief 2-3 sentence summary.

## How It Works

### Step 1: [Name]
[Explanation with code snippets]

### Step 2: [Name]
[Explanation with code snippets]

...

## Key Design Decisions

| Decision | Chosen Approach | Alternatives | Why |
|----------|-----------------|--------------|-----|
| ... | ... | ... | ... |

## Trade-offs
- ✅ Advantage 1
- ✅ Advantage 2
- ⚠️ Trade-off 1
- ⚠️ Trade-off 2

## Usage Example
```java
// How to use this code/concept
```

## Related
- See also: [related file or concept]
- Documentation: [link]
```

---

## Depth Levels

Adjust explanation depth based on target:

| Target | Depth |
|--------|-------|
| Single file | Method-by-method breakdown |
| Directory | Component overview + key files deep dive |
| Concept | Theory + practical application |
| Algorithm | Step-by-step with visualizations |

