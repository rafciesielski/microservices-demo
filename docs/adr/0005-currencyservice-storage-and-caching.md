# ADR 0005 — CurrencyService storage and caching

**Status** Accepted

## Context

The [service analysis](../analysis/currencyservice.md) describes a bundled rate file cached in each process. Checkout converts products and shipping separately. Once rates change during operation, a checkout can span multiple published versions.

## Business requirements

The [requirements](../requirements/currencyservice.md) call for atomic replacement of validated snapshots, configurable retention, Last Known Good behavior and consistent checkout versions. Requests must never call the provider or silently substitute another version. Freshness and retention are independent.

## Decision drivers and learning objectives

Preserve decimal values across storage boundaries, keep repeated reads local and allow replicas to recover from missed updates. Learn to distinguish durable publication, cache visibility, freshness and historical availability.

## Considered alternatives

| Option | Rationale and trade-offs |
| --- | --- |
| Process-local snapshots only | Simple reads. Replica restarts lose history and independent copies can disagree. |
| Persistent Valkey alone | One shared read path with fewer cache consistency concerns. Every lookup depends on a network call. |
| Relational snapshot storage | Transactional publication and queryable history. Adds schema management for data primarily retrieved as whole versions. |
| Notifications alone or polling alone | Notifications can be missed. Polling alone ties update visibility to the polling interval. |

## Proposed decision

Use **[persistent Valkey](https://valkey.io/topics/persistence/) as shared L2 storage** and **[Caffeine](https://github.com/ben-manes/caffeine/wiki) as a process-local L1 cache**. Store immutable, versioned JSON snapshots with lossless decimal representation. Whole snapshots match the unit of validation and allow a checkout to reuse an exact version.

Publish each validated snapshot atomically and retain prior versions for a configurable period. A failed publication must preserve the previous active snapshot and its age reference. [ADR 0006](0006-currencyservice-distributed-coordination.md) covers competing publishers.

Use version notifications for prompt discovery and periodic reconciliation to recover from missed updates. A cache miss for a requested version must preserve that selection. If unavailable, the request fails explicitly.

## Validation criteria

Round-trip decimal rates without loss. Race publication with reads and verify each result uses one complete version. Test a checkout spanning a refresh, unavailable versions, failed publication, restart recovery and reconciliation after lost or reordered notifications.

## Consequences

Local hits avoid shared reads, but replicas may discover new versions at different times. Atomic publication does not imply simultaneous L1 updates. Persistence, retained history and per-replica caches add disk, memory and recovery costs.

## Open questions

- How are decimals, version identifiers and snapshot timestamps represented in JSON?
- Which persistence guarantees, publication mechanism and retention boundaries apply?
- How are notifications delivered, reconciliation scheduled and L1 capacity managed?
- When may stale, expired or locally cached versions be served during an L2 outage or an ongoing checkout?
