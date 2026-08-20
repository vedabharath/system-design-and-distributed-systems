# 🎯 How do you handle concurrency at DB level when multiple users are modifying the same resource?

> **Topic:** Database Concurrency | **Difficulty:** 🟡 Medium  
> **Tags:** `#database` `#concurrency` `#locking` `#transactions`

---

## ⚡ Quick Answer (30 seconds)

> 💡 **TL;DR:** Database concurrency is handled through **locking mechanisms** (pessimistic or optimistic) and **isolation levels**. Pessimistic locking acquires locks before modifications preventing concurrent access, while optimistic locking uses version numbers to detect conflicts at commit time. Use pessimistic for high contention, optimistic for low contention scenarios.

---

## 📚 Detailed Answer

### 🔑 Key Concepts

| Concept | Description |
|---------|-------------|
| **Pessimistic Locking** | Lock resource before modification (`SELECT FOR UPDATE`) |
| **Optimistic Locking** | Detect conflicts at commit time using version/timestamp |
| **Isolation Levels** | DB guarantee levels: READ COMMITTED → SERIALIZABLE |
| **Row vs Table Locks** | Granularity of locking affects concurrency |
| **Deadlock** | Circular wait between transactions |

---

### 📖 Explanation

#### 1️⃣ Pessimistic Locking

> Assumes conflicts **will** happen, so locks the resource **before** modification.

```sql
-- Acquire exclusive lock on the row
BEGIN TRANSACTION;
SELECT * FROM accounts WHERE id = 123 FOR UPDATE;
-- ⏳ Other transactions will WAIT here until lock is released
UPDATE accounts SET balance = balance - 100 WHERE id = 123;
COMMIT;
```

| Aspect | Detail |
|--------|--------|
| **How** | `FOR UPDATE` acquires exclusive lock on selected rows |
| **Blocking** | Other transactions wait until lock released |
| **Release** | Lock released on `COMMIT` or `ROLLBACK` |

| ✅ Pros | ⚠️ Cons |
|---------|---------|
| Guarantees no conflicts | Reduces throughput |
| Simpler logic | Can cause deadlocks |
| Predictable behavior | Holds connections longer |

---

#### 2️⃣ Optimistic Locking

> Assumes conflicts are **rare**, checks for conflicts only at commit time.

```sql
-- 1. Read with version
SELECT id, balance, version FROM accounts WHERE id = 123;
-- Returns: id=123, balance=1000, version=5

-- 2. Update only if version matches
UPDATE accounts 
SET balance = 900, version = version + 1 
WHERE id = 123 AND version = 5;

-- 3. Check result
-- If affected_rows = 0 → someone else modified it → RETRY or FAIL
```

| ✅ Pros | ⚠️ Cons |
|---------|---------|
| Higher throughput | Retry logic needed |
| No blocking | Can fail under high contention |
| Better for read-heavy | More complex application code |

---

#### 3️⃣ Database Isolation Levels (Deep Dive)

> 💡 Isolation levels control **what data a transaction can see** when other transactions are running concurrently.

##### 🔴 Read Anomalies Explained

Before understanding isolation levels, understand the problems they solve:

| Anomaly | What Happens | Example |
|---------|--------------|---------|
| **Dirty Read** | Read uncommitted data from another txn | Txn A updates row, Txn B reads it, Txn A rollbacks → B has invalid data |
| **Non-Repeatable Read** | Same query returns different values | Read balance=100, another txn commits update, read again balance=80 |
| **Phantom Read** | Same query returns different rows | `SELECT COUNT(*) WHERE status='pending'` returns 5, then 6 |

---

##### 📊 Isolation Levels Comparison

| Level | Dirty Read | Non-Repeatable Read | Phantom Read | Performance | Use Case |
|-------|:----------:|:-------------------:|:------------:|:-----------:|----------|
| READ UNCOMMITTED | ✅ Possible | ✅ Possible | ✅ Possible | ⚡ Fastest | ❌ Almost never |
| READ COMMITTED | ❌ Prevented | ✅ Possible | ✅ Possible | ⚡ Fast | 🟢 Default PostgreSQL |
| REPEATABLE READ | ❌ Prevented | ❌ Prevented | ✅ Possible | 🟡 Medium | 🟢 Default MySQL |
| SERIALIZABLE | ❌ Prevented | ❌ Prevented | ❌ Prevented | 🔴 Slowest | 🔴 Financial |

---

##### 1️⃣ READ UNCOMMITTED (Lowest Isolation)

