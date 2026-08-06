# 🎯 Tell me about a complex problem you solved recently?

> **Topic:** Real-World System Design | **Difficulty:** 🔴 Hard  
> **Tags:** `#behavioral` `#system-design` `#performance` `#kafka` `#caching` `#microservices`

---

## 📋 Context Card (Quick Reference)

| Attribute | Value |
|-----------|-------|
| **Company** | EGEN AI / Ahold Delhaize |
| **Role** | OMS Team Lead & Architect |
| **System** | Newton Order Service (NOS) |
| **Scale** | 500,000 orders/day (5L) |
| **Problem** | SLA degradation: 200ms → 2000ms |
| **Result** | SLA restored to <200ms, 10x throughput |

---

## ⚡ Quick Answer (30 seconds)

> 💡 **TL;DR:** As OMS Team Lead at EGEN AI, I optimized our Newton Order Service which handles 500K orders daily. Analytics queries degraded our API SLA from 200ms to 2s. I implemented 4 key solutions: **parallel downstream calls** (reduced latency 60%), **selective field projection** (reduced payload 70%), **Redis caching** for customer/item data (eliminated redundant calls), and **CQRS with Cosmos DB** for analytics (offloaded 40% traffic). Later scaled Kafka from 6→18 brokers when we expanded to multiple Ahold Delhaize brands.

---

## 🏗️ System Architecture

### High-Level Overview

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              OMS (Order Management System)                       │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                  │
│  ┌──────────┐     ┌──────────┐     ┌─────────────────────────────────────────┐  │
│  │  Client  │────▶│   UX/    │────▶│              Kafka                      │  │
│  │   USER   │     │  PRSIM   │     │  (ingestion, validation, enrichment,   │  │
│  └──────────┘     └──────────┘     │   fraud detection)                     │  │
│                                    └──────────────┬──────────────────────────┘  │
│                                                   │                              │
│                                                   ▼                              │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                    Newton Order Service (NOS)                            │    │
│  │  ┌─────────────┐  ┌─────────────────────────────────────────────────┐   │    │
│  │  │  PostgreSQL │  │              Downstream DILs                    │   │    │
│  │  │  (Order DB) │  │  ┌────────┐ ┌────────┐ ┌──────────┐ ┌────────┐ │   │    │
│  │  └─────────────┘  │  │ SLOT   │ │ ROUTE  │ │ CUSTOMER │ │  ITEM  │ │   │    │
│  │                   │  │  DIL   │ │  DIL   │ │   DIL    │ │  DIL   │ │   │    │
│  │  ┌─────────────┐  │  └────────┘ └────────┘ └──────────┘ └────────┘ │   │    │
│  │  │   Redis     │  │  ┌──────────┐ ┌────────┐                       │   │    │
│  │  │  (Cache)    │  │  │ PAYMENTS │ │  TAX   │                       │   │    │
│  │  └─────────────┘  │  │   DIL    │ │  DIL   │                       │   │    │
│  │                   │  └──────────┘ └────────┘                       │   │    │
│  │                   └─────────────────────────────────────────────────┘   │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                    │                                             │
│                                    ▼                                             │
│                          ┌─────────────────┐                                     │
│                          │     Kafka       │──────▶ Release Engine (4PM)         │
│                          │  (All Events)   │──────▶ Cubing                       │
│                          └─────────────────┘──────▶ Spectrum (Shopping/Delivery) │
│                                    │                                             │
│                                    ▼                                             │
│                          ┌─────────────────┐     ┌─────────────────┐            │
│                          │   Consumers     │────▶│    Cosmos DB    │            │
│                          │ (Delivery Events)│     │   (Analytics)   │            │
│                          └─────────────────┘     └─────────────────┘            │
│                                                                                  │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility |
|-----------|---------------|
| **NOS (Newton Order Service)** | Central order state management, aggregation layer |
| **DILs (Data Integration Layers)** | Slot, Route, Customer, Item, Payments, Tax services |
| **PostgreSQL** | Primary order data store |
| **Redis** | Caching layer for customer/item data |
| **Kafka** | Event bus for all order lifecycle events |
| **Cosmos DB** | Denormalized read store for analytics |
| **Release Engine** | 4PM daily release for order processing |
| **Spectrum** | Actual shopping, staging, and delivery |

