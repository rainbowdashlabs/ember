# Signed requests between instances

Instances talk to each other without sessions or cookies. Every such request carries a signature, a timestamp and a nonce, and the receiver checks all three before anything runs. What travels over these requests for each feature is on [Sharing a feature with partners](../guides/sharing.md). This page explains the shared module and its uses: federation between stations, requests to federate from a station of another instance, traffic between instances (discovery, beacons), and the federation group calls that carry their signatures in the body.

## The shared module (`auth/signing`)

- `SignedRequests.sign` and `.verify` sign and check with a `SignatureAlgorithm` over a `SignedEnvelope`, with the signature as Base64. A signature that cannot be decoded is simply invalid.
- `SignatureAlgorithm`: `RSA_SHA256` for federation between stations, `ED25519` for traffic between instances. `Ed25519Keys` converts Ed25519 public keys to and from the raw 32 bytes that travel.
- `SignedEnvelope` decides which bytes are signed. `FederationEnvelope` binds the method, the path with its sorted query, the recipient station, the nonce, the timestamp and the body, one per line, so a captured signature cannot be replayed against another endpoint or station. `RawBodyEnvelope` signs the body exactly as sent, for protocols whose body already carries its own time, nonce and audience. An envelope's layout is part of the wire format between installations and never changes.
- `SignedRequests.withinDrift` takes a request only within a window around the time it claims. Federation, pair requests and group calls allow five minutes, beacon deliveries ten.
- `ReplayStore.firstSighting(scope, nonce, expiresAt)` takes each nonce once. `MemoryReplayStore` is used for federation, where every caller is a known partner; it holds up to 500,000 nonces and never drops a live one. `DatabaseReplayStore` is used where strangers may send (discovery pings, beacon deliveries, pair requests, group calls, pair confirmations), so a restart does not reopen a window.

## Federation between stations

- **Keys.** Each station has one RSA key pair for all its partners; each partner keeps the public half. `feature/federation/service/StationKeyStore` keeps the private key encrypted at rest (`CredentialCipher`), and `StationSigner` is the only way to use it: callers name a station and get a signature back. `RouteConventionsTest.routesNeverHandleFederationKeyMaterial` keeps keys out of routes.
- **Sending.** `feature/federation/service/FederationHttpClient` signs as the calling station and sends `X-Federation-Station-Id`, `X-Federation-Station-Name`, `X-Federation-Target-Station-Id`, `X-Federation-Timestamp`, `X-Federation-Nonce` and `X-Federation-Signature`, plus `X-Federation-Core` and `X-Federation-Surface`, the contract hashes the receiver compares. Features do not use it directly; they go through `FederationTransport`.
- **Receiving.** A request to a public route that carries `X-Federation-Station-Id` is checked by `api/AccessManager.resolveFederationSession`: the partner row has to exist and be `ACTIVE` and hold a public key, a query with a repeated key is refused, the signature has to fit `feature/federation/service/FederationSigningService` (RSA over the `FederationEnvelope`, five minutes of drift), and the nonce has to be new for that partner within ten minutes. A request to a station that has moved to another instance is refused with the new address. The result is stored as `api/FederationSession`.
- **Remote routes.** Routes under `/remote/` are registered through `feature/federation/contract/FederationContractBinder`, which requires the federation session (`FEDERATION_REQUEST_NOT_SIGNED` without one) and refuses with a `409` a request whose core hash differs, or for a feature surface whose surface hash differs. Endpoints marked `versionExempt` (the handshake, the version ping and the address announcement, which a station that moved host still has to send) skip that check. A handler receives the partner as `ServingPartner` and never parses headers itself. Example: `feature/events/route/RemoteEventRoutes.java`. These routes are exempt from the global rate limit, and their responses carry the serving station in `X-Federation-Station-Name` and `X-Federation-Station-Id` (`api/FederationHeaders`).
- **Pairing by invite code.** The handshake happens before there is a partner to verify against, so it signs the raw payload (`FederationSigningService.signEnrollmentPayload` and `verifyEnrollmentPayload`).
- **Pair requests.** A station asking a station of another instance to federate, without a code, uses `/public/discovery/pair-request`, `/status` and `/answer` (`feature/federation/route/PairRequestRoutes.java`). Every message is signed twice over its fields as a JSON array (`feature/federation/service/PairRequestSignatures`): by the station with its RSA key, proving it holds the key it presents, and by its instance with the Ed25519 discovery key, tying it to an instance this one knows from discovery. `feature/federation/service/PairRequestGuards` checks five minutes of drift and takes each nonce once through the `DatabaseReplayStore`. This is the pattern for a station nobody knows yet, vouched for by its instance.

