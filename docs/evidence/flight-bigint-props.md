# R-30 exact native BigInt values

Source `e2ec0b3` is locally qualified on 26 November 2026. Main integration,
scoped mutation, full push gate and Verify remain pending; R-30 stays partial.

The bounded public contract is `BigIntegerSlot<P>(name, maxBits, getter)`, carried
through native Flight BigInt. Magnitude bits are explicit in 1..4096; zero and both
signs are admitted. Values never pass through JavaScript Number. A shared contract
JAR and generated client binding reconstruct Java BigInteger after every native
slot's type and size have been validated, before the shared data codec runs.

Every BigInteger also becomes an explicit scalar at React's comparison boundary,
including application values that did not arrive through Flight. Hooks
retain their typed Java values, while Object.is receives native BigInt values.
There is no global interning or cache. The consumer must prove distinct equal Java
instances bail out, and freshly constructed equal dependencies retain useMemo and
layout effects while changed values cause the expected cleanup/setup.
BigInteger.ONE and Integer 1 remain distinct native 1n/1 values, with both
directions observed through actual hook state updates.

The native React control and Java component render exact decimal values, perform
addition beyond 2^53 and at signed 4096-bit boundaries, and remain interactive after
real Flight transport. Node probes reject boxed values, Number/string/null,
oversized values and malformed layout before a deliberately invalid data codec;
accessor/coercion side effects remain zero.

## Consumer and evidence

The shared [BigIntegerProps](../../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/BigIntegerProps.java)
JAR is compiled separately for the server and browser. The generated binding feeds
[BigIntegerViewer.jx](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/BigIntegerViewer.jx)
through the real Flight host and webpack client manifest. Application arithmetic,
state and hooks remain Java; the separate native React component is the oracle.

Validation on the source above:

- Maven package: 183 JVM tests (87 core, 4 React, 66 compiler, 26 Maven) and both
  independent TeaVM entries, green in 23.623 seconds.
- `npm run test:rsc`: 67 Node tests (28 normal React and 39 server-conditioned)
  plus 50 Chrome checks, green; Chrome took 26.5 seconds.
- Two new Node tests exercise receiver and actual rendered Java sender at zero,
  both signed-long extremes, above 2^53 and both declared 4096-bit endpoints.
  Invalid metadata/type/size rejects before the data codec, with a decoder-positive
  control and no accessor/coercion calls.
- Eight new differential Chrome checks exercise both native React and JX across
  four value modes. They prove state bailout, memo identity, dependency cleanup
  and setup, repeated receiving adaptation, exact addition and 1n/1 distinction.
- CheckAgentSetup, CheckBaseline, PrePush --check and diff --check pass (68
  documents, 342 links, 79 capability rows, inherited 16-step gate definition).
  These are structural checks, not a completed push gate.

The initial Node failures were test setup defects: an error assertion had not
rendered the lazy sender element, a negative bootstrap stub lacked the added
export, and an error regex differed in case. Corrected tests now exercise the
intended errors without changing the production admission checks.

React documents [BigInt among serializable client-provided values](https://react.dev/reference/rsc/use-server#serializable-parameters-and-return-values).
The concrete proof here uses the pinned native Flight implementation in both
directions of its Java sender/receiver boundary, not a decimal string wire codec.

The receiving limit follows native Flight parsing and is not a hard wire-memory
budget. It does not constrain application-owned BigInteger arithmetic after
receipt. No BigInteger identity, nullable mapping, Map/Set/typed-array support,
arbitrary object graph codec or complete R-30 parity is claimed. Those options,
authenticated temporary-reference actions, production streaming and rolling ABI
remain open; no new feature-pair credit is assigned by this slice.
