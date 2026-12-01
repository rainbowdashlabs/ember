# Frontend tests

## Unit tests

Vitest with Vue Test Utils. A test sits next to the file it tests: `ProcurementEntryRow.vue` and `ProcurementEntryRow.test.ts`.

```bash
./toolchain.sh fe-test1 ProcurementEntryRow   # matching tests
./toolchain.sh fe-test-watch                  # rerun on change
./toolchain.sh fe-test                        # all tests
./toolchain.sh fe-build                       # tests, linters, types and build
```

- Tests run in a Nuxt environment by default. A test that needs no Nuxt runs much faster with the docblock `// @vitest-environment happy-dom` at the top.
- Build test data with the factories in `src/test/mocks/factories.ts` (`createSessionInfo`, `createMember`, ...) instead of partial objects with type casts. Factories for a feature's own types live in its `api/` module.
- A permission check in a view is tested with `createSessionInfo({permissions: [...]})`.

## Server rendering tests

Code that also runs on the server gets a `*.ssr.test.ts` with `/** @vitest-environment node */`, rendering it through `renderRequest()` from `src/test/ssr.ts`. Each call is a separate request, and a Vue warning fails the render.

## Linters

`./toolchain.sh fe-lint` runs every linter; `./toolchain.sh fe-lint <name>` one of them. Findings are fixed, not suppressed.

| Linter | Checks |
|---|---|
| `eslint` | Code style and the project's own rules in `frontend/eslint/` (confirmations, button rows, texts, links, ...) |
| `duplication` | Copied code |
| `icons` | Every icon used is registered |
| `helpcenter`, `help-index` | Help articles and their search index |
| `api-types` | The generated types match the API description |
| `browser-storage` | Browser storage use |
| `em-dash`, `comments` | No em dashes, no non-doc comments |
| `changelog-languages` | Both changelog files carry the same entries |

The text rules (`i18n-unused-keys`, `i18n-backend-keys`) fail on translation keys nobody uses and on backend enums without a label.
