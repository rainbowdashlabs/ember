# Ember developer wiki

Guides for working on Ember: how the recurring kinds of change are built, end to end, and which existing pieces to reuse. Each guide lists every place a change touches, so nothing is forgotten between backend, frontend, tests and texts.

## Guides

| Page | Covers |
|---|---|
| [Notifications](backend/notifications.md) | Adding a notification type: event, handler, audience, texts, settings, tests |
| [Permissions](backend/permissions.md) | Adding a station or cluster permission: enum, hierarchy, seed row, gating, labels |
| [Modules](backend/modules.md) | Adding a station module or a part of one: switches, gating, what turns off with it |
| [Database migrations](backend/migrations.md) | Patches, the one-patch-per-release rule, comments, migration tests, data tracking |
| [Reusable helpers](helpers.md) | Utilities and components to use instead of writing them again |

## Ground rules

- Every build, test and lint runs through `./toolchain.sh <subcommand>`. `./toolchain.sh help` lists them.
- Source files are English. Only text shown to users is German, and it lives in the translation files.
- Code documents itself. The only comments are doc comments on classes and methods.

## Writing a page

- One page per kind of change. Start with a short "what it is", then an ordered checklist, then the traps.
- Name files and symbols with their path (`feature/inventory/handler/PieceMarkedHandler.java`), not with line numbers, which go stale.
- Point at one real, complete example in the code for every step.
- Keep a page current when the mechanism it describes changes.
- Write each paragraph and list item on one line and leave wrapping to the editor.
