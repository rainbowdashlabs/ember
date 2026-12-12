# Federation groups

How federation groups work inside, for whoever changes them. A group is a set of stations, possibly on several instances, that pair with each other automatically and can be shared with as one target. Using groups as share targets is on [Sharing a feature with partners](../guides/sharing.md). Paths are relative to `src/main/java/dev/chojo/ember/feature/federationgroup` unless stated otherwise.

## The model

- **One host, many copies.** Every group lives on the instance of its host station, which decides everything: who joins, who manages, bans, invites, settings. `service/FederationGroupService` runs the groups hosted here. Every other instance with a member keeps a copy of the group in the same tables (`federation_group` with the host's address in `host_remote_host` and its key in `host_public_key`, `federation_group_member`, `federation_group_exclusion`), which is the last roster it took. `FederationGroup.hostedHere()` distinguishes the two. `service/StationGroupService` is the station's view of both kinds: a group hosted here is changed directly, one hosted elsewhere through a signed request to its host (`transport/RemoteGroupMembership`).
- **The roster is the group at one version.** `service/Roster` holds the settings, the members and the "not paired" marks. Every change raises the roster version first, which also locks the group row, so two managers acting at once produce two versions in a row and never a lost change.
- **Rosters are sealed.** `transport/RosterSeal` signs, with the host station's key, the exact text that travels. Each membership in it is signed by the member station itself (`service/GroupSignatures`), so a host cannot add a station or swap a member's key. See [Signed requests between instances](../security/signed-requests.md) for the call routes.
- **Taking a roster.** `transport/GroupRosterInbox` takes a roster only when the key this instance holds for the host sealed it, every membership is signed by its station, and every member placed on this instance is a station here under its own key. The very first roster of a group has no key to check against; it is taken only while a station here has an open request to join that group at that host (`federation_group_join`, `repository/GroupJoinRepository`), sent before the roster was sealed, and only when it lists that station. A roster that ends the group, or lists no station here any more, removes the copy.
- **Push and pull.** The host pushes each new roster to every member instance once (`transport/GroupRosterPush`, retried a few times). Members do not rely on it: `transport/GroupSync` fetches every roster older than six hours, follows up open join requests and waiting pair confirmations, resends waiting handovers and brings the pairs in line. As host it lets go of members whose instance it has not heard from in 30 days.

## Pairs

- **Groups make ordinary partner rows.** `service/GroupPairing` gives every member station here a `federation_partner` pair with every other member, linked to the group in `federation_partner_group`. Sharing, transport, signing and cleanup work on these rows as on any pair. `federation_partner.direct` marks a pair the stations made themselves.
- **New pairs start with the group's intended features** switched on in both directions and the others off. A pair that already exists (made directly, by a cluster or by another group) only gains the group's link and keeps its status and capabilities.
- **Same instance: active at once. Another instance: pending until confirmed.** `transport/GroupPairConfirmer` asks the other instance, at the address the roster gives, to confirm under the keys both rosters hold; each side activates only its own half, through its own request. Waiting pairs are asked again on later rounds.
- **Not paired, left, blocked.** No pair is made across a "not paired" mark or to an instance this one refuses. A pair that loses its last reason (no group, no cluster, not direct) is deleted; leaving a group ends such pairs on both sides, because both apply the same roster. `GroupPairing` also takes the group off the leaving station's share targets (`ShareGroupTargets.forget`).

## Joining, managing, leaving

- **Codes.** `service/GroupCodes`: `ember-group-` followed by the group uid and the host address, each Base64 encoded, to ask; with an invite token appended to join at once. Discovery offers public groups (`service/GroupDiscoveryService`) and asks the instance that published the card, at the address this instance knows it by.
- **Requests and invites** are kept by the host; `service/GroupHousekeeping` declines requests nobody answered, drops answered ones after their cooldown and removes used or expired invites.
- **Removing** a member bans it (`FederationGroupService`); the ban list lets managers lift it.
- **The host station stays a member and a manager** until it hands the host role on. It cannot leave, step down or be removed before that (`GROUP_HOST_HANDS_OVER`).

## Handover and moves

- **Handover.** `transport/GroupHandovers` moves the host role to another managing station, here or on another instance. The old host seals one last roster that carries the new host and its key; members take it because the old key sealed it and check every later roster against the new key. The new host takes members, marks, requests, invites and bans (`transport/HostedGroupState`, `transport/GroupTransfer`). The old host keeps the last roster for 90 days and serves it to a member that fetches late.
- **The freeze.** While a handover to another instance waits for the new host's confirmation (`federation_group_handover.pending`), the group takes no changes: every change is refused with `GROUP_HANDOVER_RUNNING` (`FederationGroupService.change`). The station API returns `202` for such a pending handover.
- **Station moves.** `transport/GroupsOnTheMove` puts the station's groups into the exported station page: everything of the groups it hosts and the hosts of the groups it is a member of. The destination hosts the groups with the key the station took along; for member groups it informs each host of the new address. The logo moves with a host station that moves, not with a handover.
- **Deleting a station.** `transport/GroupDeparture`: a station hosting a group with other members cannot be deleted until it hands over or dissolves; every other group it leaves.

## Routes, notifications, refusals

- **Station API:** `route/FederationGroupRoutes` under `/federation/groups`, plus `/federation/group-refs`, `/federation/group-codes` (joining by code) and `/federation/group-discovery`. A station's own groups and a group's page need `StationPermission.LOGIN`; the managers' screens (discovery, requests, invites, bans) and every change need `STATION_FEDERATION`, and every change except the logo also step-up `FEDERATION`.
- **Between instances:** `route/GroupTransportRoutes` with `/public/federation-groups/call`, `/roster`, `/confirm` and `/handover`, outside `/remote` because a station asking to join has no partnership yet. An older instance without them returns `404`. The public logo is `route/GroupLogoRoutes`.
- **Acting stations.** `transport/GroupActingStations` is an in-memory registry of stations in the middle of their own call about a group (leaving, joining, managing, marking, moving). The host may push the resulting roster before its response arrives; whichever comes first, the station that acted gets no notification about its own action. An entry left by a call that never returned counts for two minutes.
- **Notifications:** `service/GroupNotices` publishes the events, the handlers in `handler/` turn them into notifications for the stations here that a change concerns.
- **Refusals:** `src/main/java/dev/chojo/ember/api/refusal/FederationRefusal.java`, the `GROUP_*` and `SHARE_GROUP_*` entries from `X-103` on. A refusal the host returns reaches the station as the host gave it (`transport/GroupHostClient`).

## Where to change what

| Change | Start at |
|---|---|
| What a group stores or a member may do | `service/FederationGroupService`, then the roster (`service/Roster`, `transport/RosterDocument`) |
| Which pairs exist and how they start | `service/GroupPairing` |
| What a member instance accepts | `transport/GroupRosterInbox` |
| A new call from member to host | `transport/GroupCall`, `GroupCallSigner`, `GroupCallDesk`, `RemoteGroupMembership` |
| Timing of sync, retries, cleanup | `transport/GroupSync`, `service/GroupHousekeeping` |
| What a station sees | `service/StationGroupService` and the views under `frontend/src/views/stationview/manage/federationgroup*` |

## Traps

- **A roster is checked as sent.** Parse the sealed text only after the seal holds, and never re-encode it before checking.
- **The first roster is the weak spot.** It is trusted only through an open join record; a change that lets a copy appear without one lets anybody plant a group.
- **The host decides limits.** A check made only on the member's instance is not a check; refusals belong in `FederationGroupService`, which every path to a hosted group goes through.
- **A change during a pending handover is lost on the new host**, which is why the freeze exists. Every change to a hosted group runs through `FederationGroupService.change`, which raises the version, locks the group and refuses while a handover waits; a new kind of change goes through it too.
- **Two instances may publish the same group.** Discovery keys a remote card by group and publishing instance; never send a request to an address taken from a card.
