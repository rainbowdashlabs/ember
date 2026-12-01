# Reusable helpers

Before writing a utility, check here. Most recurring jobs already have one place that does them, and several are enforced by lint rules or architecture tests, so a hand-written copy fails the build. Entries marked **(enforced)** are checked by a test or lint rule.

Backend paths are relative to `src/main/java/dev/chojo/ember`, backend test paths to `src/test/java/dev/chojo/ember`, frontend paths to `frontend/src`.

## Backend

### Database and transactions

| Helper | Use it for |
|---|---|
| `util/sql/Transactions` | `run` / `call` wrap writes in one transaction; a nested call joins the running one. `afterCommit` defers events and notifications until the commit, drops them on rollback, and runs at once outside a transaction. |
| `util/sql/SqlSupport` | The repeated repository shapes: `findById`, `insertReturning`, `deleteById`, `deleteByIdInStation`, `exists`, `count`, column aliases, escaped `LIKE` patterns. |
| `util/sql/WhereBuilder` | Optional filters of a list query: each fragment is registered with its bind, a null value drops the filter. |
| `util/sql/PermissionHolderSql` | The SQL predicate for "this member holds one of these permissions". Kept equal to the Java resolver by test. |
| `util/sql/MemberNameSql` | A member's display name in SQL, instead of one name lookup per row. Kept equal to `MemberNameResolver` by test. |
| `util/sql/FullTextSearch` | Postgres full text search fragments: vector, prefix query, headline. |