---

## 🔴 The Problem

### Symptoms Observed

```
Before Optimization:
┌────────────────────────────────────────────────────────────────┐
│                     GET /orders/{id} API                        │
├────────────────────────────────────────────────────────────────┤
│  Expected SLA:    200ms (p99)                                   │
│  Actual SLA:      2000ms (p99)  ⚠️ 10x DEGRADATION             │
│  Error Rate:      5% (timeouts)                                 │
│  Daily Orders:    500,000                                       │
│  Peak QPS:        ~1,200 requests/sec                          │
└────────────────────────────────────────────────────────────────┘
```

### Root Cause Analysis

| Issue | Impact | Evidence |
|-------|--------|----------|
| **Sequential DIL calls** | 6 calls × 150ms = 900ms baseline | Traces showed waterfall pattern |
| **No field projection** | Fetching 100+ fields, using 10 | Payload size 50KB avg |
| **No caching** | Same customer/item fetched repeatedly | 70% cache-eligible requests |
| **Analytics queries** | Bulk queries overwhelming PostgreSQL | 40% traffic from analytics |
| **Full table scans** | Analytics querying all orders | Missing indexes, no read replica |

### Traffic Breakdown (Before)

```
Total Traffic: 100%
┌─────────────────────────────────────────────────────────────┐
│████████████████████████████████████████│░░░░░░░░░░░░░░░░░░░│
│         Operations (60%)                │   Analytics (40%) │
│         (Real-time needs)               │   (Bulk queries)  │
└─────────────────────────────────────────────────────────────┘
                                          ↑
                                   PROBLEM: Same DB, same API
                                   Analytics slowing Operations
```

---

## ✅ Solutions Implemented

### Solution 1️⃣: Parallel Downstream Calls

**Before (Sequential):**
```
Timeline (Sequential):
───────────────────────────────────────────────────▶ 900ms total

┌────────────────────────────────────────────────────────────────┐
│ Slot DIL   │ Route DIL  │ Customer   │ Item DIL  │ Payments │ Tax │
│   150ms    │   150ms    │   150ms    │   150ms   │  150ms   │150ms│
└────────────────────────────────────────────────────────────────┘
     │             │            │           │          │        │
     └─────────────┴────────────┴───────────┴──────────┴────────┘
                        Sequential = SUM of all
```

**After (Parallel):**
```
Timeline (Parallel):
───────────────────▶ 180ms total (slowest + overhead)

┌─────────────────┐
│   Slot DIL      │  150ms
├─────────────────┤
│   Route DIL     │  150ms
├─────────────────┤
│   Customer DIL  │  120ms    ← All execute simultaneously
├─────────────────┤
│   Item DIL      │  180ms    ← Slowest determines total
├─────────────────┤
│   Payments DIL  │  100ms
├─────────────────┤
│   Tax DIL       │  80ms
└─────────────────┘

Total = MAX(all) + 30ms overhead = 180ms
```

