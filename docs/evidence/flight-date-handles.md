# Native Date identity and mutation (local qualification)

The preceding DateSlot transports immutable Instant values. It does not preserve
identity distinctions between equal-valued native Dates because Instant is a Java
value type. This slice adds a separate generation-owned DateValue handle and
DateHandleSlot; it does not change the existing value contract.

DateValue reads an Optional<Instant> (empty for native Invalid Date), sets an exact
millisecond Instant, or invalidates the date explicitly. The adapter keeps one
Java handle per actual native Date within a generation. Distinct native objects
remain distinct, even at epoch; aliases observe native mutation. Java creation
uses React.date(Instant) or React.invalidDate(); explicit native interop accepts a
genuine Date. Foreign Java implementations cannot fabricate a native binding.

The actual pinned Flight oracle is now measured: repeated references to the same
valid Date decode as separate Date objects, and Invalid Date becomes null through
native toJSON. Both assertions pass through real Flight. The DateHandleSlot wire
therefore declares one closed object `{date: Date|null}`: null explicitly means
Invalid Date, never a missing slot or Java null handle. This is a typed extension
of the native transport, not a claim that raw Flight preserves Invalid Date.
Receiving invalid identity belongs to that envelope; genuine Dates keep their
actual receiving native identity. No sender alias across Flight is promised.

The shared [`DateHandleProps`](../../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/DateHandleProps.java)
JAR and [`DateHandles.jx`](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/DateHandles.jx)
are ordinary Java application code. Server creation uses `React.date(Instant)`;
the browser reads and mutates the declared handle. Native React receives the
same explicit envelope representation in its independent control. Native aliases
within the receiving generation share their handle; a repeated invalid envelope
retains its reconstructed Date. Replacing an envelope's date field fails, whereas
mutating its actual Date is intentionally visible.

On 2026-11-26 source `2b8a084` passed:

- Maven package for `tests/rsc-proof/client,tests/rsc-proof/server -am`: **179 JVM checks** (85 core, 2 React, 66 compiler, 26 Maven plugin), independent TeaVM bundles, **23.075 s**.
- `npm run test:rsc`: **62 Node checks** (26 normal React, 36 server-conditioned) and **34 Chrome checks**, **17.2 s** for Chrome. This adds four Node and four native/JX Chrome checks to the exact Instant slice.
- The native-only proof first failed when it incorrectly expected Invalid Date to survive as a Date object. The measured assertions now record native null and distinct repeated Date values; the declared envelope adds invalid-value recovery without misreporting raw native semantics.
- Local alias identity, distinct equal-valued epoch Dates, native-to-Java mutation, Java-to-native mutation, exact range endpoints, invalidation/recovery and rejection-before-mutation pass. Real React rerenders retain receiving handles and actual DOM nodes; a change in one Date does not affect the other.
- Invalid brands, null handles, missing/extra/accessor fields and unbound Java implementations fail. A positive invalid-label control proves schema validation precedes the Java data decoder. Setter precision/range/null failures leave the original native value unchanged.

Logs are `/private/tmp/jx-flight-date-handles-build.log` and
`/private/tmp/jx-flight-date-handles-results.log`. No performance conclusion is
drawn from elapsed test durations.

This closes the local Date identity/mutation difference left by DateSlot's
value-based Instant representation. R-30 remains **partial**: the API is not a
full JavaScript Date calendar/locale facade, the handles are not portable hot
checkpoints, and rolling ABI, broader transport, temporary-reference ownership,
integration gate, mutation qualification and Verify remain open. No feature row,
interaction-pair credit or accepted exclusion follows from this bounded slice.
