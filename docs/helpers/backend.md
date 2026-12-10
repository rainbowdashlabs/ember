# Backend helpers

Paths are relative to `src/main/java/dev/chojo/ember`. Entries marked **(enforced)** are checked by a test or lint rule, so a hand-written copy fails the build.

## Database and transactions

| Helper | Use it for |
|---|---|
| `util/sql/Transactions` | `run` / `call` wrap writes in one transaction; a nested call joins the running one. `afterCommit` defers events and notifications until the commit, drops them on rollback, and runs at once outside a transaction. |
| `util/sql/SqlSupport` | The repeated repository shapes: `findById`, `insertReturning`, `deleteById`, `deleteByIdInStation`, `exists`, `count`, column aliases, escaped `LIKE` patterns. |
| `util/sql/WhereBuilder` | Optional filters of a list query: each fragment is registered with its bind, a null value drops the filter. |
| `util/sql/PermissionHolderSql` | The SQL predicate for "this member holds one of these permissions". Kept equal to the Java resolver by test. |
| `util/sql/MemberNameSql` | A member's display name in SQL, instead of one name lookup per row. Kept equal to `MemberNameResolver` by test. |
| `util/sql/FullTextSearch` | Postgres full text search fragments: vector, prefix query, headline. |

Queries run through [SADU](https://docs.chojo.dev/sadu). Statements are text blocks with named binds (`:name`); `%s` is only for fragments fixed at compile time.

## Refusals

A refusal is the named, translated response to something a request may not do. **(enforced)**

- One enum per area in `api/refusal/` (`InventoryRefusal`, ...), constants as `NAME(number, HttpStatus.X, "Sentence")`. The code is the area prefix plus the number, e.g. `I-335`.
- Throw with `X.raise()`, `.raise(String)` or `.raise(RefusalDetail)`. A detail is a value (`RefusalDetail.text`, `count`, `room`, `range`), never an English sentence.
- A new refusal goes at the end of its enum, one above the highest number there and in `RetiredRefusals`. Codes are never reused; a removed code moves to `RetiredRefusals`.
- Its German text goes in `frontend/src/i18n/refusals/<area>.ts`, keyed by the constant's name.
- A sentence shared by several refusals lives once in `Sentences`.

## Routes

| Helper | Use it for |
|---|---|
| `api/StationSession.from(ctx)` | The session of a route at a station. `UserSession.from(ctx)` only for routes without a station. **(enforced)** |
| `api/RouteSupport` | `pathInt`, `pathUuid`, `requireSameStation`, `requireOwnedOrNotFound` instead of parsing path parameters and comparing station ids by hand. **(enforced)** |
| `api/FileResponse.send` with `util/SafeContentDisposition` | File downloads with safe headers. |
| `api/LogoUploads.require` | Checking an uploaded logo before reading it: present, at most 2 MB, PNG, JPEG, WebP or GIF. Used for station and federation group logos. |
| `api/RateLimits.enforce` with `util/LeakyBucket` | Rate limits that respond with a refusal and Retry-After. |
| `conf/ConfigChanges.apply` | Saving configuration from a route; restores the old values when the file cannot be written. **(enforced)** |
| `*Guards` classes in a feature's service package | Access decisions beyond the route's permissions. |

## Security and access

The mechanisms behind them are explained in the [security section](../security/README.md).

| Helper | Use it for |
|---|---|
| `api/auth/AccessGate`, `api/auth/SessionGate`, `api/auth/CsrfGuard` | Admitting a request: session cookie, CSRF header, roles. Routes only declare roles. |
| `api/auth/StepUpGuard.require(session, category)` | A fresh proof for one sensitive branch of a route; whole routes declare a `StepUpCategory` role instead. |
| `api/auth/StationFree`, `api/auth/ModuleFree` | Marking the deliberate exceptions to the station and module checks, with the reason. **(enforced)** |
| `auth/PasswordHasher`, `auth/TokenHasher` | Hashing passwords and stored bearer tokens. |
| `feature/federation/service/OutboundHttp` | Calling an address somebody else supplied. |
| `feature/federation/service/StationSigner` | Signing as a station; the key never leaves it. **(enforced)** |

## Sharing and audiences

| Helper | Use it for |
|---|---|
| `feature/federation/share/ShareReachSql` | Whether a share reaches a partner (`reaches`), the groups it came through (`viaGroups`), the target tables of every kind. See [Sharing a feature with partners](../guides/sharing.md). |
| `feature/federation/share/ShareGroupTargets`, `ReceivedGroups` | Group uids to local ids when sharing; the groups to keep when reading. |
| `feature/restriction/RestrictionSql` | The audience predicates `visibleFor`, `unrestricted`, `restrictedFlag`, `admits`. See [Audience restrictions](../guides/restrictions.md). |
| `feature/restriction/service/RestrictionService` | Reading and writing an entry's audience (`setAudience`, `audienceOf`). |

## Events, notifications, background work

| Helper | Use it for |
|---|---|
| `event/DomainEventBus` and `DomainEventHandler` | Telling other features that something happened. Events in `event/events/`, handlers in `feature/<feature>/handler/`. **(enforced)** |
| `feature/notifications/service/Notifier` | The one way to notify people. See [Notifications](../guides/notifications.md). |
| `StationAudience`, `ClusterAudience` | Who receives a notification: one member, holders of a permission, guardians, minus the actor. |
| `lifecycle/TaskScheduler`, `TaskSource`, `ScheduledTask`, `ShutdownFlush` | All background work. No class starts its own threads. **(enforced)** |
| `util/HourlyCounters` | Hourly counters, written as deltas. |

## Members, federation, files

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

## Small utilities in `util/`

- `Json`: shared mappers (`MAPPER`, `LENIENT`, `CONFIG_MAPPER`) and `document(text, refusal)` for client JSON. JSONB configuration is a typed record with `parse()` and `toJson()`, never a string.
- `FilePaths.nameOf`, `FilePaths.createParentDirectories`.
- `RandomTokens` and `Sha256` instead of hand-rolled `SecureRandom` or `MessageDigest`.
- `Markdown`, `HtmlSanitizer`, `TextDiff` for text.
- `CsvWriter`, `CsvParser`, `SizeParser`, `MailAddress.require`, `WebOrigins`, `ClientIp`, `SlugGenerator`.
- Nullable defaults with `Objects.requireNonNullElse`, nullable flags with `Boolean.TRUE.equals(flag)`.

