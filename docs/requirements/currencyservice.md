# CurrencyService requirements

**Status** Draft for human review

These requirements describe the intended behavior. The [existing service analysis](../analysis/currencyservice.md) documents current behavior. Implementation technologies are outside scope.

## Conversion accuracy

- Use decimal arithmetic for amounts and exchange rates. Return results with up to nine fractional decimal places, consistent with the existing [Money contract](../../protos/demo.proto).
- Do not round intermediate values, including conversions through a base currency. When a result requires more than nine places, round only the final result. The rounding mode remains open.
- A valid conversion between identical currency codes must preserve the amount exactly, including its sign and fractional value.
- Settlement rounding belongs outside CurrencyService. Do not reduce a conversion result to a currency's settlement precision.

## Rate acquisition and publication

- A custom HTTP Exchange Rate Simulator must supply controlled rate data and allow testers to trigger failures and restore normal responses. The exact failure scenarios remain open.
- Refresh rates on a configurable schedule. No gRPC request may trigger a provider call, including during startup, after a failed refresh or when a requested version is missing.
- Validate a complete candidate snapshot before publishing it. Replace the active snapshot atomically. A concurrent request must see one complete version throughout its calculation.
- A failed fetch or rejected candidate must leave the Last Known Good snapshot intact. Failure must not reset its age or extend its freshness.

## Last Known Good and freshness

Classify the last successfully validated snapshot using configurable freshness and expiry thresholds. Its state can change as time passes even if no refresh succeeds.

| State | Meaning |
| --- | --- |
| Fresh | The snapshot is within the normal freshness window. |
| Stale | The freshness window has elapsed, but the expiry threshold has not been reached. |
| Expired | The snapshot has reached the expiry threshold. |

A service that has never accepted a snapshot has no Last Known Good data. This differs from having an expired snapshot. The serving rules for these conditions remain open.

## Versioning and checkout consistency

- Each published snapshot must have a stable version identifying one immutable set of rates. Retain prior versions for a configurable period. Retention and freshness are separate concerns.
- All successful conversions within one checkout, including item prices and shipping, must use the same snapshot version, even if a refresh publishes a newer version during checkout.
- Checkout must be able to identify and request the version it uses. If that version is unavailable, return an explicit failure. Never silently substitute the latest version or any other snapshot.

## gRPC compatibility

Evolve the [existing gRPC contract](../../protos/demo.proto) so existing clients can continue calling `GetSupportedCurrencies` and `Convert` without supplying a version or changing their messages. Preserve existing method signatures, field numbers, types and meanings. Version-aware clients must be able to distinguish an unavailable requested version from a successful conversion. The exact contract additions remain open.

## Acceptance examples

| Scenario | Expected behavior |
| --- | --- |
| Convert 1 USD to USD and −1.75 EUR to EUR | Each result equals its input exactly. |
| Source and target rates are 3 and 6 units per base unit | Converting 1 source unit yields exactly 2 target units despite the repeating intermediate fraction. |
| A scheduled refresh fails or returns invalid data | The active version and its age reference remain unchanged. No request initiates a replacement fetch. |
| Version B replaces A between item and shipping conversions | Checkout continues with A if available and eligible. Otherwise it receives an explicit failure. It never mixes A and B. |
| An existing client sends an unversioned request | The request remains valid without a client upgrade. |

## Open questions for review

- **Precision.** Which final rounding mode applies, including ties and negative values? How should out-of-range results be reported?
- **Simulator and refresh.** Which failures must be controllable, such as timeouts, HTTP errors or malformed data? What validation rules, refresh defaults and retry behavior apply?
- **Freshness.** Which timestamp determines age? What are the default thresholds? Which operations may use stale or expired data, and what happens before the first successful refresh?
- **Retention and checkout.** When does retention begin? How long should versions remain available? Can an in-progress checkout continue using a version that becomes stale or expired? How should checkout recover from an explicit version failure?
- **Contract.** How will clients discover and request a version, learn freshness and recognize errors? Which eligible version serves unversioned requests?
