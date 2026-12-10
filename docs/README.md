# Ember developer wiki

Guides for working on Ember: how the code is organised, how the recurring kinds of change are built, and which existing pieces to reuse.

## Start here

| Section | Covers |
|---|---|
| [Getting started](getting-started/README.md) | Setup, running the app locally, end to end tests locally |
| [Architecture](architecture/README.md) | Backend and frontend structure, one request followed end to end, federation groups, associations |
| [Security](security/README.md) | Sessions, CSRF, rate limits, second factor, passkeys, step-up, passwords, signed requests between instances |
| [Testing](testing/README.md) | Backend and frontend tests, end to end stories, continuous integration |
| [Reusable helpers](helpers/README.md) | Utilities and components to use instead of writing them again |

## Guides

Each guide lists every place a change touches, with one real example from the code. The last three cover the texts that come with a change: changelog, help articles and the writing rules.

| Guide | Covers |
|---|---|
| [Adding an endpoint](guides/endpoint.md) | Route, service, repository, refusals, API description, route test |
| [Adding a page](guides/page.md) | API function, page, view, sidebar, texts, help article |
| [Database migrations](guides/migrations.md) | Patches, one patch per release, comments, migration tests, data tracking |
| [Notifications](guides/notifications.md) | Event, handler, audience, texts, settings |
| [Permissions](guides/permissions.md) | Station and association permissions: hierarchy, seed row, gating, labels |
| [Modules](guides/modules.md) | Station modules and their parts: switches, gating, what turns off with it |
| [Attachments](guides/attachments.md) | Files from the media library hung on an entry: table, registry, rights, federation, shared frontend parts |
| [Files and images](guides/files-and-images.md) | Storage scopes and categories, quotas, the media library, picture sizes, serving uploads safely, `AuthImage` and downloads |
| [Sharing with partners](guides/sharing.md) | Contract surfaces and versions, the transport, share targets with partners and federation groups, the reach rule, group badges and filter |
| [Audience restrictions](guides/restrictions.md) | Limiting an entry to part of a station: tables, modes, the SQL predicates, the editor |
| [Generated files](guides/generated-files.md) | Every committed file a tool writes: what writes it, when to run it, what checks it, merge conflicts |
| [Demo data](guides/demo-data.md) | Seed bands, adding a seeder, partner stations on one instance, what the public demo does differently |
| [Background jobs](guides/background-jobs.md) | Periodic and deferred work through the task scheduler, shutdown flushes, testing with a fixed clock |
| [Station moves](guides/station-moves.md) | Moving a station to another instance: what the data tracking decides, the extras that travel, known limits |
| [Outgoing channels](guides/outgoing.md) | Calls to user-supplied addresses, mail and mail import, web push, change notices to partners, AI providers |
| [Releases](guides/releases.md) | Release branches, release sync, publishing by label, what follows a release |
| [Writing the changelog](guides/changelog.md) | Audience, sections, the shape and voice of an entry, words that do not belong, the German twin |
| [Writing a help article](guides/help-center.md) | One article per screen, real components with sample data, where the parts go, the voice |
| [Writing rules](guides/writing.md) | No em dash, things do not speak, English sources, doc comments only, German wording |

## Ground rules

- Every build, test and lint runs through `./toolchain.sh <subcommand>`. `./toolchain.sh help` lists them.
- Source files are English. Only text shown to users is German, and it lives in the translation files.
- Code documents itself. The only comments are doc comments on classes and methods.

## Writing a page

- One topic per page, short enough to read in a few minutes. A topic that grows gets its own folder with an overview page.
- Start with a short "what it is", then an ordered checklist, then the traps.
- Name files and symbols with their path (`feature/inventory/handler/PieceMarkedHandler.java`), not with line numbers, which go stale.
- Point at one real, complete example in the code for every step.
- Keep a page current when the mechanism it describes changes.
- Write each paragraph and list item on one line and leave wrapping to the editor.