> ⚠️ Can read data that hasn't been committed yet (dirty reads).

```
Timeline:
┌─────────────────────────────────────────────────────────────┐
│ Txn A                    │ Txn B                            │
├─────────────────────────────────────────────────────────────┤
│ BEGIN                    │                                  │
│ UPDATE balance = 0       │                                  │
│   WHERE id = 1           │                                  │
│                          │ BEGIN                            │
│                          │ SELECT balance WHERE id = 1      │
│                          │ → Returns 0 ⚠️ (uncommitted!)    │
│ ROLLBACK ❌               │                                  │
│                          │ -- Txn B has WRONG data!         │
└─────────────────────────────────────────────────────────────┘
```

**When to use:** Almost never. Maybe for approximate analytics where accuracy isn't critical.

---

##### 2️⃣ READ COMMITTED (PostgreSQL Default)

> ✅ Only sees committed data. But same query can return different results.

```
Timeline:
┌─────────────────────────────────────────────────────────────┐
│ Txn A                    │ Txn B                            │
├─────────────────────────────────────────────────────────────┤
│ BEGIN                    │                                  │
│ SELECT balance WHERE id=1│                                  │
│ → Returns 100            │                                  │
│                          │ BEGIN                            │
│                          │ UPDATE balance = 80 WHERE id = 1 │
│                          │ COMMIT ✅                         │
│ SELECT balance WHERE id=1│                                  │
│ → Returns 80 ⚠️          │   (different from first read!)   │
│ COMMIT                   │                                  │
└─────────────────────────────────────────────────────────────┘
```

```sql
-- PostgreSQL uses this by default
SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
BEGIN;
SELECT balance FROM accounts WHERE id = 1; -- sees only committed data
COMMIT;
```

**When to use:** General-purpose applications, web apps, most CRUD operations.

---

##### 3️⃣ REPEATABLE READ (MySQL Default)

> ✅ Same row always returns same value within transaction. But new rows can appear.

```
Timeline:
┌─────────────────────────────────────────────────────────────┐
│ Txn A                    │ Txn B                            │
├─────────────────────────────────────────────────────────────┤
│ BEGIN                    │                                  │
│ SELECT * WHERE status =  │                                  │
│   'pending' → 5 rows     │                                  │
│                          │ BEGIN                            │
│                          │ INSERT (status='pending')        │
│                          │ COMMIT ✅                         │
│ SELECT * WHERE status =  │                                  │
│   'pending' → 6 rows ⚠️  │   (phantom row appeared!)        │
│ COMMIT                   │                                  │
└─────────────────────────────────────────────────────────────┘
```

```sql
-- MySQL uses this by default
SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;
BEGIN;
SELECT balance FROM accounts WHERE id = 1; -- 100
-- Even if another txn updates and commits, you still see 100
SELECT balance FROM accounts WHERE id = 1; -- still 100 ✅
COMMIT;
```

**When to use:** Reports, read-heavy workloads, when you need consistent reads within a transaction.

> 💡 **MySQL Note:** MySQL's REPEATABLE READ actually prevents phantom reads too using next-key locking!

---

##### 4️⃣ SERIALIZABLE (Highest Isolation)

> ✅ Transactions execute as if they were serial (one after another). No anomalies.

```
Timeline:
┌─────────────────────────────────────────────────────────────┐
│ Txn A                    │ Txn B                            │
├─────────────────────────────────────────────────────────────┤
│ BEGIN                    │                                  │
│ SELECT SUM(balance)      │                                  │
│   → 1000                 │                                  │
│                          │ BEGIN                            │
│                          │ UPDATE balance = balance + 100   │
│                          │   → BLOCKED ⏳ (waits for A)     │
│ SELECT SUM(balance)      │                                  │
│   → 1000 (consistent!)   │                                  │
│ COMMIT                   │                                  │
│                          │ → Now executes                   │
│                          │ COMMIT ✅                         │
└─────────────────────────────────────────────────────────────┘
```

```sql
SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;
-- All reads take predicate locks
-- Any conflicting write from other txn is blocked or aborted
SELECT SUM(balance) FROM accounts;
-- If conflict detected, one transaction will be aborted
-- ERROR: could not serialize access due to concurrent update
COMMIT;
```

**When to use:** 
- 🏦 Financial transactions
- 📊 Critical business reports
- ⚖️ When correctness > performance

---

##### 🔒 What Actually Gets Locked in SERIALIZABLE?

> 💡 **Key Insight:** SERIALIZABLE doesn't just lock rows you touch—it locks the **predicate** (the condition/range) to prevent phantoms.

