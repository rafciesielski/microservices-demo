# ADR 0004 — CurrencyService internal architecture

**Status** Accepted

## Context

The [service analysis](../analysis/currencyservice.md) shows that the current server combines gRPC handling, data access, conversion and logging. The [technology stack](0003-currencyservice-technology-stack.md) introduces Spring Boot while business rules need to remain testable independently of it.

## Business requirements

The [requirements](../requirements/currencyservice.md) separate conversion accuracy, freshness, checkout consistency and failure behavior from the mechanisms used to fetch, publish and serve rates.

## Decision drivers and learning objectives

Make policy changes easy to test in isolation. Practice dependency inversion, distinguish deterministic calculations from side effects and learn to drive behavior through tests before implementing it.

## Considered alternatives

| Option | Rationale and trade-offs |
| --- | --- |
| Single project organized by package | Less build configuration. Boundaries rely more on review and conventions. |
| Framework-centered controller, service and repository layers | Familiar integration model. Framework dependencies can spread into policy tests. |
| Tests primarily through a running service | Exercises wiring and serialization. Failures are harder to isolate across arithmetic, transport and storage. |

## Proposed decision

Use **Hexagonal Architecture** with a **Functional Core, Imperative Shell**. Ports separate use cases from external systems. The core computes results from explicit inputs. The shell performs I/O and coordinates effects.

Use a Gradle multi-project build with four modules.

| Module | Responsibility |
| --- | --- |
| `domain` | Framework-independent monetary calculations and snapshot rules. |
| `application` | Framework-independent use cases and ports for interactions with external systems. |
| `adapters` | Translate between application ports and external protocols, storage and coordination mechanisms. |
| `bootstrap` | Compose the application and configure framework integration at startup. |

Use **test-driven development (TDD)** by default. Start with a failing behavior example, implement enough to pass and refactor. The separation lets a rounding example run independently of gRPC while integration tests exercise the real boundaries.

## Validation criteria

Verify that domain and application tests run without Spring, a database or a cluster. Demonstrate conversion, freshness transitions and unavailable-version behavior with controlled inputs. Check adapter compatibility and application wiring separately.

## Consequences

The design isolates business rules and narrows the scope of failures. Four projects introduce build configuration, mappings and dependency management overhead. Pure tests alone cannot establish transport compatibility or distributed correctness.

## Open questions

- What are the exact port contracts, error representations and boundaries between use cases?
- How should module dependencies be verified and integration tests organized?
