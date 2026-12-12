# Backend tests

## Suites

Tests are split into suites by package, so CI can run them in parallel and a local run can stay small.

| Suite | Holds |
|---|---|
| `testRepositories` | `*.repository.*`, including the migration tests |
| `testServices` | `*.service.*`, except the people features and finance below |
| `testPeopleServices` | services of account, account links, passkeys, two-factor, members, events, attendance, waiting list, generator, documents, signing |
| `testFinanceServices` | services of finance |
| `testLendingServices` | services of lending |
| `testPeopleRoutes` | routes of the same people features as `testPeopleServices` |
| `testTracking` | the data tracking checks |
| `testOther` | everything else: the other routes, utilities, configuration, and the architecture rules |

```bash
./toolchain.sh be-test1 'ItemDefectServiceTest' testServices   # one class
./toolchain.sh be-test1 '*MigrationTest' testRepositories      # a pattern
./toolchain.sh be-suite testOther                              # one suite in full
./toolchain.sh be-test                                         # every suite
```

A pattern has to name the suite its tests live in; Gradle fails a suite where the pattern matches nothing. A route test (`*RoutesTest`) is in `testPeopleRoutes` for the people features and in `testOther` otherwise, a service test in `testServices`, `testPeopleServices`, `testFinanceServices` or `testLendingServices`.

## Which test for which change

| Change | Test |
|---|---|
| A route: path, permissions, request and response | A route test with `RouteHarness`: the real server over HTTP, with the services mocked. Sign in with `harness.as(TestSessions.member(station, permissions...))`, check the status, the body and the refusal. |
| A service or repository | A test extending `RepositoryTestBase`: a real PostgreSQL in a container, one schema per class, services and repositories ready to use. |
| Logic without the database | Plain JUnit with Mockito for what it depends on. |
| A data migration | A `*MigrationTest`: builds the schema up to the previous patch, seeds the old shape, runs the new patch and checks the result. See [Database migrations](../guides/migrations.md). |
| An event or notification | The handler in `event/DomainEventHandlerTest` with a mocked `Notifier`; the publishing service with a mocked `DomainEventBus`. See [Notifications](../guides/notifications.md). |

## Rules that are tests

These run in `testOther` and fail the build when code breaks a project convention:

- Architecture rules (`architecture/ArchitectureTest`), for example: routes never use repositories, background work goes through the scheduler, event handlers live in their feature.
- Route conventions (`architecture/RouteConventionsTest`): every route of a module is gated by that module, routes taking an id check the station.
- `RefusalCoverageTest`: failures below the routes are named refusals.
- `ApiSpecTest`: the committed API description matches the routes. Fix with `./toolchain.sh api-types`.

`testTracking` checks that `data_tracking.json` matches the schema.

## Null checks

SpotBugs runs the null pointer detectors on the main classes: `./toolchain.sh be-spotbugs` (report in `build/reports/spotbugs/main.html`), also part of `be-verify` and the CI backend build. A finding fails the build.

- **Non-null is the default.** The rule is that every main package carries `@NullMarked` in its `package-info.java` plus `@DefaultAnnotationForMethods(NonNull.class)` and `@DefaultAnnotationForParameters(NonNull.class)`, because SpotBugs does not read the jspecify marker. A new package gets a `package-info.java` with all three. A value that may be null is marked jspecify `@Nullable`. The API description generator reads the same markers.
- **Read a nullable value once.** Put a nullable getter's result into a local, check the local and use the local. Checking `file.contentType() != null` and then calling `file.contentType()` again is a finding, because the second call may return something else. Example: `src/main/java/dev/chojo/ember/feature/account/route/AvatarRoutes.uploadAvatar`.
- **Make the intent explicit.** `Boolean.TRUE.equals(flag)` for a nullable flag, `Objects.requireNonNullElse(value, fallback)` where a default is meant, `Objects.requireNonNull(value, "why")` only where non-null holds by construction. For a station uid that exists by construction, `src/main/java/dev/chojo/ember/feature/station/repository/StationRepository.requireUid(stationId)`; `resolveUid` is nullable and for ids that may point at no station.
- **Records with a compact constructor** lose the `@Nullable` of their components for SpotBugs, so passing null to one is a finding. Do the normalising in a factory method instead, or drop the compact constructor.
- **No suppressions.** There is no `@SuppressFBWarnings` in the code; the only exclusion is the generated configuration classes (`gradle/spotbugs-generated.xml`).

## Coverage

`./toolchain.sh be-coverage` checks the last run against three gates:

- the whole backend may not fall below its current line coverage;
- at least 80 % of the lines a branch changes must be covered;
- every repository class needs 95 % line coverage.