**Implementation:**
```java
@Service
public class OrderAggregationService {
    
    public OrderDTO getOrder(String orderId) {
        Order order = orderRepository.findById(orderId);
        
        // 🚀 Parallel execution using CompletableFuture
        CompletableFuture<SlotInfo> slotFuture = 
            CompletableFuture.supplyAsync(() -> slotDilClient.getSlot(order.getSlotId()));
        
        CompletableFuture<RouteInfo> routeFuture = 
            CompletableFuture.supplyAsync(() -> routeDilClient.getRoute(order.getRouteId()));
        
        CompletableFuture<CustomerInfo> customerFuture = 
            CompletableFuture.supplyAsync(() -> customerDilClient.getCustomer(order.getCustomerId()));
        
        CompletableFuture<List<ItemInfo>> itemsFuture = 
            CompletableFuture.supplyAsync(() -> itemDilClient.getItems(order.getItemIds()));
        
        CompletableFuture<PaymentInfo> paymentFuture = 
            CompletableFuture.supplyAsync(() -> paymentsDilClient.getPayment(order.getPaymentId()));
        
        CompletableFuture<TaxInfo> taxFuture = 
            CompletableFuture.supplyAsync(() -> taxDilClient.getTax(order.getTaxId()));
        
        // Wait for all with timeout
        CompletableFuture.allOf(slotFuture, routeFuture, customerFuture, 
                               itemsFuture, paymentFuture, taxFuture)
                        .get(500, TimeUnit.MILLISECONDS);
        
        return OrderDTO.builder()
            .order(order)
            .slot(slotFuture.get())
            .route(routeFuture.get())
            .customer(customerFuture.get())
            .items(itemsFuture.get())
            .payment(paymentFuture.get())
            .tax(taxFuture.get())
            .build();
    }
}
```

**Impact:**
| Metric | Before | After | Improvement |
|--------|--------|-------|-------------|
| Latency (p99) | 900ms | 210ms | **77% reduction** |
| Thread pool | N/A | 50 threads | Bounded execution |

---

### Solution 2️⃣: Selective Field Projection

**Before:**
```json
// Fetching entire order object (50KB)
GET /orders/12345

Response: {
  "orderId": "12345",
  "customer": { /* 100+ fields */ },
  "items": [ /* 50 items × 30 fields each */ ],
  "payments": { /* 40 fields */ },
  "history": [ /* 200 audit entries */ ],
  // ... 100+ more fields
}
```

**After:**
```json
// Selective projection (5KB)
GET /orders/12345?fields=orderId,status,customer.name,items.sku,total

Response: {
  "orderId": "12345",
  "status": "DELIVERED",
  "customer": { "name": "John Doe" },
  "items": [{ "sku": "ABC123" }],
  "total": 150.00
}
```

**Implementation:**
```java
@GetMapping("/orders/{orderId}")
public ResponseEntity<OrderDTO> getOrder(
    @PathVariable String orderId,
    @RequestParam(required = false) Set<String> fields) {
    
    OrderDTO order = orderService.getOrder(orderId);
    
    if (fields != null && !fields.isEmpty()) {
        return ResponseEntity.ok(projectFields(order, fields));
    }
    return ResponseEntity.ok(order);
}

// GraphQL-style field projection
private OrderDTO projectFields(OrderDTO order, Set<String> fields) {
    ObjectMapper mapper = new ObjectMapper();
    FilterProvider filters = new SimpleFilterProvider()
        .addFilter("fieldFilter", 
            SimpleBeanPropertyFilter.filterOutAllExcept(fields));
    
    return mapper.convertValue(
        mapper.writer(filters).writeValueAsString(order),
        OrderDTO.class);
}
```

**Impact:**
| Metric | Before | After | Improvement |
|--------|--------|-------|-------------|
| Avg Payload | 50 KB | 5 KB | **90% reduction** |
| Network I/O | 25 GB/day | 2.5 GB/day | **90% reduction** |
| Serialization time | 15ms | 2ms | **87% reduction** |

---

### Solution 3️⃣: Redis Caching for Customer & Item Data

**Why Cache These?**
```
Analysis of 500K daily orders:
┌─────────────────────────────────────────────────────────────┐
│ Customer Data:                                               │
│   - 500K orders from ~50K unique customers                  │
│   - Average 10 orders per customer per day                  │
│   - Same customer data fetched 10x unnecessarily            │
│   - Cache hit potential: 90%                                │
├─────────────────────────────────────────────────────────────┤
│ Item Data:                                                   │
│   - 80% of orders contain top 1000 items                    │
│   - Item data rarely changes (once per day)                 │
│   - Cache hit potential: 80%                                │
└─────────────────────────────────────────────────────────────┘
```

