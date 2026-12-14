# Demo data

How the data of a dev and a demo instance is made, how a feature adds its own, and what the public demo instance does differently. Paths are relative to `src/main/java/dev/chojo/ember` unless they start with `frontend/` or `src/`.

## What it is

- **When it runs.** `feature/system/service/DemoService.initialize`, called at start (`Bootstrapper`), seeds on a demo instance (`demo.enabled`) on every start, and on a dev instance (`demo.dev`) only when the migrations changed since the last seed (see the last trap). It wipes and re-creates the schema, then runs every seeder.
- **Seeders run in bands.** `feature/system/service/DemoSeeder` declares the bands as constants and each seeder returns its band from `order()`. `DemoService` runs the bands in ascending order; seeders in the same band run in parallel, and the run waits between bands, so a seeder sees only what lower bands made. The bands: `STATION` (0), `MEMBERS` (10), `WAITING_LIST` (15, the last band that changes who is a member), `MIRROR_STATION` (20), `EVENTS` (30), `NEWS` (40), `LOST_AND_FOUND` (50), `MODULES` (60, independent features), `FEDERATED_MODULES` (70, features that use the partner made in 60), `FEDERATION_GROUP` (75), `SHOWCASE` (80), `SETUP_STATE` (90), `PORTRAITS` (100), `VIDEO_CASES` (110).
- **Accounts first.** At start only the bands up to `MEMBERS` (and the setup step) run before the instance serves requests, so signing in works at once; the rest seeds in the background. Until the log shows the run as done, the data is partial.
- **Shared state.** `DemoRunContext` carries what belongs to the instance (the administrator, the shared password `demo`, the federation partner) and the stations in the order they were made, each with a `DemoStationContext` (its members, events, news). A seeder that works on a station implements `DemoPerStationSeeder` and is handed the station, so the demo can carry more than one.
- **Federation without a second instance.** `DemoMirrorStationSeeder` (band 20) and `DemoFederationSeeder` make partner stations on the same instance. With `demo.federationForceHttp` the partner is addressed as `http://localhost:<api port>`, so the requests really go through the `/remote` routes and signatures; without it the local transport serves them directly.
- **Notifications.** Most come from the seeders' own service calls. `DemoNotificationSeeder` (band 80) adds one of every notification type for review, pointing at real seeded entries.
- **Stable sessions on dev and demo.** With `demo.stableSessionTokens` (default on), `AuthService.stableSessionTokens()` derives a session token from the account's email address, so a link that signs somebody in survives a restart. There is one session per account, which is why two browsers signed in as the same person share it (see [Second factor, passkeys and step-up](../security/step-up.md)).
- **Demo accounts.** `GET /demo/accounts` (`feature/system/route/DemoRoutes`, only on demo and dev) lists the seeded accounts by station and role; `frontend/src/composables/useDemoAccounts.ts` shows them on the demo login, and `POST /demo/login` (`AuthService.loginAsDemo`) signs in without a password. The end to end fixtures use the same two routes.

## Checklist: seeding a new feature

1. **Pick the band** by what the data needs: members only (`MODULES`), the partner (`FEDERATED_MODULES`), entries of other features (`SHOWCASE`). A new band only when the work must not run beside a band's other seeders, as `FEDERATION_GROUP` exists because joining a group rewrites the pairs the federated modules read in parallel.
2. **Write the seeder** in `feature/system/service/`, as `DemoPerStationSeeder` when the data hangs on a station. Example: `DemoFederationGroupSeeder` for a seeder of the instance, `DemoNotificationSeeder` for one per station.
3. **Make changes through the services** where a service makes them, so checks, events and notifications run as in operation. Repositories are fine for lookups and for raw rows nothing else produces.
4. **Bind it** in `EmberModule` with `demoSeederBinder.addBinding().to(...)`.
5. **Dates** relative to the station's day: the seeders build them with the station's clock (`DemoClock`, `DemoStationDays`), so the demo looks current on any day.
6. **Test it** in `src/test/java/dev/chojo/ember/feature/system/service/DemoServiceTest.java`, which runs the full seed once and checks what the demo has to show (for example `verifyTheJugendflammeEventGroup`). Its `setup()` builds every seeder by hand into `new DemoService(..., Set.of(...))`, so a new seeder is added there as well as in `EmberModule`.

## The public demo instance

A demo instance (`demo.enabled`) is on the internet and shared by every visitor, so it differs from a dev instance in several places:

- Data is reset after `demo.idleResetMinutes` (default 15) without signed-in requests.
- `ApiServer.handleDemoGuard` is the one guard for what a shared account must not do. Its exact paths are `DEMO_BLOCKED_PATHS` (blocked for every method) and `DEMO_BLOCKED_WRITE_PATHS` (blocked for writes), for example changing passwords, deleting the station, storage backends and AI generation. Beside them it matches method and pattern for parameterised paths: role changes, security key registration, accepting invites, the public waiting-list sign-up, page and knowledge base uploads, peer probes, lending requests, AI model calls, creating and deleting stations. `RouteConventionsTest.noDemoBlockedPathAnswersAGet` keeps reads out of the first list.
- Step-up is waived (`StepUpGuard`), because a visitor clicked a face and has nothing to prove themselves with; a dev instance is not exempt.
- Passkeys are held at `OFF` (`PasskeyModeService`), so one visitor cannot put a credential on an account the next visitor uses.
- Rate limits stay on; most are off on a dev instance.

## Traps

- **Mail from a seeder.** Seeders run inside `MailSilence`, so a service they call queues no mail. That holds for the seeder's own thread only: work a seeder hands to another thread mails as usual. Notifications and messages a seeder writes are marked as mailed by `DemoMailCaughtUpSeeder` in the last band; a seeder that adds another kind of mailed record has to mark it there too, or the next digest mails it to every demo account once `DEV_SMTP_HOST` is set (see [Running locally](../getting-started/running-locally.md#mail)).
- **Depending on a seeder in the same band.** Order inside a band is not defined; what a seeder reads has to come from a strictly lower band.
- **Changing the roster after `WAITING_LIST`.** Later bands read the members in parallel; adding or removing a member there breaks seeders running beside it.
- **A seeder that writes rows directly** skips the events a service would raise, so notifications, counters or federation pushes the demo should show never appear.
- **A dev instance does not reseed on every start.** It reseeds only when the schema fingerprint changes (`SchemaFingerprint`, a `.demo-schema-hash` file, or `.demo-schema-hash.<DB_HOST>`, next to the working directory). Dropping the database or its volume leaves that file unchanged, so the start runs the migrations and seeds nothing. To see a seeder change, call `POST /api/v1/dev/reset` (`feature/system/route/DevRoutes`, dev only, `DemoService.resetAndSeed`) or delete the `.demo-schema-hash` file.
