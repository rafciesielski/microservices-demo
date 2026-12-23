# CurrencyService — current behavior and modernization opportunities

[Backlog TASK-3](../../backlog/tasks/task-3%20-%20Currency-Analyze-existing-service.md) · For human review

CurrencyService converts amounts for storefront display and checkout using **33 bundled rates with no automatic refresh**. The most consequential finding is that even a conversion to the original currency can change the amount. The examples below reproduce this in the handler before gRPC serialization.

## Functionality and consumers

- The [frontend](../../src/frontend/rpc.go) filters the returned codes to [USD, EUR, CAD, JPY, GBP and TRY](../../src/frontend/main.go). It converts [product and cart prices](../../src/frontend/handlers.go) and shipping quotes. Its same-currency shortcut is disabled.
- [Checkout](../../src/checkoutservice/main.go) converts each product price and shipping from USD to the user's currency. A conversion error interrupts order preparation. Its conversion helper uses `context.TODO()`, so the caller's deadline and cancellation do not propagate.
- Multiple calls per page or order explain why request volume matters. The [README](../../README.md) calls this the highest-QPS service. No traffic measurements were taken for this analysis.

## gRPC contract

The [server](../../src/currencyservice/server.js#L76-L103) dynamically loads a [local proto](../../src/currencyservice/proto/demo.proto). Its only difference from the [shared file](../../protos/demo.proto) is the omitted Go package option. The [sync script](../../src/currencyservice/genproto.sh) copies the shared files. Both business methods are unary.

| Method on `hipstershop.CurrencyService` | Request | Response and behavior |
| --- | --- | --- |
| `GetSupportedCurrencies` | `Empty` | `GetSupportedCurrenciesResponse.currency_codes` (repeated string, field 1) lists all rate-file keys without filtering. |
| `Convert` | `CurrencyConversionRequest` with `Money from` (1) and `string to_code` (2) | `Money` in the requested currency. There is no rate timestamp, version or rounding parameter. |

`Money` contains an ISO 4217 three-letter `string currency_code` (1), `int64 units` (2) and `int32 nanos` (3). One nano is 10⁻⁹ units. Nanos range from −999,999,999 to 999,999,999 and cannot oppose the sign of nonzero units. The handler does not explicitly validate these constraints or code membership. It passes caught exceptions to the callback as message strings without assigning specific gRPC status codes.

## Exchange rates and refresh

The [README](../../README.md) and [source comment](../../src/currencyservice/server.js#L105-L112) attribute rates to the European Central Bank. The runtime source is [currency_conversion.json](../../src/currencyservice/data/currency_conversion.json), a map of decimal strings per EUR, including EUR = 1 and USD = 1.1305. The file provides no observation date or source URL. Its age and exact upstream provenance cannot be verified from the snapshot.

Both handlers call the same helper. It uses Node's cached `require` on first use. No network fetch, database, refresh timer or repository updater was found. In the packaged deployment, changing rates requires replacing the bundled data and starting a new process. Restarting the same image reuses the same rates.

## Conversion behavior and observed limitations

[Conversion and carry logic](../../src/currencyservice/server.js#L117-L169) divide the input by the source rate to obtain EUR, then multiply by the target rate. Each step moves fractional units into nanos. Intermediate nanos are rounded to the nearest integer and final units and nanos are floored. The loader supplies int64 values as strings, but arithmetic coerces them and the rates to JavaScript numbers.

The following checks ran the existing functions directly under local Node.js 24.24.0 with the bundled data and a stub logger. Results are callback values. Container startup, wire encoding and downstream effects were not tested.

| Input → target | Returned units, nanos | Finding |
| --- | --- | --- |
| 1 USD → USD | 0, 999999999 | The EUR round trip loses one nano. |
| −1.75 EUR → EUR | −3, −750000000 | Flooring negative fractional carries twice changes the value to −3.75. |
| 9007199254740993 EUR → EUR | 9007199254740992, 0 | Numeric coercion loses integer precision within the declared int64 range. |
| 1 EUR → XYZ | NaN, NaN | An unknown rate reaches the success callback with invalid numeric fields. |

## Dependencies and operations

- [Package dependencies](../../src/currencyservice/package.json) include gRPC JS, proto-loader, Pino logging, OpenTelemetry and Google Cloud Profiler. The [server](../../src/currencyservice/server.js#L17-L74) registers gRPC instrumentation even when trace export is off. Export requires `ENABLE_TRACING=1` and uses `COLLECTOR_SERVICE_ADDR`. The conversion path needs no external rate provider.
- The [Dockerfile](../../src/currencyservice/Dockerfile) installs production dependencies using a Node 26.15.1 builder and installs Node separately in the Alpine runtime. The [Kubernetes manifest](../../kubernetes-manifests/currencyservice.yaml) exposes plaintext gRPC via ClusterIP on port 7000, disables profiling and limits the container to 200m CPU and 128 MiB memory.
- Readiness and liveness both call [health Check](../../src/currencyservice/server.js#L171-L198), which always reports `SERVING` without loading or validating rates. The [sample client](../../src/currencyservice/client.js) logs responses without assertions. The package test script is a failing placeholder.

## Modernization opportunities for review

1. **Monetary correctness.** Agree on rounding, identity conversions, negative amounts and supported bounds. Turn the observed cases into regression checks and verify results through both callers.
2. **Failure behavior.** Define client-visible errors for missing amounts, malformed money and unsupported codes. Verify serialization, cancellation and checkout behavior on failures.
3. **Rate lifecycle.** Decide whether the demo requires reproducible fixed rates or a freshness guarantee. Define provenance, validation, stale-data behavior and whether display and checkout must share one rate snapshot.
4. **Operability.** Verify readiness with missing or malformed data. Measure conversion volume, latency and error rates before prioritizing performance work.
