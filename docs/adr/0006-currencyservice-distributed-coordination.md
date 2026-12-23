# ADR 0006 — CurrencyService distributed coordination

**Status** Accepted

## Context

The [service analysis](../analysis/currencyservice.md) found no scheduled refresh. Introducing a schedule on every replica could duplicate provider calls and let a delayed response overwrite a newer snapshot. A replica can also lose leadership while a refresh is in flight.

## Business requirements

The [requirements](../requirements/currencyservice.md) call for configurable scheduled refresh from the HTTP Exchange Rate Simulator, independent of gRPC traffic. Failed refreshes must preserve the Last Known Good snapshot. Readers must see complete, validated versions.

## Decision drivers and learning objectives

Coordinate refresh ownership across replicas and recover automatically after a leader fails. Learn why election, failure detection and permission to publish are separate concerns. Exercise delayed work and overlapping leadership during failover.

## Considered alternatives

| Option | Rationale and trade-offs |
| --- | --- |
| Every replica refreshes independently | No election dependency. Duplicates provider traffic and increases publication races. |
| One fixed refresh worker | Clear ownership. Recovery depends on restarting or replacing that worker. |
| External scheduled job | Separates scheduling from serving. Adds a deployment lifecycle and still needs protection against overlapping runs. |
| Valkey-based leadership | Reuses the storage dependency. Couples leadership availability to storage and requires lock ownership and expiry rules. |

## Proposed decision

Use **[Kubernetes Lease-based leader election](https://kubernetes.io/docs/concepts/architecture/leases/)**. The elected leader drives scheduled refresh. If leadership is lost, another eligible replica takes over automatically. This uses the cluster's coordination mechanism and keeps provider access outside gRPC requests.

Protect [snapshot publication](0005-currencyservice-storage-and-caching.md) against stale and concurrent writers. Election alone cannot guarantee that a previous leader has stopped working, a limitation described in the [Kubernetes leader election documentation](https://pkg.go.dev/k8s.io/client-go/tools/leaderelection). A former leader must be unable to publish after losing authority. Overlapping refreshes must never allow an obsolete result to replace a newer accepted snapshot.

## Validation criteria

- Observe scheduled refresh with multiple replicas and verify that only the elected leader initiates scheduled work during stable leadership.
- Stop the leader and verify automatic takeover without a gRPC request or manual action.
- Delay a refresh, transfer leadership, publish from the successor and resume the former leader. Verify rejection of the old write and preservation of the accepted version and freshness reference.
- Race overlapping refreshes and simulate failed validation. Verify that readers never observe partial or regressed state.

## Consequences

Refresh depends on Kubernetes API access and Lease permissions. Failover can delay a refresh, and in-flight provider calls may overlap during transitions. Publication protection adds coordination and testing complexity. Snapshot age continues to advance during an interruption.

## Open questions

- Which election client, Lease identity, permissions and renewal timings are appropriate?
- How will publication authority and result ordering be verified atomically across leadership changes?
- What happens to in-flight work on Lease loss, and when should a new leader refresh?
- Which retry, timeout and scheduling policies apply during provider or Kubernetes API failures?
