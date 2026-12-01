# Test helpers

Entries marked **(enforced)** are checked by a test or lint rule, so a hand-written copy fails the build.

## Backend

Paths are relative to `src/test/java/dev/chojo/ember`.

| Helper | Use it for |
|---|---|
| `api/RouteHarness` | Route tests over real HTTP: `as(session)`, `run(...)`, `body`, `json`, `refusalOf`, `withModulesOff`. **(enforced)** |
| `api/TestSessions` | Sessions: `member(stationId, permissions...)`, `administrator()`, `clusterMember(...)`. |
| `repository/RepositoryTestBase` | A real database per test class, ready-made repositories and services, factories such as `newNotifier()`, and `assertRefused(refusal, call)`. |
| `feature/federation/FederationTestTransport` | Federation tests with both sides served in process. |
| `api/TestUploads` | Multipart and chunked upload requests. |

Test suites: `testServices` (default), `testRepositories`, `testOther` (routes and architecture rules), `testTracking`. Run one class with `./toolchain.sh be-test1 '<pattern>' <suite>`.


## Frontend

Paths are relative to `frontend/src`.

| Helper | Use it for |
|---|---|
| `test/mocks/factories.ts` | Test data: `createSessionInfo`, `createMember`, `createGroup`, ... instead of partial objects with casts. **(enforced)** |
| `test/ssr.ts` `renderRequest` | Server rendering tests for modules the server reaches. |
| `test/dropdown.ts` | Driving dropdowns. |
| `frontend/e2e/fixtures/` | End to end actors (`cast.ts`), station dates (`stationDay.ts`), sidebar and session helpers. Stories are named `*.e2e.ts`. |
