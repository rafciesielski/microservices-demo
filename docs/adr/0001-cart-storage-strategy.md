# ADR 0001 — Cart storage strategy

**Status** Proposed · [TASK-1](../../backlog/tasks/task-1%20-%20Cart-Evaluate-Redis-alternatives.md)

## Context

The storage choice remains open pending an architecture spike on [local k3d-warsaw](../../BOOTSTRAP.md).

**Verified in the repository.** [Startup](../../src/cartservice/src/Startup.cs) selects an `ICartStore` in order of precedence. `REDIS_ADDR` selects StackExchange.Redis, followed by Spanner, AlloyDB and finally process-local memory. Redis and memory both use [RedisCartStore](../../src/cartservice/src/cartstore/RedisCartStore.cs) through `IDistributedCache`.

The cache holds the only copy of each cart. The application stores a protobuf cart under the user ID without an explicit TTL. A miss returns an empty cart. Add reads the whole cart, merges quantities by product and writes it back. Concurrent writes can lose updates. [Checkout](../../src/checkoutservice/main.go) reads and empties the cart. Empty writes an empty message, leaving the key in place.

The [Kubernetes manifest](../../kubernetes-manifests/cartservice.yaml), [Kustomize base](../../kustomize/base/cartservice.yaml) and [release bundle](../../release/kubernetes-manifests.yaml) use `redis-cart:6379` and `redis:alpine`. [Helm](../../helm-chart/templates/cartservice.yaml) pins the public image by digest. The base runs one Redis instance with 125m CPU and 256 MiB limits. Its `/data` [emptyDir](https://kubernetes.io/docs/concepts/storage/volumes/#emptydir) survives container restarts but disappears with the Pod.

## Business requirements

- Acknowledged, unexpired carts must survive Cart Service and database restarts.
- Each successful modification resets the whole cart’s configurable retention period. Reads and failed modifications must not extend it. Expired carts behave as absent.
- Concurrent changes must take effect in a valid serial order or return an explicit failure. No silent overwrites.
- Keep only current cart contents. No application audit trail or event sourcing.

## Decision drivers and learning objectives

Business correctness and compatibility with Cart’s gRPC behavior are mandatory. Redis protocol compatibility is optional. Compare qualifying options on measured performance, resource use, local operational complexity, licensing and **educational value**. Assess how easily a learner can reproduce and explain a concurrent update, expiration and crash recovery using each system’s diagnostics.

## Considered alternatives

These are documented capabilities and questions for the spike. No candidate has demonstrated compliance or a performance advantage in this environment.

| Candidate and server license | Concurrency and expiration | Durability and operational costs to measure | Learning opportunity |
| --- | --- | --- | --- |
| [Redis](https://redis.io/legal/licenses/) · 8 offers AGPLv3, RSALv2 or SSPLv1 | [Transactions](https://redis.io/docs/latest/develop/using-commands/transactions/) and [key expiry](https://redis.io/docs/latest/commands/expire/) can coordinate changes and renewal. | Measure [append-only file synchronization and rewrites](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/) and memory pressure. | Explain why atomic server operations can still yield lost updates in the current client. |
| [Valkey](https://github.com/valkey-io/valkey/blob/unstable/COPYING) · BSD-3-Clause | [Transactions](https://valkey.io/topics/transactions/) and [key expiry](https://valkey.io/commands/expire/) can coordinate changes and renewal. | Measure [append-only file synchronization and rewrites](https://valkey.io/topics/persistence/) and memory pressure. | Test which concurrency and recovery behaviors transfer between compatible engines. |
| [PostgreSQL](https://www.postgresql.org/about/licence/) · PostgreSQL License | [Transactional locking](https://www.postgresql.org/docs/current/explicit-locking.html) coordinates writers. Expiration requires explicit visibility and cleanup rules. | Measure [synchronous commit](https://www.postgresql.org/docs/current/wal-async-commit.html), lock contention and expired-data cleanup. | Relate transaction boundaries to contention and recovery. |
| [MongoDB Community](https://www.mongodb.com/licensing/server-side-public-license/faq) · SSPL | [Single-document writes are atomic](https://www.mongodb.com/docs/manual/core/write-operations-atomicity/). [TTL deletion](https://www.mongodb.com/docs/manual/core/index-ttl/) is asynchronous, so verify immediate logical expiry. | Measure [journal acknowledgment](https://www.mongodb.com/docs/manual/reference/write-concern/), memory use and background deletion. | Distinguish document atomicity, durable acknowledgment and physical deletion. |

## Proposed decision

Run an architecture spike covering all four candidates before selecting a technology. Defer implementation details and migration strategy until the results have been reviewed.

## Benchmark strategy and validation criteria

1. **Match durability.** Require each candidate to persist acknowledged changes locally before reporting success. On the same k3d host and storage class, restart Cart and the database independently, including abrupt database Pod replacement. Verify quantities, cleared carts and original expiry deadlines after recovery. Assume the node and underlying storage survive.
2. **Verify behavior first.** Run the same gRPC tests for isolation, checkout and emptying. Test two retention periods, renewal on modification only, expiry during downtime and adding to an expired cart. Race adds to the same and different products across replicas. Check acknowledged increments and verify that races with empty produce a valid serial outcome. Record failures separately.
3. **Replay equivalent workloads.** Use identical seeded carts, request sequences, retention settings, offered load and concurrency levels. Cover read-heavy, write-heavy, mixed checkout, hot-cart and mass-expiry scenarios. Match resource budgets, replica counts, warm-up and duration. Reset state between runs, rotate candidate order and repeat. Record versions, license terms, durability settings and resource limits.
4. **Report comparable evidence.** Compare successful throughput, per-operation p50/p95/p99 latency, errors, retries, CPU, memory, disk I/O and recovery time. Report run-to-run variation. Replay the same workload against unchanged Redis separately as historical context. Its weaker guarantees exclude it from the equivalent-durability comparison.

## Consequences

Selection remains open while the team gathers evidence. The spike costs time across four environments. Review a common results table, reproducible test conditions, operational observations and learning outcomes for each candidate. Document unmet requirements and uncertainties. Only qualifying candidates advance to a decision, with no arbitrary performance cutoff.
