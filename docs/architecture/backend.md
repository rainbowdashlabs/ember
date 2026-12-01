# Backend

Java 25 with [Javalin](https://javalin.io/) for HTTP, Guice for wiring, PostgreSQL through [SADU](https://docs.chojo.dev/sadu). Sources are in `src/main/java/dev/chojo/ember/`.

## Packages

| Package | Holds |
|---|---|
| `api/` | The HTTP edge: the server, sessions (`StationSession`, `UserSession`), JSON mapping, route helpers |
| `api/auth/` | Access: the permission enums, the access gate, module guard, CSRF and step-up checks |
| `api/refusal/` | The named error answers, one enum per area |
| `feature/<name>/` | Everything of one feature (about 50: inventory, events, members, ...) |
| `event/` | The event bus and the event records (`event/events/`) |
| `lifecycle/` | The task scheduler and shutdown handling |
| `conf/` | Configuration (`config/config.yaml`) |
| `auth/` | Password hashing, tokens, secrets, document signing |
| `tracking/` | The data tracking catalog used for station transfer and GDPR |
| `util/` | Shared utilities, see [Backend helpers](../helpers/backend.md) |

Every package is null-marked: types are non-null unless annotated `@Nullable`.

## A feature

Each feature splits into the same sub-packages:

| Sub-package | Holds | Example in `feature/inventory/` |
|---|---|---|
| `route/` | `*Routes` classes: paths, permissions, request and response records (nested in the class) | `ProcurementRoutes` |
| `service/` | Logic, transactions, and `*Guards` classes for access decisions | `ProcurementService`, `MovementGuards` |
| `repository/` | SQL | `ProcurementRepository` |
| `entity/` | Records read from the database, each with a `map()` row mapping | `Procurement` |
| `handler/` | Event handlers | `PieceMarkedHandler` |

Routes talk to services, never to repositories; an architecture test enforces this.

## Wiring

`EmberModule` is the one Guice module. Most extension points are multibinders, so adding a class means adding one binding:

| Binder | For |
|---|---|
| `routesBinder` | Route classes |
| `eventBinder` | Event handlers |
| `TaskSource` binder | Periodic background work |
| `DemoSeeder` binder | Demo data |
| `FederationServer` binder | Endpoints partner stations call |

## Startup

`Bootstrapper` reads the configuration, builds the injector, runs the database migrations, starts the event bus, seeds demo data in dev mode, then starts the HTTP server and the scheduler.

## Routes and the station

Every route lives under `/api/v1`. The station is not part of the address: the frontend sends it in the `X-Station-Id` header, and `StationSession.from(ctx)` returns it with the signed-in member. Station and association ids travel as UUIDs; the JSON mapper converts them from and to the internal numbers by field name (`stationId`, `clusterId`, ...).