**Implementation:**
```java
@Service
public class CustomerService {
    
    @Cacheable(value = "customers", key = "#customerId", 
               unless = "#result == null")
    public CustomerInfo getCustomer(String customerId) {
        return customerDilClient.getCustomer(customerId);
    }
}

@Service  
public class ItemService {
    
    @Cacheable(value = "items", key = "#itemId",
               unless = "#result == null")
    public ItemInfo getItem(String itemId) {
        return itemDilClient.getItem(itemId);
    }
    
    // Batch fetch with cache
    public List<ItemInfo> getItems(List<String> itemIds) {
        List<ItemInfo> result = new ArrayList<>();
        List<String> uncachedIds = new ArrayList<>();
        
        // Check cache first
        for (String id : itemIds) {
            ItemInfo cached = redisTemplate.opsForValue().get("items:" + id);
            if (cached != null) {
                result.add(cached);
            } else {
                uncachedIds.add(id);
            }
        }
        
        // Batch fetch uncached
        if (!uncachedIds.isEmpty()) {
            List<ItemInfo> fetched = itemDilClient.getItemsBatch(uncachedIds);
            fetched.forEach(item -> {
                redisTemplate.opsForValue().set(
                    "items:" + item.getId(), item, 1, TimeUnit.HOURS);
                result.add(item);
            });
        }
        
        return result;
    }
}
```

**Redis Configuration:**
```yaml
spring:
  redis:
    host: redis-cluster.internal
    port: 6379
    lettuce:
      pool:
        max-active: 100
        max-idle: 50

cache:
  customers:
    ttl: 30m      # Customer data TTL
    max-size: 100000
  items:
    ttl: 1h       # Item data TTL (refreshed daily)
    max-size: 50000
```

**Impact:**
| Metric | Before | After | Improvement |
|--------|--------|-------|-------------|
| Customer DIL calls/day | 500K | 50K | **90% reduction** |
| Item DIL calls/day | 2.5M | 500K | **80% reduction** |
| Cache hit rate | 0% | 85% | - |
| Avg latency (cached) | 150ms | 5ms | **97% reduction** |

---

### Solution 4️⃣: CQRS with Cosmos DB for Analytics

> 💡 **Key Insight:** Analytics only cared about **DELIVERED** orders. Why query live operational DB?

**CQRS Pattern Implementation:**

