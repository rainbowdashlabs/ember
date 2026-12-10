# Generated files

Several committed files are written by a tool rather than by hand, so the build does not have to compute them and CI can detect when they are stale. This page lists each one, what writes it, when to run it, what checks it, and how to settle a merge conflict in it.

## The files

| File | Written by | Run it when | Checked by |
|---|---|---|---|
| `src/main/resources/api/openapi.json` (the API description) | `./toolchain.sh be-api-spec` | a route's `@OpenApi` annotation or a record it sends or takes changed | `ApiSpecTest.committedSpecIsWhatAGenerationWrites` (backend tests, `testOther`) |
| `frontend/src/api/generated/schema.ts` (the frontend wire types) | `./toolchain.sh fe-api-types`, from the committed `openapi.json` | after `be-api-spec` | `fe-lint api-types` |
| both of the above | `./toolchain.sh api-types` | the usual way after a backend change: description, then types | as above |
| `src/main/resources/federation_version.json`, the history `src/main/resources/federation_versions.json` and its copy `frontend/src/federation_versions.json` | `./toolchain.sh be-federation-version` | anything that travels between instances changed: a `/remote` endpoint or a record it carries (see [Sharing a feature with partners](sharing.md)) | `FederationVersionTest` (`testOther`) checks `federation_version.json` and the backend history; the frontend copy is unchecked |
| `src/main/resources/data_tracking.json` (what each table and column holds, for the privacy pages) | `./toolchain.sh be-data-tracking` (starts a test database); the entries themselves are edited in the dev panel at `/admin/data-tracking` | a migration added or changed a table or column | `./toolchain.sh be-data-tracking-check`, the `testTracking` suite in CI |
| `frontend/src/data/generated/settings.json` (every configuration setting with key, variable and default, for the help centre's list) | `./toolchain.sh be-settings-catalog` | a setting was added, renamed or got a new default | `SettingsCatalogTest.committedCatalogIsWhatAGenerationWrites` (`testOther`) |
| `frontend/src/composables/helpPages.generated.ts` (the help centre's search index) | `./toolchain.sh fe-help-index` | a help page was added, moved or its text keys changed | `fe-lint help-index` |
| `src/main/resources/cloudflare-ranges.txt` (a snapshot of Cloudflare's address ranges) | `./toolchain.sh be-cloudflare-ranges` | rarely; a running instance fetches the current list at start | nothing; the snapshot only applies until that fetch lands |

Not generated but checked like one: `src/main/resources/browser_storage.json` lists every value the frontend keeps in the browser and the cookies the server sets, for the privacy policy and the consent text. It is kept by hand, and `fe-lint browser-storage` fails when a key the frontend reads or writes is missing from it or a listed key is no longer used. A cookie is listed with the kind `COOKIE` and its necessity in `COOKIE_NECESSITY` (`frontend/src/api/storage.ts`); a key reached through the tab functions or `sessionStorage` has to be listed as `SESSION_STORAGE`.

Also generated: `frontend/package-lock.json`, written by npm. A conflict in it is resolved with `./toolchain.sh fe-install`, which reconciles it with `package.json`.

## Checklist after a change

1. Backend route or wire record changed: `./toolchain.sh api-types`, commit both files.
2. Something under `/remote` or a record it carries changed: `./toolchain.sh be-federation-version`, commit all three JSON files.
3. Migration added a table or column: `./toolchain.sh be-data-tracking`, fill in the new entries in the dev panel, commit.
4. Configuration setting added or changed: `./toolchain.sh be-settings-catalog`.
5. Help page added or moved: `./toolchain.sh fe-help-index`.
6. New browser storage key: add it to `browser_storage.json` by hand.
7. Run `./toolchain.sh fe-lint` before pushing; it runs every frontend check above.

## Merge conflicts

- **Regenerate, never hand-merge.** Take either side of the conflict, finish the merge or rebase of the sources, then run the generator and commit what it writes. For `openapi.json` and `schema.ts` that is `api-types`; the generators read only the merged code, so the result is right whichever side was taken.
- **The federation history keeps shipped entries.** Compatibility between instances is decided by the hashes in `federation_version.json` (`FederationService.contractCompatible`, `FederationContractBinder`). The history `federation_versions.json` only maps hashes to the release that introduced them, so the frontend can show a partner's version by name (`resolveFederationVersion` in `frontend/src/util/federationVersion.ts`). Keep every entry of a released version from both sides of a conflict in `src/main/resources/federation_versions.json`, then run `be-federation-version`, which adds the current hashes; `FederationVersionTest.allCurrentHashesExistInHistory` fails if a current hash is missing. The frontend copy is unchecked and rewritten by the same command, so in a conflict take either side and regenerate.
- **`data_tracking.json`** carries entries edited in the dev panel. Keep both sides' entries, then run `be-data-tracking`: `src/main/java/dev/chojo/ember/tracking/DataTrackingRefresher` merges the live schema into the file, keeps existing verification states and marks a column as unverified again when its type or nullability changed.
- **`browser_storage.json`** is hand-kept: merge both sides' keys and let `fe-lint browser-storage` confirm.

## Traps

- **`fe-api-types` reads the committed description**, not the code. Running it without `be-api-spec` first produces types for the old API.
- **A payload change rolls the federation hash.** Adding a field to a record that partners receive pauses that feature with partners on an older build until they update. That is intended, but it is a reason to bundle such changes into one release.
- **CI fails on stale files only in some jobs.** The backend checks run in the `testOther` and `testTracking` suites, the frontend checks in `fe-lint`. A green local run of one suite does not cover the others.
