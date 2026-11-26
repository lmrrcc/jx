# R-30 temporary references: native ownership proof, Java contract pending

Two focused Node tests execute the pinned React `encodeReply` → `decodeReply` →
Flight renderer → readable-stream decoder. A client callback round-trips with
its exact original identity, while the server receives an opaque proxy whose
invocation fails. Two correctly paired request sets remain separate.

The native API does not validate request ownership for the framework. Decoding
with an empty client set produces undefined. Decoding with another populated set
can resolve that other request's value because the native IDs are request-local.
A JX adapter must therefore bind the exact set to the call and reject wrong or
disposed ownership before adaptation; passing the React option alone is not a
complete contract. `createFromReadableStream` supports the option; the pinned
`createFromNodeStream` entry does not forward it.

React's [Server Function argument documentation](https://react.dev/reference/rsc/use-server#serializable-parameters-and-return-values)
does not list arbitrary callbacks as serializable application arguments. The
framework package's temporary-reference exports provide opaque return/forwarding,
not permission for the server to call a client function. These observations are
not an exclusion decision or a declaration of complete React parity.

The current JX action protocol deliberately validates codec strings and text
FormData. Adding a native prop slot would not supply the missing action transport
or owner lifecycle. A bounded implementation must establish:

- A per-call client scope and server opaque handle with schema-owned typed Java
  resolution; no unchecked cast, arbitrary Java object serialization or server
  access to the original client value.
- The same native set at both encode/decode ends of each request/response pair,
  bounded entries, response bytes and deadlines, and cleanup on normal EOF,
  abort and failure. A returned root can precede nested Flight chunks, so root
  promise settlement alone is insufficient to release the set.
- Original Java client identity after resolution; no cross-generation peer reuse
  or process-global identity table. Wrong-owner and disposed handles fail.
- The existing authentication, authorization and request-schema checks remain
  mandatory if the feature enters the mutation host. A separate read-only
  forwarding proof must not imply a broader Server Function authorization model.

Only the native proof is implemented. Java API, generated contracts, actual
browser proof, lifecycle/late-response regressions and release checks remain
pending. No feature/pair ledger or accepted-limit status changes here.