```
┌─────────────────────────────────────────────────────────────────┐
│                     CQRS Architecture                            │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  WRITE PATH (Operational)          READ PATH (Analytics)         │
│  ─────────────────────────         ────────────────────────      │
│                                                                  │
│  ┌──────────────┐                  ┌──────────────────────┐     │
│  │     NOS      │                  │    Analytics Apps     │     │
│  │   (CRUD)     │                  │                      │     │
│  └──────┬───────┘                  └──────────┬───────────┘     │
│         │                                     │                  │
│         ▼                                     ▼                  │
│  ┌──────────────┐                  ┌──────────────────────┐     │
│  │  PostgreSQL  │                  │     Cosmos DB        │     │
│  │  (Source of  │                  │  (Denormalized,      │     │
│  │   Truth)     │                  │   Pre-aggregated)    │     │
│  └──────┬───────┘                  └──────────────────────┘     │
│         │                                     ▲                  │
│         ▼                                     │                  │
│  ┌──────────────┐      ┌─────────────────────┴────────┐        │
│  │    Kafka     │─────▶│  Delivery Event Consumer      │        │
│  │  (Events)    │      │  (Hydrates & Writes to Cosmos)│        │
│  └──────────────┘      └──────────────────────────────┘        │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

**Consumer Implementation:**
```java
@KafkaListener(
    topics = "order-events",
    groupId = "analytics-cosmos-consumer",
    containerFactory = "deliveryEventsListenerFactory"
)
public void handleDeliveryEvent(OrderEvent event) {
    if (event.getStatus() != OrderStatus.DELIVERED) {
        return; // Only process delivered orders
    }
    
    // Hydrate with all downstream data UPFRONT
    Order order = orderRepository.findById(event.getOrderId());
    
    // Parallel fetch all related data
    CompletableFuture<CustomerInfo> customerFuture = ...;
    CompletableFuture<List<ItemInfo>> itemsFuture = ...;
    CompletableFuture<SlotInfo> slotFuture = ...;
    CompletableFuture<RouteInfo> routeFuture = ...;
    CompletableFuture<PaymentInfo> paymentFuture = ...;
    
    CompletableFuture.allOf(...).join();
    
    // Create denormalized document
    AnalyticsOrder analyticsOrder = AnalyticsOrder.builder()
        .orderId(order.getId())
        .orderDate(order.getCreatedAt())
        .deliveryDate(event.getTimestamp())
        .customerName(customerFuture.get().getName())
        .customerRegion(customerFuture.get().getRegion())
        .totalAmount(order.getTotal())
        .itemCount(itemsFuture.get().size())
        .items(itemsFuture.get().stream()
            .map(i -> new ItemSummary(i.getSku(), i.getName(), i.getPrice()))
            .collect(toList()))
        .slotType(slotFuture.get().getType())
        .routeId(routeFuture.get().getId())
        .paymentMethod(paymentFuture.get().getMethod())
        .brand(order.getBrand())  // For multi-brand support
        .build();
    
    // Write to Cosmos DB
    cosmosContainer.upsertItem(analyticsOrder);
}
```

**Cosmos DB Document Structure:**
```json
{
  "id": "ORD-12345",
  "partitionKey": "2024-01",  // Partition by month
  "orderId": "ORD-12345",
  "orderDate": "2024-01-15T10:30:00Z",
  "deliveryDate": "2024-01-16T14:00:00Z",
  "customerName": "John Doe",
  "customerRegion": "Northeast",
  "brand": "Giant",
  "totalAmount": 150.00,
  "itemCount": 12,
  "items": [
    {"sku": "ABC123", "name": "Milk", "price": 3.99},
    {"sku": "XYZ789", "name": "Bread", "price": 2.49}
  ],
  "slotType": "MORNING",
  "paymentMethod": "CREDIT_CARD",
  "_ts": 1705420800
}
```

**Impact:**
| Metric | Before | After | Improvement |
|--------|--------|-------|-------------|
| Analytics traffic to NOS | 40% | 0% | **100% offloaded** |
| Analytics query latency | 2000ms | 50ms | **97% reduction** |
| PostgreSQL CPU | 85% | 45% | **47% reduction** |
| Operational API latency | 2000ms | 180ms | **91% reduction** |

---

## 📊 Overall Results

### Before vs After Metrics

| Metric | Before | After | Improvement |
|--------|--------|-------|-------------|
| **GET API p99 Latency** | 2000ms | 180ms | ✅ **91% reduction** |
| **Error Rate** | 5% | 0.1% | ✅ **98% reduction** |
| **PostgreSQL CPU** | 85% | 45% | ✅ **47% reduction** |
| **Network I/O** | 25 GB/day | 5 GB/day | ✅ **80% reduction** |
| **Customer DIL Calls** | 500K/day | 50K/day | ✅ **90% reduction** |
| **Throughput** | 800 req/s | 3000 req/s | ✅ **3.75x increase** |

### Latency Breakdown (Final)

```
Final GET /orders/{id} Latency: ~180ms
┌─────────────────────────────────────────────────────────────┐
│ Component               │ Time    │ Notes                   │
├─────────────────────────────────────────────────────────────┤
│ PostgreSQL query        │ 20ms    │ Indexed lookup          │
│ Parallel DIL calls      │ 150ms   │ Max of all (Item DIL)   │
│   └─ Cache hits         │ 5ms     │ 85% of requests         │
│   └─ Cache misses       │ 150ms   │ 15% of requests         │
│ Serialization           │ 5ms     │ Field projection        │
│ Network overhead        │ 5ms     │ Internal network        │
├─────────────────────────────────────────────────────────────┤
│ TOTAL (p99)             │ 180ms   │ Target: <200ms ✅        │
└─────────────────────────────────────────────────────────────┘
```

---

## 📈 Scaling to Multi-Brand (Ahold Delhaize)

### Business Context

```
Ahold Delhaize Brands Supported:
┌─────────────────────────────────────────────────────────────┐
│ 🏪 Giant          │ 🛒 Stop & Shop   │ 🥬 Food Lion       │
│ 🛍️ Hannaford      │ 🍎 Peapod        │ 🏬 Martin's        │
└─────────────────────────────────────────────────────────────┘

