# Database migrations

The schema is built from numbered SQL patches that the [SADU](https://docs.chojo.dev/sadu) updater runs on startup. A database records the highest patch it has run and is only ever offered the patches above it.

## Where they live

```
src/main/resources/database/
  version                     1.<highest patch>, e.g. 1.93
  postgresql/1/
    setup.sql                 the initial schema
    patch_1.sql ... patch_N.sql
```

- Write `ember_schema` as the schema name. It is replaced with the configured schema at runtime.
- Every statement ends with `;`.

## One release, one patch

- A branch that is not released yet carries **exactly one** patch of its own. Every further schema change on it edits that file.
- A feature branch into a release branch (`release/vX.Y.Z`) adds to the release's patch. It creates `patch_<newest on main + 1>.sql` only when the release has none yet, and sets `version` to that number.
- A fix that needs schema takes the next free number on `main`. When the release branch is rebased onto it, the release's own patch moves above it.
- `./toolchain.sh db-renumber-patch <from> <to>` renames a patch that is not on `main` yet, together with the version file and every test that names it.
- `./toolchain.sh ci-migration-order` runs the same check as CI: main's patches unchanged and at most one new patch on the release.

## A patch on main is frozen

A database that ran patch N is never offered patch N again, so anything added to that file later reaches only fresh databases. Put the change into the current release's patch instead.

The `verify-migrations-frozen` CI job compares patches against the merge base. When a shipped patch has to be repaired on purpose, put `[modify patch]` in the commit message; the job still lists the change and records that it was made knowingly.

## Writing a patch

1. **Comment everything new.** Every new table and column gets a `COMMENT ON` in the same patch. These comments are the schema documentation and are copied into the data tracking file.
   ```sql
   CREATE TABLE IF NOT EXISTS ember_schema.inventory_item_loss (
       id         SERIAL PRIMARY KEY,
       station_id INT NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
       ...
   );
   COMMENT ON TABLE ember_schema.inventory_item_loss IS 'A lost or damaged piece that was replaced and deleted, ...';
   COMMENT ON COLUMN ember_schema.inventory_item_loss.station_id IS 'The station the piece belonged to.';
   ```
2. **Choose `ON DELETE` on purpose.** `CASCADE` for rows that belong to their parent (a station's data), `SET NULL` for references that may outlive what they point at (who booked something).
3. **Seed rows** for enums stored in tables, such as permissions: `INSERT ... ON CONFLICT (name) DO NOTHING;`.
4. **Data migrations** (backfilling, moving values) go after the schema changes they need.

## Order inside the release patch

Some repository tests (`*MigrationTest`) re-run a slice of the release patch: they cut it from a comment marker to the next marker or to the end of the file, and run that part again against prepared data. A `CREATE TABLE` or `ADD COLUMN` inside or after such a slice runs twice and fails with "already exists".

- Before adding to the patch, find the tests that slice it: `grep -rl "patch_93.sql" src/test/java`.
- Put new tables and columns **above** the earliest replayed block.
- Run them: `./toolchain.sh be-test1 '*MigrationTest' testRepositories`.

## Data tracking

`src/main/resources/data_tracking.json` lists every table and column with what station transfer and the GDPR export and deletion do with it. After any schema change:

```bash
./toolchain.sh be-data-tracking         # refresh the file from a freshly migrated database
./toolchain.sh be-data-tracking-check   # check it is complete and consistent
```

Then fill in the new entries by hand:

| Field | Meaning |
|---|---|
| `verified` per column | The column was looked at and its handling is right. |
| `stationTransfer.status` | `TRACKED` when a station moving to another instance takes the rows along, `IGNORED` when it does not need them. |
| `gdprExport` | `TRACKED` with `identityColumns` (which column names the person) when the rows belong in a person's data export. |
| `gdprDeletion` | One strategy per person column: `DELETE_EXPLICIT` (rows are removed with the person), `NULL` (the reference is cleared, the row stays), `CASCADE` (the foreign key removes it), each with a reason. |

- Descriptions come from the `COMMENT ON` statements. Edit the comment in a patch, never the description in the JSON; a refresh overwrites hand edits.
- `DataTrackingTest` fails when a refresh would change anything besides the timestamp.
- A new station-scoped table usually also needs handling in station transfer; `StationTransferAcceptanceTest` (suite `testOther`) covers it.

## Checklist

1. Edit the release's patch, or create it and set `version`.
2. `COMMENT ON` for every new table and column.
3. New tables above every block a `*MigrationTest` replays.
4. `./toolchain.sh be-data-tracking`, then set `verified`, `stationTransfer`, `gdprExport`, `gdprDeletion`.
5. `./toolchain.sh be-data-tracking-check` and `./toolchain.sh be-test1 '*MigrationTest' testRepositories`.
6. For a release branch: `./toolchain.sh ci-migration-order`.
