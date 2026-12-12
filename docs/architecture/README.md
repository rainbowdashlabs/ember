# Architecture

| Page | Covers |
|---|---|
| [Backend](backend.md) | Packages, feature layout, wiring, startup |
| [Frontend](frontend.md) | Pages, views, components, API modules, server rendering |
| [A request, end to end](request-flow.md) | One click followed from the button to the database and back |
| [Federation groups](federation-groups.md) | Host and member copies, sealed rosters, push and pull, the pairs groups make, handover, station moves |
| [Associations](associations.md) | The home station, its own people, and what an association sets or locks for its stations |
| [Guardians](guardians.md) | The link between a guardian and a ward, how it is made, what it lets a guardian do, and how documents name guardians |

## Station and organisation

The people using Ember see an **organisation** (German "Organisation"), and its pages live under `/org/`. In the code, the API, the federation messages and the database the same thing is called a **station**: `StationService`, `/api/v1/station/...`, `stationUid`, the `station` tables. Both names mean the same thing, and the code keeps "station" for good. New code uses "station" for names and "organisation" only in text a person reads; mixing "org" into code names makes the code harder to search.

Addresses from before the rename (`/station/...`, `/helpcenter/station/...`, `/public/station/...`, `/station-select`, `/cross-station` and the `?station=` query of the organisation area) redirect permanently to their new form, in `frontend/src/util/renamedAddress.ts`. Links to the public page of an organisation on another instance still use `/public/station/`, because instances from before the rename only know that address.