Scale Growth:
- Phase 1: 1 brand, 500K orders/day
- Phase 2: 3 brands, 1.5M orders/day  
- Phase 3: 6 brands, 3M orders/day
```

### Kafka Scaling Calculations

#### Traffic Projections

| Metric | Phase 1 | Phase 2 | Phase 3 |
|--------|---------|---------|---------|
| Orders/day | 500K | 1.5M | 3M |
| Events/order | 8 | 8 | 8 |
| Events/day | 4M | 12M | 24M |
| Events/second (peak) | 100 | 300 | 600 |
| Avg message size | 2 KB | 2 KB | 2 KB |
| Throughput (MB/s) | 0.2 | 0.6 | 1.2 |

#### Partition Calculation

```
Formula: Partitions = MAX(Throughput / Partition_Throughput, Consumer_Parallelism)

Given:
- Target throughput: 600 events/sec (Phase 3 peak)
- Single partition throughput: ~50 events/sec (safely)
- Consumer instances: 12 (for parallel processing)

Partitions needed = MAX(600/50, 12) = MAX(12, 12) = 12 partitions

With 2x headroom for spikes: 24 partitions per topic
```

#### Broker Calculation

```
Formula: Brokers = (Partitions × Replication_Factor) / Partitions_Per_Broker

Given:
- Partitions per topic: 24
- Number of topics: 5 (order-events, delivery-events, payment-events, etc.)
- Total partitions: 24 × 5 = 120
- Replication factor: 3
- Total partition replicas: 120 × 3 = 360
- Recommended partitions per broker: 50-100

Brokers needed = 360 / 60 = 6 brokers (minimum)
With headroom: 9 brokers recommended
```

#### Consumer Group Scaling

```
Consumer Groups for order-events topic (24 partitions):

┌─────────────────────────────────────────────────────────────┐
│ Consumer Group: release-engine                              │
│ Instances: 6 (each handles 4 partitions)                   │
├─────────────────────────────────────────────────────────────┤
│ Consumer Group: spectrum-fulfillment                        │
│ Instances: 8 (each handles 3 partitions)                   │
├─────────────────────────────────────────────────────────────┤
│ Consumer Group: analytics-cosmos                            │
│ Instances: 6 (each handles 4 partitions)                   │
├─────────────────────────────────────────────────────────────┤
│ Consumer Group: notification-service                        │
│ Instances: 4 (each handles 6 partitions)                   │
└─────────────────────────────────────────────────────────────┘
```

### Final Kafka Cluster Configuration

| Phase | Brokers | Partitions/Topic | Consumers | Daily Events |
|-------|---------|------------------|-----------|--------------|
| Phase 1 | 6 | 12 | 18 | 4M |
| Phase 2 | 9 | 18 | 30 | 12M |
| Phase 3 | 18 | 24 | 48 | 24M |

```yaml
# Kafka Cluster Config (Phase 3)
kafka:
  cluster:
    brokers: 18
    broker-memory: 32GB
    broker-cpu: 8 cores
    disk: 2TB SSD (7-day retention)
    
  topics:
    order-events:
      partitions: 24
      replication-factor: 3
      retention-ms: 604800000  # 7 days
      
    delivery-events:
      partitions: 24
      replication-factor: 3
      
  consumer-groups:
    release-engine:
      instances: 6
      max-poll-records: 500
      
    analytics-cosmos:
      instances: 8
      max-poll-records: 1000
      
    spectrum-fulfillment:
      instances: 12
      max-poll-records: 200
