# Adding a station module

A module is a feature a station can switch on and off (lost and found, forms, events). A module can
have parts that switch off on their own, like the inventory's procurement. An association can deny a
module to its stations.

Worked examples: `LOST_AND_FOUND` (a module with its own feature package) and `INVENTORY_PROCUREMENT`
(a part of `INVENTORY`). Paths are relative to `src/main/java/dev/chojo/ember` unless they start with
`frontend/` or `src/`.

## How it works

- **Storage holds what is off.** A station's switched-off modules are rows in
  `station_disabled_module`; an association's denials are rows in `cluster_denied_module`. A new module
  is therefore on at every existing station, and needs no migration of its own.
- **One source of truth**: `feature/station/service/ModuleAvailability.java`. `disabledAt` joins the
  station's switches with the association's denials and adds the parts of every module that is off.
  `StationService.isModuleEnabled` asks it.
- **Switching off deletes nothing.** Routes answer `MODULE_SWITCHED_OFF` (404), the module's permissions
  grant nothing, its notifications are neither written nor shown, its sidebar entries hide. Switching
  on again brings everything back.

## Checklist

### Backend

1. **Enum constant** in `feature/station/entity/StationModule.java`. A part passes its parent:
   `INVENTORY_PROCUREMENT(INVENTORY)`. Write a doc comment on what it covers.
2. **Permissions** of the module name it as their module and hang under a `*_MANAGER` that sits in
   `STATION_ADMINISTRATOR`. See [Permissions](permissions.md), including the seed rows.
3. **Route gating**: every route of the feature names its permission and the module:
   `routes.get(prefix + "/lost-and-found", this::list, StationPermission.LOGIN, StationModule.LOST_AND_FOUND)`.
   - On a part's routes, name the part explicitly when any of the route's permissions belongs to the
     parent (procurement routes accept `INVENTORY_READ`). The guard otherwise keeps the route open as
     long as the parent is on.
   - A handler that must answer regardless carries `@ModuleFree("reason")`.
4. **Architecture test maps**: add the feature package, route class or first address segment to the
   maps in `src/test/java/dev/chojo/ember/architecture/RouteConventionsTest.java`
   (`MODULE_FEATURES`, `MODULE_ROUTE_CLASSES`, `MODULE_PATHS`). Without an entry, the test does not
   check the new routes at all.
5. **Paths the route guard cannot see**: public pages, feeds, federation, background jobs. Ask
   `ModuleAvailability` or `StationService.isModuleEnabled` there.
6. **Federation** (if partners reach the feature): map its `FederationSurface` to the module in
   `feature/federation/contract/FederationSurface.java`.
7. **Notification types** of the feature name the module as their third argument
   (see [Notifications](notifications.md)). A commentable page of the module goes into
   `NotificationLinks.COMMENT_PAGES`. The module's display name goes in the `module` section of
   `src/main/resources/i18n/notifications_{de,en}.json`.
8. **Onboarding and setup** (optional): tasks in `feature/onboarding/entity/OnboardingTask.java`,
   optional setup steps in `feature/station/service/SetupService.java`.
9. **Association home stations**: `ClusterService.CLUSTER_MODULES` decides which modules a new
   association's home station keeps. Existing home stations get the new module on.
10. **Demo data**: a `DemoSeeder` for the feature, bound in `EmberModule`, plus sample notifications in
    `DemoNotificationSeeder`.
11. **API types**: `./toolchain.sh api-types`.

### Frontend

1. **Module registry** `frontend/src/data/stationModules.ts` (`DETAILS`): label key, description key,
   icon and, for a part, `parent`. Order of insertion is the display order; parts follow their parent.
   It is a `Record` over the generated type, so a missing module does not compile.
2. **Texts** in `frontend/src/i18n/de-DE.ts`: `stationManage.module<Name>` and `module<Name>Text`,
   the sidebar label, permission labels.
3. **Sidebar** in `data/sidebar/stationNav.ts` with `runs(StationModule.X)`, usually combined with a
   permission through `both(...)`.
4. **Views** gate buttons and requests with `isModuleEnabled(StationModule.X) && hasPermission(...)`.
   There is no route middleware: an address typed by hand loads the page and the server refuses.
5. **Help centre**: an article per page (a section with two or more pages also gets an overview), the
   help sidebar group, the modules help
   page, and `ENABLED_MODULES` in its fixtures (anything not listed shows as off in the help demo).
   Run `./toolchain.sh fe-help-index` after adding pages.
6. **End to end**: the module's sidebar entries in `frontend/e2e/station-modules.e2e.ts` (`MODULES`).

### Tests that will notice

- `RouteConventionsTest`: every route of a module's feature is gated by that module; a module role never
  stands without a permission.
- `StationPermissionModuleTest`, `StationPermissionSeedTest`: permissions and their seed rows.
- `StationModuleTest` and `frontend/src/data/stationModules.test.ts` hard-code the inventory tree. A new
  inventory part changes their expected counts and order.
- `SwitchedOffModuleNotificationsTest`, `NotificationMessagesTest`.

## Traps

- **The parent is declared twice**, in the Java enum and in `stationModules.ts`. Nothing checks they
  match.
- **Renaming or removing a module needs a migration.** Reading a station's switched-off modules fails
  on an unknown name.
- **The "needs the module" hint** on the module screen is worded for the inventory; a part under
  another parent needs its own text.
- **Generated files** (`schema.ts`, `openapi.json`, `helpPages.generated.ts`) are regenerated, never
  edited.
