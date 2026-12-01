# Adding a permission

Permissions decide what a member may do at a station (`StationPermission`) or in an association
(`ClusterPermission`). They form a tree: a manager permission includes its family, and the
administrator includes every manager.

Worked examples: `INVENTORY_PROCUREMENT` (a permission tied to a module part), `DOCUMENT_SIGN_OTHERS`
(a recent station permission) and `CLUSTER_DOCUMENT_TEMPLATE_EDIT` (a cluster permission). Paths are
relative to `src/main/java/dev/chojo/ember` unless they start with `frontend/` or `src/`.

## How it works

- **The tree is the enum.** A constant lists its children as constructor arguments:
  `NAME(StationModule.X, CHILD_A, CHILD_B)`. `allChildren()`, `includes()` and `grantedBy()` walk it.
  Children are declared before their parent (Java forward references).
- **Grants come from five sources**, joined in `feature/members/service/MemberPermissionResolver.java`:
  user type defaults (`StationUserType.defaultPermissions()`), per-station user type grants, direct
  grants, group grants, and `MEMBER_GUARDIAN` from the guardian relation. Grants are rows pointing at
  `station_permission` / `cluster_permission`, so every permission needs a seed row.
- **Modules switch permissions off.** A permission names its module first. `StationPermission.expand(granted, disabledModules)`
  drops a permission whose module is off, and everything reachable only through it.
- **"Who holds X" in SQL** is `util/sql/PermissionHolderSql.java`, the same rule as the resolver
  written for a whole station. It is driven by the enum and needs no edit for a new permission.
- The permission picker draws the tree from `GET /data/permissions`, starting at
  `STATION_ADMINISTRATOR` (or `CLUSTER_ADMINISTRATOR`). A permission not reachable from there does not
  appear in the picker.

## Checklist: station permission

### Backend

1. **Enum constant** in `api/auth/StationPermission.java` with a doc comment on what it allows and
   what it deliberately leaves out. Pass the module first (`INVENTORY_PROCUREMENT(StationModule.INVENTORY_PROCUREMENT)`),
   unless the name starts with a station-wide prefix (`USER`, `LOGIN`, `MEMBER_`, `STATION_`, `PAGE_`,
   `CHECKLIST_`, `MESSAGE_`); `StationPermissionModuleTest` enforces this both ways.
2. **Hierarchy edge**: add it to its family's manager (`INVENTORY_MANAGER`, `DOCUMENT_MANAGER`, ...). A
   new family manager goes into `STATION_ADMINISTRATOR`. Children stay inside the module family.
3. **Seed row** in the release's migration patch under `src/main/resources/database/postgresql/1/`
   (one patch per release, extended rather than added to):
   ```sql
   INSERT INTO ember_schema.station_permission (name) VALUES ('X') ON CONFLICT (name) DO NOTHING;
   ```
   `StationPermissionSeedTest` fails without it. Callers that look a permission up by name skip a
   missing row silently, so the test is the only safety net.
4. **Route gating**: name it on the route, `routes.get(path, handler, StationPermission.X, StationModule.Y)`.
   Several permissions mean "any one of them". A member without it gets `ROUTE_PERMISSION_MISSING` (403).
   Example: `feature/inventory/route/ProcurementRoutes.java`.
5. **Checks inside a service** where the route role is not enough: `session.hasPermission(X)` and throw a
   feature refusal (see [Reusable helpers](../helpers.md#refusals)). Access decisions live in `*Guards`
   classes of the feature's service package.
6. **Splitting a permission** that members already hold: either let the old one include the new one in
   the enum, or backfill the grant tables (direct, group, user type) in the migration.
7. **Association crossover** (optional): to let an association right grant it at the association's own
   station, add it in `ClusterPermission.atOwnStation`.
8. **API types**: `./toolchain.sh api-types`.

### Frontend

1. **Label and description** in `frontend/src/i18n/de-DE.ts` under `permissions.<NAME>.label` and
   `.desc`. The `i18n-backend-keys` lint rule reads the Java enums and fails on a missing or stale key.
2. **Gating in views**: `hasPermission(StationPermission.X)` from `composables/usePermissions.ts`,
   usually together with `isModuleEnabled(...)`. Import the constant from `@/api/generated/schema`.
3. **Sidebar**: `frontend/src/data/sidebar/stationNav.ts` with `can(...)`, `canAny(...)`, `runs(module)`
   and `both(...)`, e.g. `visible: both(runs(StationModule.INVENTORY_PROCUREMENT), can(StationPermission.INVENTORY_PROCUREMENT))`.
   Pages carry no permission meta; the backend enforces access.
4. **Help centre**: wrap parts that need the permission in `HelpPermissionGuard :permissions="[StationPermission.X]"`.
5. **Picker icon** only for a new top-level family: `components/input/permissionpicker/groupIcons.ts`.

### Tests

- Route tests: `harness.as(TestSessions.member(STATION, StationPermission.X))` and one without it for
  the 403.
- Hierarchy: `src/test/java/dev/chojo/ember/api/auth/PermissionsTest.java`.
- Frontend: `stationNav.test.ts` and view tests with `createSessionInfo({permissions: [...]})`.

## Checklist: cluster permission

1. Constant and children in `api/auth/ClusterPermission.java`, hooked into `CLUSTER_MANAGER` or
   `CLUSTER_ADMINISTRATOR`. Names start with `CLUSTER_`; there is no module.
2. Seed row: `INSERT INTO ember_schema.cluster_permission (name) ...`.
3. Gating: `ClusterPermission.X` as a route role; in services `session.hasClusterPermission(...)`.
4. Frontend constant in `frontend/src/api/clusters.ts`. It is kept by hand, and nothing checks it
   against the Java enum.
5. Label in `de-DE.ts` under `permissions.CLUSTER_X`; sidebar in `data/sidebar/clusterNav.ts` with
   `may(...)`.
6. Tests: `TestSessions.clusterMember(id, ClusterPermission.X)`.

## Traps

- **Not hooked into the administrator** means invisible in the picker and never granted by a manager.
- **No seed row** fails silently at runtime.
- **The name decides whether a module is required.** Pick the prefix on purpose.
- **A part of a module** can be switched off without the parent. Name the part as the permission's
  module when the permission belongs to the part.