###### Types of Locks in SERIALIZABLE

| Lock Type | What It Locks | Example |
|-----------|---------------|---------|
| **Row Lock** | Specific row by primary key | `WHERE id = 5` → locks row 5 |
| **Range Lock** | Range of values | `WHERE age BETWEEN 20 AND 30` → locks the range |
| **Predicate Lock** | Logical condition | `WHERE status = 'pending'` → locks all matching + future matches |
| **Gap Lock** | Gaps between index values | Prevents inserts between existing values |
| **Next-Key Lock** | Row + gap before it | MySQL's approach to prevent phantoms |

---

###### 🔵 MySQL (InnoDB) - Uses Next-Key Locking

```sql
-- Table: employees (id, salary) with index on salary
-- Existing rows: salary = 1000, 2000, 3000, 5000

SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;
SELECT * FROM employees WHERE salary BETWEEN 2000 AND 4000;
```

**What gets locked:**

```
Index on salary:
     1000      2000      3000           5000
       │         │         │              │
       ▼         ▼         ▼              ▼
    ───┼─────────┼─────────┼──────────────┼───
             │         │         │
             └────┬────┴────┬────┘
                  │         │
            ┌─────┴─────────┴─────┐
            │  LOCKED RANGE       │
            │  (2000, 3000, and   │
            │   gaps between)     │
            └─────────────────────┘

Locked:
✅ Row with salary = 2000
✅ Row with salary = 3000  
✅ Gap between 2000-3000 (no INSERT salary=2500 allowed)
✅ Gap between 3000-5000 (no INSERT salary=4000 allowed)
❌ Row with salary = 1000 (not locked)
❌ Row with salary = 5000 (not locked)
```

```sql
-- Another transaction trying to INSERT will BLOCK:
INSERT INTO employees (salary) VALUES (2500);  -- ⏳ BLOCKED!
INSERT INTO employees (salary) VALUES (4000);  -- ⏳ BLOCKED!
INSERT INTO employees (salary) VALUES (6000);  -- ✅ OK (outside range)
```

---

###### 🟢 PostgreSQL - Uses SSI (Serializable Snapshot Isolation)

> PostgreSQL doesn't use traditional locking for SERIALIZABLE. Instead, it uses **conflict detection**.

```sql
-- PostgreSQL tracks:
-- 1. What each transaction READ (rw-dependencies)
-- 2. What each transaction WROTE (wr-dependencies)
-- 3. Detects cycles → aborts one transaction

SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;
SELECT SUM(balance) FROM accounts WHERE branch = 'NYC';
-- PostgreSQL records: "This txn read accounts where branch='NYC'"
```

**How SSI Detects Conflicts:**

```
Scenario: Two transactions that would violate serializability

Txn A:                              Txn B:
┌─────────────────────────────┐    ┌─────────────────────────────┐
│ READ: branch = 'NYC'        │    │ READ: branch = 'LA'         │
│   (sees total = 1000)       │    │   (sees total = 500)        │
│                             │    │                             │
│ WRITE: branch = 'LA'        │    │ WRITE: branch = 'NYC'       │
│   (insert 100)              │    │   (insert 200)              │
└─────────────────────────────┘    └─────────────────────────────┘

Dependency Graph:
   Txn A ──rw──> Txn B  (A read what B will write)
   Txn B ──rw──> Txn A  (B read what A will write)
   
   🔴 CYCLE DETECTED! One transaction must abort.
```

```sql
-- PostgreSQL error when conflict detected:
ERROR: could not serialize access due to read/write dependencies among transactions
HINT: The transaction might succeed if retried.
```

---

###### 📊 Comparison: Lock-Based vs SSI

| Aspect | MySQL (Locking) | PostgreSQL (SSI) |
|--------|-----------------|-------------------|
| **Approach** | Prevent conflicts with locks | Detect conflicts, abort if needed |
| **Blocking** | Writers block readers | No blocking (optimistic) |
| **Performance** | Lower concurrency | Higher concurrency |
| **Failure mode** | Deadlock possible | Serialization failure (retry) |
| **Memory** | Lock memory | Transaction dependency tracking |

---

###### 🎯 Practical Example: What Gets Locked?