Queries run through [SADU](https://docs.chojo.dev/sadu). Statements are text blocks with named binds (`:name`); `%s` is only for fragments fixed at compile time.

### Refusals

A refusal is the named, translated answer for something a request may not do. **(enforced)**

- One enum per area in `api/refusal/` (`InventoryRefusal`, ...), constants as `NAME(number, HttpStatus.X, "Sentence")`. The code is the area prefix plus the number, e.g. `I-335`.
- Throw with `X.raise()`, `.raise(String)` or `.raise(RefusalDetail)`. A detail is a value (`RefusalDetail.text`, `count`, `room`, `range`), never an English sentence.
- A new refusal goes at the end of its enum, one above the highest number there and in `RetiredRefusals`. Codes are never reused; a removed code moves to `RetiredRefusals`.
- Its German text goes in `frontend/src/i18n/refusals/<area>.ts`, keyed by the constant's name.
- A sentence shared by several refusals lives once in `Sentences`.

### Routes

| Helper | Use it for |
|---|---|
| `api/StationSession.from(ctx)` | The session of a route at a station. `UserSession.from(ctx)` only for routes without a station. **(enforced)** |
| `api/RouteSupport` | `pathInt`, `pathUuid`, `requireSameStation`, `requireOwnedOrNotFound` instead of parsing path parameters and comparing station ids by hand. **(enforced)** |
| `api/FileResponse.send` with `util/SafeContentDisposition` | File downloads with safe headers. |
| `api/RateLimits.enforce` with `util/LeakyBucket` | Rate limits that answer with a refusal and Retry-After. |
| `conf/ConfigChanges.apply` | Saving configuration from a route; restores the old values when the file cannot be written. **(enforced)** |
| `*Guards` classes in a feature's service package | Access decisions beyond the route's permissions. |

### Events, notifications, background work

| Helper | Use it for |
|---|---|
| `event/DomainEventBus` and `DomainEventHandler` | Telling other features that something happened. Events in `event/events/`, handlers in `feature/<feature>/handler/`. **(enforced)** |
| `feature/notifications/service/Notifier` | The one way to notify people. See [Notifications](backend/notifications.md). |
| `StationAudience`, `ClusterAudience` | Who receives a notification: one member, holders of a permission, guardians, minus the actor. |
| `lifecycle/TaskScheduler`, `TaskSource`, `ScheduledTask`, `ShutdownFlush` | All background work. No class starts its own threads. **(enforced)** |
| `util/HourlyCounters` | Hourly counters, written as deltas. |

### Members, federation, files

| Helper | Use it for |
|---|---|
| `feature/members/service/MemberNameResolver` | Every member name in Java: `called`, `identified`, `official`, `greeting`, bulk lookups. |
| `api/MemberIdentity` | A local or partner member on the wire. |
| `feature/federation/transport/FederationTransport` | Asking a partner station: `get`, `getList`, `send`, `deliver`. Features never branch on where the partner runs. **(enforced)** |
| `feature/storage/service/StorageService` | Every stored byte: `store`, `read`, `delete`, by scope, category and key. |
| `feature/media/service/ImageVariants` | Every picture: sizes, formats, sniffing. |
| `feature/documents/service/DocumentIntake` | Member document uploads: size, quota, content check. |
| `feature/question/` (`QuestionCheck`, `QuestionValues`, `MemberEligibility`, ...) | Custom fields and questions. Features never write their own field type switch. |
| `util/SetDiff.of(current, wanted)` | Replace-all writes: what was added, removed and touched. |
| `StationRepository.requireUid` | The uid of a station that exists by construction. |

### Small utilities in `util/`

- `Json`: shared mappers (`MAPPER`, `LENIENT`, `CONFIG_MAPPER`) and `document(text, refusal)` for client JSON. JSONB configuration is a typed record with `parse()` and `toJson()`, never a string.
- `FilePaths.nameOf`, `FilePaths.createParentDirectories`.
- `RandomTokens` and `Sha256` instead of hand-rolled `SecureRandom` or `MessageDigest`.
- `Markdown`, `HtmlSanitizer`, `TextDiff` for text.
- `CsvWriter`, `CsvParser`, `SizeParser`, `MailAddress.require`, `WebOrigins`, `ClientIp`, `SlugGenerator`.
- Nullable defaults with `Objects.requireNonNullElse`, nullable flags with `Boolean.TRUE.equals(flag)`.

## Backend tests

| Helper | Use it for |
|---|---|
| `api/RouteHarness` | Route tests over real HTTP: `as(session)`, `run(...)`, `body`, `json`, `refusalOf`, `withModulesOff`. **(enforced)** |
| `api/TestSessions` | Sessions: `member(stationId, permissions...)`, `administrator()`, `clusterMember(...)`. |
| `repository/RepositoryTestBase` | A real database per test class, ready-made repositories and services, factories such as `newNotifier()`, and `assertRefused(refusal, call)`. |
| `feature/federation/FederationTestTransport` | Federation tests with both sides served in process. |
| `api/TestUploads` | Multipart and chunked upload requests. |

Test suites: `testServices` (default), `testRepositories`, `testOther` (routes and architecture rules), `testTracking`. Run one class with `./toolchain.sh be-test1 '<pattern>' <suite>`.

## Frontend

### Loading, saving, confirming

| Helper | Use it for |
|---|---|
| `composables/useAsyncLoader` | Loading with `loading`, `error`, `reload()`. Render with `components/feedback/AsyncSection`. |
| `composables/useAsyncAction` | A save or other action: busy state, error, protection against double clicks. |
| `composables/useConfirmAction` | Every "are you sure": bind `show` to `ConfirmDeleteModal`; shift-click skips the dialog. **(enforced)** |
| `util/failure.ts` `describeFailure` with `FailureAlert` | Showing what failed, including the refusal text. Generic "did not work" messages are refused by lint. **(enforced)** |
| `util/toast.ts` `showToast` | Toasts. `useFlashMessage` for an inline, self-clearing status. |

### Tables, lists, forms

| Helper | Use it for |
|---|---|
| `components/table/RecordTable` with `useDataTable` | Every list of records shown as a table: typed columns, sorting, filters, mobile cards. Slots `cell-<key>`, `actions`. |
| `components/input/DragList` with `util/reorder.ts` | Lists people order by hand. |
| `useConfigPatch` | Editors that emit a changed configuration. |
| `usePagedList`, `useDebouncedSearch`, `useRouteQueryRef`, `util/listSearch.ts` | Paging, search fields, state in the address. |
| `api/fieldTypes.ts`, `FieldTypePicker`, `FieldAnswerInput`, `QuestionValueDisplay` | Custom fields. Never a local list of field types. |
| `components/comment/CommentSection` | Comments on anything. |

### Building blocks

| Component | Use it for |
|---|---|
| `components/button/ButtonRow` | Two or more buttons on one line; becomes a column on phones. **(enforced)** |
| `PrimaryButton`, `SecondaryButton`, `ErrorButton`, `DeleteButton`, `IconButton`, `SaveButton`, `ActionsMenu` | Buttons. Pass the icon through the `icon` prop. |
| `components/feedback/ConfirmDeleteModal`, `Modal`, `SingleFieldModal` | Dialogs. |
| `components/container/NeutralContainer` | The plain card. |
| `components/layout/ViewContent` | The page shell with title and subtitle. |
| `components/navigation/TabBar` | Tabs; `linked` keeps the tab in the address. |
| `RowLink`, `AppLink` | Rows and cards that open a page are real links. **(enforced)** |
| `components/display/AppIcon` | Icons; register new ones in `plugins/fontawesome.ts`. |
| `SizeBadge` and the other badges | Small status pills. |
| `PageHeader`, `SectionHeader`, `SubHeader` | Headings. |

### Data and formatting

| Helper | Use it for |
|---|---|
| `api/client` | Every request: CSRF, step-up and session handling. |
| `api/crud.ts` `createCrudResource` | Standard list, get, create, update, remove calls. |
| `api/generated/schema.ts` | All wire types and enum constants. Generated by `./toolchain.sh api-types`; never copied by hand. **(enforced)** |
| `util/format.ts` | Dates and times: `formatDate`, `formatDateTime`, `toIsoDate`, `stationToday`. **(enforced)** |
| `util/markdown.ts` with `ProseContent` | Rendering Markdown. **(enforced)** |
| `util/downloadAuthed.ts`, `util/saveBlob.ts`, `util/storage.ts` | Downloads and sizes. |
| `composables/usePermissions` | `hasPermission`, `isModuleEnabled` and the named checks. |
| `data/sidebar/*Nav.ts` | Every sidebar is data: entries with `visible` built from `can`, `canAny`, `runs`, `both`. |
| `util/browserState.ts` | State that only exists in the browser. **(enforced)** |

### Texts and help

- Every visible text is translated through `useI18n()`; code outside components uses `translator` from `util/translatorState.ts`. Texts live in `i18n/de-DE.ts`, help texts in `i18n/de-DE.helpcenter.ts`, refusal texts in `i18n/refusals/`. Unused and missing keys fail lint. **(enforced)**
- Help articles are built from `HelpArticle`, `HelpSection`, `HelpTip`, `HelpPermissionGuard`, and reuse the real view components with sample data. `HelpCenterHint` links a view to its article.

## Frontend tests

| Helper | Use it for |
|---|---|
| `test/mocks/factories.ts` | Test data: `createSessionInfo`, `createMember`, `createGroup`, ... instead of partial objects with casts. **(enforced)** |
| `test/ssr.ts` `renderRequest` | Server rendering tests for modules the server reaches. |
| `test/dropdown.ts` | Driving dropdowns. |
| `frontend/e2e/fixtures/` | End to end actors (`cast.ts`), station dates (`stationDay.ts`), sidebar and session helpers. Stories are named `*.e2e.ts`. |
