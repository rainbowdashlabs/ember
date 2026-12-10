# Associations

An association (called a cluster in the code, the user interface shows "Verband") is a body that owns several stations: a district association, an umbrella organisation. This page explains what an association is made of, what it sets or locks for its stations, and what a feature has to think about when it adds a station setting. Paths are relative to `src/main/java/dev/chojo/ember/feature/cluster` unless they start with `frontend/` or `src/`.

## What it is made of

- **A home station.** `entity/Cluster` points at a station of its own (`homeStationId`). The association's knowledge base, news, appointments and gear are ordinary rows on that station, written with the ordinary station screens. `service/ClusterService` creates and removes the two together.
- **Its own people.** `service/ClusterMemberService`: accounts acting for the association, in association groups, with `ClusterPermission`s (see [Permissions](../guides/permissions.md)). A cluster member gets no station membership and appears in no station's member list. Requests carry the association in `X-Cluster-Id` (read in `api/auth/AccessGate`); `api/UserSession.clusterPermissions()` holds what they may do there (see [Sessions and access](../security/sessions.md)).
- **Its stations.** A station belongs to at most one association. The association creates stations of its own, or a station applies to join and only its owner may offer that (`service/ClusterApplicationService`). `service/ClusterStationGroupService` files stations into groups, which other settings can target.
- **Pairs.** Every station that joins is paired with the home station (`feature/federation/service/FederationService.createClusterFederation`); that pair is marked `cluster_home` and cannot be paused. `autoFederate` only adds the pairs between the member stations themselves; switching it on (`ClusterService.setAutoFederate`) fills in the missing ones, switching it off leaves existing pairs in place. All these pairs are `cluster_managed`, so a station cannot delete them.

## What it sets for its stations

| Area | Starting point or lock | Where |
|---|---|---|
| Modules | A denied module is a hard no for all its stations or one station group; nothing is deleted, the station is notified | `service/ClusterGovernanceService.setDeniedModules`, `api/auth/ModuleGuard` |
| Look and feel | Theme, colours and the rest of the look are written to every station, each lockable (`themeLocked`, `colorsLocked`, `feelLocked`); the logo is not written, but `logoLocked` stops the station from uploading its own | `ClusterGovernanceService.setLookAndFeel`, `applyLookTo`; `feature/station/route/StationManageRoutes.uploadLogo` (`StationRefusal.LOGO_SET_BY_CLUSTER`) |
| Storage room | The instance grants a pool (`storagePoolBytes`), the association hands out portions; the sum may not exceed the pool | `service/ClusterStorageQuotaService` |
| Storage location | Where its stations' files are kept (`storageBackendReach`), optionally locked (`storageBackendLocked`); a station out of place is shown and moved on demand | `service/ClusterStorageBackendService`, `ClusterStationMoveService` |
| Content | Knowledge, news and appointments written at the home station are shared with every station as they are made | `service/ClusterContentService`, `ClusterAutoShareService` |
| Profile questions | Questions the association asks the people at its stations | `service/ClusterProfileFieldService` |
| Gear | The association's store, dispatched to stations as one movement; tags it recommends; what a loss report has to bring (`lossReportRequires`) | `service/ClusterDispatchService`, `ClusterInventoryService`, `ClusterInventoryTagService` |
| Letters | The association's own document templates, letterheads and fonts are offered to its stations; the page defaults are what the association's own new letter templates start with; releasing a station detaches the letter edges it used | `feature/generator/` (`DocumentTemplateRepository.findOfAssociationOf`, `FontLibrary`, `LetterPageDefaultRepository`), `ClusterService.releaseStation` |

A module denial and a lock are different kinds of reach. A denial stops a module whatever the station thinks. A look-and-feel value without a lock is only a starting point the station may change.

## Checklist: a feature adds a station setting

1. Decide whether an association should be able to set it for its stations: as a starting point (written to the station, which keeps control) or as a lock (the station's control becomes read-only).
2. If yes, store the association's value on the association, write it into the stations in `ClusterGovernanceService` (the only service that writes into station rows), and show the station's control as read-only while locked.
3. If the setting is part of a module, a module denial already covers it; do not add a second switch.
4. If the setting holds content, consider writing it at the home station and letting the auto-share carry it, instead of a parallel association copy.
5. Joining wires in everything the association hands its stations and releasing (`service/ClusterService.releaseStation`) undoes it: what the station brought stays, what the association lent goes back. A new setting the association writes has to fit into both.

## Traps

- **The home station is a station.** It is marked `StationKind.CLUSTER_HOME`, and a query over "all stations" includes it unless it filters it out. `feature/station/repository/StationRepository` has the variants that leave it out (a cluster's member stations, every station that is not a home, the discovery cards); most station lists should use one.
- **A cluster member is not a station member.** Code that needs a member row (an author, a signer) at the home station has to make one; `ClusterContentService` does this for bylines.
- **Locks are enforced where the station writes**, in one of two ways: the save keeps the current value of a locked setting (`feature/station/service/StationService.lookAndFeelLocks` for theme, colours and feel), or the write is refused (`StationManageRoutes.uploadLogo` with `StationRefusal.LOGO_SET_BY_CLUSTER`). A new lockable setting needs one of the two in its own save, or the lock only greys out a control.