```sql
-- Scenario: Bank transfer with SERIALIZABLE

-- Table: accounts
-- id | name  | balance | branch
-- 1  | Alice | 1000    | NYC
-- 2  | Bob   | 500     | LA
-- 3  | Carol | 2000    | NYC

SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;

-- Query 1: Check NYC branch total
SELECT SUM(balance) FROM accounts WHERE branch = 'NYC';
-- MySQL: Locks rows 1, 3 + gaps where branch could be 'NYC'
-- PostgreSQL: Records read dependency on "branch = 'NYC'"

-- Query 2: Get specific account
SELECT * FROM accounts WHERE id = 1 FOR UPDATE;
-- Both: Explicit row lock on id = 1

-- Query 3: Range query
SELECT * FROM accounts WHERE balance > 500;
-- MySQL: Locks rows 1, 3 + range (500, +∞)
-- PostgreSQL: Records read dependency on "balance > 500"

COMMIT;
```

**Blocked Operations During This Transaction:**

| Operation | MySQL | PostgreSQL |
|-----------|-------|------------|
| `INSERT (branch='NYC')` | ⏳ Blocked | ✅ Allowed, but may abort at commit |
| `UPDATE accounts SET balance=600 WHERE id=2` | ✅ Allowed | ✅ Allowed |
| `UPDATE accounts SET balance=2000 WHERE id=2` | ⏳ Blocked (enters range) | May cause conflict |
| `INSERT (balance=1500)` | ⏳ Blocked (in range) | ✅ Allowed, may abort |

---

###### ⚠️ SERIALIZABLE Gotchas

| Issue | Description | Solution |
|-------|-------------|----------|
| **Full table lock** | Query without index → locks entire table | Always use indexed columns |
| **Gap lock contention** | Range queries lock gaps | Use point queries when possible |
| **Retry storms** | SSI aborts under high contention | Implement exponential backoff |
| **Lock escalation** | Too many row locks → table lock | Batch operations smaller |

```sql
-- ❌ BAD: No index on 'status' → locks whole table
SELECT * FROM orders WHERE status = 'pending' FOR UPDATE;

-- ✅ GOOD: Index exists → locks only matching rows + gaps
CREATE INDEX idx_status ON orders(status);
SELECT * FROM orders WHERE status = 'pending' FOR UPDATE;
```

---

##### 🔧 How Databases Implement Isolation

| Technique | Used By | How It Works |
|-----------|---------|--------------|
| **2PL (Two-Phase Locking)** | MySQL, SQL Server | Acquire locks, release all at end |
| **MVCC (Multi-Version Concurrency Control)** | PostgreSQL, Oracle | Keep multiple versions of rows |
| **SSI (Serializable Snapshot Isolation)** | PostgreSQL | MVCC + conflict detection |

<details>
<summary>🔍 MVCC Deep Dive (PostgreSQL)</summary>

```
Row Versions in PostgreSQL:
┌─────────────────────────────────────────────────────────────┐
│  Tuple Header                │ Data                         │
├─────────────────────────────────────────────────────────────┤
│  xmin=100 (created by txn)   │ balance=1000                 │
│  xmax=105 (deleted by txn)   │                              │
└─────────────────────────────────────────────────────────────┘

When Txn 105 updates:
- Old row: xmax = 105 (marks as "deleted" for txns after 105)
- New row: xmin = 105, xmax = 0, balance = 900

Txn 103 (started before 105):
- Sees old row (xmin=100 < 103, xmax=105 > 103) ✅

Txn 110 (started after 105):
- Sees new row (xmin=105 < 110) ✅
```

**Result:** Readers never block writers, writers never block readers!

</details>

---

##### 🎯 Choosing the Right Isolation Level

```
                    ┌─────────────────────────────────────┐
                    │         Need highest accuracy?       │
                    └──────────────┬──────────────────────┘
                                   │
                    ┌──────────────┴──────────────┐
                    ▼                             ▼
                   YES                           NO
                    │                             │
         ┌──────────┴──────────┐      ┌──────────┴──────────┐
         │    SERIALIZABLE     │      │   Same txn reads    │
         │   (financial ops)   │      │   same data always? │
         └─────────────────────┘      └──────────┬──────────┘
                                                 │
                                      ┌──────────┴──────────┐
                                      ▼                     ▼
                                     YES                   NO
                                      │                     │
                           ┌──────────┴──────────┐  ┌──────┴───────┐
                           │  REPEATABLE READ    │  │READ COMMITTED│
                           │   (reports, reads)  │  │  (general)   │
                           └─────────────────────┘  └──────────────┘
```

