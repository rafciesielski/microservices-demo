# ADR 0003 — CurrencyService technology stack

**Status** Accepted

## Context

The [service analysis](../analysis/currencyservice.md) traces conversion errors to numeric coercion and intermediate rounding in the Node.js handler. The service also handles repeated gRPC calls during browsing and checkout. No comparative runtime measurements are available.

## Business requirements

The [requirements](../requirements/currencyservice.md) call for decimal arithmetic, exact identity conversions, no intermediate rounding and up to nine fractional places in results. The agreed final rounding mode is `HALF_EVEN`. When a conversion result exceeds nine fractional places, round once to nine places, resolving exact ties toward the nearest result with an even last digit. Existing gRPC clients must continue to work. Scheduled HTTP refresh must stay off the request path.

## Decision drivers and learning objectives

**Learning modern Java is an explicit decision driver.** Implementing the service in Java 25 gives developers direct practice with its language features, decimal arithmetic and virtual threads. Keep conversion and I/O control flow readable. Learn how decimal precision differs from rounding policy, how virtual threads behave during blocking I/O and how a project controls its build tool version.

## Considered alternatives

| Option | Rationale and trade-offs |
| --- | --- |
| Retain Node.js and revise arithmetic | Preserves existing integration and deployment work. Decimal handling and validation still need explicit changes. |
| Kotlin on the JVM | Offers concise syntax, null safety and Java interoperability. Using Kotlin for service code would shift practice toward Kotlin idioms. |
| Scala on the JVM | Supports expressive functional modeling and Java interoperability. Learning Scala’s type system and idioms would take time away from practicing modern Java. |
| Java with reactive programming | Makes asynchronous composition explicit. Introduces a second control-flow model for otherwise sequential operations. |
| Java with platform threads | Familiar imperative style. Blocking concurrency depends more directly on thread pool capacity. |
| Native executable | Worth comparing for startup and memory use. Adds a separate build and compatibility testing path. |
| Maven or a locally installed Gradle distribution | Maven offers a conventional build model. Local Gradle installations require developers to align versions independently. |

## Proposed decision

Use **Java 25 LTS and Spring Boot on the JVM**. Write imperative code using virtual threads for concurrent work. Use **Gradle Kotlin DSL and the [Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html)** for the build.

Java provides decimal arithmetic and virtual threads within one programming model. Spring Boot provides application configuration and lifecycle support. The JVM keeps development and deployment on the same runtime model. Kotlin DSL supports typed build configuration and the Wrapper selects the project's Gradle distribution.

## Validation criteria

Check existing clients against both RPCs. Exercise identity, negative amounts, large integers and recurring intermediate fractions. Test `HALF_EVEN` ties in both directions. For example, 1.0000000005 rounds to 1.000000000 and 1.0000000015 rounds to 1.000000002. Measure startup, memory and latency under concurrent requests and delayed I/O before claiming a performance improvement.

## Consequences

The service needs a new build and runtime environment. Virtual threads do not reduce arithmetic cost or remove downstream capacity limits. The final rounding rule leaves recurring intermediate divisions and overflow handling unresolved.

## Open questions

- Which Spring Boot, Gradle and integration library versions fit Java 25 and the gRPC contract?
- Where should virtual threads run, and how should concurrency and resource limits be set?
- How will recurring division be handled without intermediate rounding?
- How should the service handle overflow when a result exceeds the range of `Money`?