```

---

## 🎤 Follow-up Questions to Expect

| # | Question | Quick Answer |
|---|----------|-------------|
| 1️⃣ | How did you handle cache invalidation? | TTL-based (30min customer, 1hr items) + event-driven invalidation on updates |
| 2️⃣ | What if Cosmos DB write fails? | Dead letter queue → retry with exponential backoff → manual intervention after 3 failures |
| 3️⃣ | How do you handle partial failures in parallel calls? | Circuit breaker per DIL + fallback to cached/default values |
| 4️⃣ | Why Cosmos DB over PostgreSQL read replica? | Denormalized documents = no joins, auto-scaling, global distribution |
| 5️⃣ | How did you migrate analytics without downtime? | Dual-write for 2 weeks → validate data parity → switch traffic gradually |
| 6️⃣ | What monitoring did you add? | Prometheus metrics (latency histograms, cache hit rates), Grafana dashboards, PagerDuty alerts |
| 7️⃣ | How do you handle Kafka consumer lag? | Auto-scaling consumers based on lag metrics (>10K lag triggers scale-up) |
| 8️⃣ | What about data consistency between PostgreSQL and Cosmos? | Eventually consistent (acceptable for analytics), reconciliation job runs daily |

---

## ⚠️ Lessons Learned

| ❌ Mistake Initially | ✅ What We Did |
|---------------------|----------------|
| All traffic to same API | CQRS: separate read/write paths |
| Sequential external calls | Parallel calls with CompletableFuture |
| Fetching full payloads | GraphQL-style field projection |
| No caching | Redis cache with appropriate TTLs |
| Single Kafka cluster | Scaled brokers and partitions with load |
| No circuit breakers | Resilience4j circuit breakers per DIL |

---

## 🔗 Related

- 📁 **Implementation:** `implementations/notification-service/` (similar pattern)
- 📄 **Design Doc:** `system-design/notification-system/kafka-design.md`
- 🔗 **Related Q&A:** `interview-prep/kafka/consumer-group-rebalancing.md`

---

## 📝 Interview Script (2-minute version)

> "At EGEN AI serving Ahold Delhaize, I led the OMS team managing Newton Order Service - our central order aggregation layer handling **500K orders daily**.
>
> **The Problem:** Analytics teams querying our API degraded SLA from 200ms to 2 seconds, with 5% timeouts.
>
> **Root Cause:** Sequential downstream calls, no caching, and analytics overwhelming our operational database.
>
> **My Solutions:**
> 1. **Parallelized** 6 downstream calls - reduced latency from 900ms to 180ms
> 2. **Added Redis caching** for customer/item data - 85% cache hit rate, 90% fewer API calls
> 3. **Implemented CQRS** - Kafka consumers hydrate delivered orders into Cosmos DB for analytics
>
> **Results:** 91% latency reduction, 100% analytics traffic offloaded, SLA restored to under 200ms.
>
> **Scale:** Later expanded to 6 Ahold Delhaize brands (3M orders/day), scaling Kafka from 6 to 18 brokers with proper partition and consumer calculations."

---

<div align="center">

**Navigation**

[📑 All Real-World Scenarios](./README.md)

</div>