| Scenario | Recommended Level |
|----------|-------------------|
| Web app CRUD | READ COMMITTED |
| Generate reports | REPEATABLE READ |
| Bank transfers | SERIALIZABLE |
| Real-time analytics | READ COMMITTED (or UNCOMMITTED if approx OK) |
| Inventory management | REPEATABLE READ + row locks |

---

#### 4️⃣ Decision Guide: Which Approach?

| Scenario | 🏆 Recommended | Why |
|----------|---------------|-----|
| High contention (many writes to same rows) | Pessimistic | Avoid retry storms |
| Low contention (mostly reads) | Optimistic | Better throughput |
| Financial/critical operations | Pessimistic + SERIALIZABLE | Data integrity |
| Shopping cart updates | Optimistic | Conflicts acceptable |
| Flash sale inventory | Pessimistic + Queue | Prevent overselling |

---

### 💻 Code Example

**Spring Data JPA - Optimistic Locking:**

```java
@Entity
public class Account {
    @Id
    private Long id;
    
    private BigDecimal balance;
    
    @Version  // 🔑 JPA handles version check automatically
    private Long version;
}

@Service
public class AccountService {
    
    @Transactional
    @Retryable(value = OptimisticLockException.class, maxAttempts = 3)
    public void transfer(Long fromId, Long toId, BigDecimal amount) {
        Account from = accountRepository.findById(fromId)
            .orElseThrow(() -> new NotFoundException("Account not found"));
        Account to = accountRepository.findById(toId)
            .orElseThrow(() -> new NotFoundException("Account not found"));
        
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        
        // ⚠️ JPA checks version on save
        // Throws OptimisticLockException if stale
        accountRepository.save(from);
        accountRepository.save(to);
    }
}
```

<details>
<summary>🔍 Click to see Pessimistic Locking approach</summary>

```java
@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id")
    Optional<Account> findByIdWithLock(@Param("id") Long id);
}

@Service
public class AccountService {
    
    @Transactional
    public void transferPessimistic(Long fromId, Long toId, BigDecimal amount) {
        // 🔒 Locks acquired in consistent order to prevent deadlock
        Long firstId = Math.min(fromId, toId);
        Long secondId = Math.max(fromId, toId);
        
        Account first = accountRepository.findByIdWithLock(firstId).orElseThrow();
        Account second = accountRepository.findByIdWithLock(secondId).orElseThrow();
        
        // Now safely modify
        Account from = fromId.equals(firstId) ? first : second;
        Account to = toId.equals(firstId) ? first : second;
        
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
    }
}
```

</details>

---

### 🌍 Real-World Use Cases

| Use Case | Approach | Why |
|----------|----------|-----|
| 🛒 **E-commerce cart** | Optimistic | Low conflict, user retries acceptable |
| 🏦 **Bank transfer** | Pessimistic + SERIALIZABLE | Zero tolerance for inconsistency |
| ✈️ **Seat booking** | Pessimistic | Prevent double-booking |
| 👍 **Social media likes** | Optimistic | Eventually consistent is fine |
| 📦 **Inventory (flash sale)** | Pessimistic + Queue | Prevent overselling |

---

### 🎤 Follow-up Questions to Expect

| # | Question | Quick Hint |
|---|----------|------------|
| 1️⃣ | What happens in a deadlock and how do databases handle it? | DB detects cycles, kills one transaction |
| 2️⃣ | How does MVCC work in PostgreSQL? | Each row has xmin/xmax, readers don't block writers |
| 3️⃣ | When use distributed locks (Redis) vs DB locks? | Cross-service coordination → Redis; single DB → DB locks |
| 4️⃣ | How to handle OptimisticLockException in UI? | Retry with backoff, or show conflict to user |
| 5️⃣ | Shared vs Exclusive locks? | Shared = read (multiple OK), Exclusive = write (one only) |

---

### ⚠️ Common Mistakes to Avoid

| ❌ Mistake | ✅ Instead |
|-----------|-----------|
| Table-level locks for row operations | Use row-level locks (`FOR UPDATE`) |
| No retry logic for optimistic locking | Add `@Retryable` with backoff |
| Hold locks across user interactions | Lock only during DB operation |
| Random lock ordering | Always lock in consistent order (by ID) |
| SERIALIZABLE everywhere | Use only when truly needed |

---

### 🔗 Related

- 📁 **Implementation:** `implementations/payment-service/`
- 📄 **Design Doc:** `system-design/payment-system/saga-pattern.md`
- 🔗 **Related Q&A:** `interview-prep/databases/acid-properties.md`

---

<div align="center">

**Navigation**

[📑 All Database Questions](./README.md)

</div>