## Traffic between instances

Discovery and beacons are signed by the instance, not by a station: `feature/discovery/service/DiscoverySigningService` uses the instance's own Ed25519 key pair over the body exactly as sent (`RawBodyEnvelope`). `feature/discovery/service/DiscoveryPingService` takes each ping nonce once through the `DatabaseReplayStore`; on the receiving side of beacon reports, `feature/beacon/service/BeaconIntakeService` allows ten minutes of drift and takes each nonce once under the scope `beacon:<instanceId>`.

## Federation group calls: signatures in the body

Group traffic cannot use the partner session: a station asking to join has no partnership yet, and a member's pairs may still be waiting. `feature/federationgroup/route/GroupTransportRoutes` therefore offers four public routes, `/public/federation-groups/call`, `/roster`, `/confirm` and `/handover`, and every body carries its own signatures.

- **Calls** to the host are signed by `feature/federationgroup/transport/GroupCallSigner` over the call's fields as a JSON array (`feature/federationgroup/transport/SignedText`), so no value can run into the next. `feature/federationgroup/transport/GroupCallDesk` checks the drift (five minutes) and the nonce (`DatabaseReplayStore`), then the signer: a member against the key the host keeps for it, a station asking to join against its own key plus the signature of its instance, which has to be a known and unblocked discovery peer.
- **Rosters** are sealed by `feature/federationgroup/transport/RosterSeal` with the host station's key, over the exact text that travels, so nothing is re-encoded between signing and checking.
- **Pair confirmations** (`/confirm` in `feature/federationgroup/transport/GroupPairConfirmer`) check their own signature, drift and nonce the same way.
- **Handovers** (`/handover` in `feature/federationgroup/transport/GroupHandovers`) work without drift and nonce: the new host takes the group only on a roster sealed by the host key it already knows, naming this instance as the new host's address, with a strictly higher roster version. A resent handover gets the same receipt again, so the version number, not a nonce, keeps a replay from doing anything.
- **Membership statements** (`feature/federationgroup/service/GroupSignatures`) are signed by each member station itself and kept by the host, so a host cannot add a station to its roster or swap a member's key without the signature failing.

## Checklist: a new remote endpoint

1. Declare it in the feature's contract with `FederationEndpoint` and register it through `FederationContractBinder`, never with a plain `routes.get` under `/remote/` (`RouteConventionsTest.noRemoteRouteBypassesTheContract` fails otherwise).
2. Read the partner from the `ServingPartner` the binder hands in.
3. Call partners through `FederationTransport`, so signing, headers and timeouts stay in one place.
4. Test with `FederationTestTransport` rather than real signatures; the signature checks have their own tests (`FederationSigningService`, `GroupCallDesk`).

## Checklist: a new signed protocol between instances

1. Pick the algorithm by who signs: a station signs with its RSA key through `StationSigner`, an instance with its Ed25519 discovery key.
2. Pick the envelope: `FederationEnvelope` when the headers carry method, path and recipient, `RawBodyEnvelope` or a `SignedText` style array when the body carries time, nonce and audience.
3. Check the drift with `SignedRequests.withinDrift` and the nonce with a `ReplayStore` under a scope of its own. Use `DatabaseReplayStore` when strangers may send.
4. Sign exactly the bytes that travel, and check them before parsing or re-encoding them.

## Traps

- **Re-encoding before checking.** A body parsed into an object and written out again is not the text that was signed. Check the raw body, as `RosterSeal` does.
- **A shared nonce scope** lets a nonce of one protocol block another. Give every protocol and partner its own scope (`federation:<partnerId>`, `federation-group-call`, `beacon:<instanceId>`).
- **The memory store forgets on restart.** That is acceptable for federation because a request is only taken within its time window anyway; it is not acceptable for traffic from strangers.
- **A body-signed public route has no session.** Everything the handler acts on has to be inside the signed text; a field outside it can be changed by anybody on the way.
