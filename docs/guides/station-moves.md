# Station moves

How a station moves to another Ember instance with its data, its files and its federation identity, and what a feature has to do so its data moves along. Paths are relative to `src/main/java/dev/chojo/ember` unless they start with `src/`.

## What it is

- **One mechanism: the destination pulls.** The station creates a transfer token (`POST /station/transfer/create-token`, `STATION_IMPORT_EXPORT`, in `feature/members/route/TransferRoutes`). The operator carries it to the destination by hand. The destination's administrator starts the import (`POST /admin/transfer/import`), or a station imports into itself (`POST /station/manage/import` in `feature/station/route/StationManageRoutes`). The destination then reads the source table by table through `/public/transfer/{token}/...` and reports `complete` or `abort` at the end.
- **The data tracking file decides what moves.** `feature/station/service/StationExportService` has no per-table code. Every table in `src/main/resources/data_tracking.json` carries a `stationTransfer` status: `TRACKED` tables move (minus their `ignoredColumns`), `IGNORED` ones stay with a written reason, `UNVERIFIED` ones fail the tracking tests until somebody decides. The order comes from the foreign keys (`tracking/engine/TableOrder`). Which files move is not decided there: `TransferFileImporter.transferrableStationCategories()` copies every station-scoped `StorageCategory` that `isMovable()`. The `fileStores` entries of the tracking file only classify a few file stores for the privacy pages.
- **Import walks the same order.** `feature/station/service/StationImportService` hands each table to the `feature/station/transfer/TableImporter` that claims it, or to the generic importer that maps ids through `StationImportContext`. Files are copied by `TransferFileImporter`, or by `SharedStorageFiles` when the destination took over the source's own storage.
- **The station row carries the extras.** The first page of the `station` table also holds what is not a row (`StationExportService.exportTableForTransfer`):
  - the station's federation key, sealed with the transfer token (`feature/federation/service/StationKeyTransfer`), so partners keep trusting it;
  - its AI keys, sealed the same way (`feature/quiz/service/StationAiKeyTransfer`);
  - the partners it leaves behind on its source instance with their public keys (`feature/federation/service/PartnersLeftBehind`);
  - its federation groups (`feature/federationgroup/transport/GroupsOnTheMove`, see [Federation groups](../architecture/federation-groups.md)).
- **Accounts.** An account the destination already has (same address) is not attached silently: the person gets a link request to answer after signing in (`feature/station/transfer/ImportedAccountLinks`).
- **The copy left behind.** After the move the source keeps the old station, refuses partner requests to it with the new address (`StationRefusal.STATION_MOVED_AWAY`, raised in `api/AccessManager`), and partners follow.

## Checklist: a feature's data moves along

1. **Track every new table.** After the migration, run `./toolchain.sh be-data-tracking` and set `stationTransfer` for the new table in the dev panel: `TRACKED` if it belongs to the station, `IGNORED` with a reason if it does not (instance data, a person's own data, caches). See [Generated files](generated-files.md).
2. **Columns that must not travel** go into `ignoredColumns` (the station id, timestamps that mean "here", queue states).
3. **Rows that point at accounts, members or other stations** need a lookup or a custom scope in the tracking entry so the importer can map them. Example: `account` has no station column and is reached through `station_member` with `"customScope": {"viaTable": "station_member", "viaColumn": "account_id", "refColumn": "id", "distinct": true}`; `account_credential` adds a lookup that carries the account's email address.
4. **Files**: a new storage category with a station scope is copied when it is movable (`StorageCategory.isMovable`), through `TransferFileImporter.transferrableStationCategories()`; a category that must stay behind is made local-pinned.
5. **Something that is not a row** (a key, a sealed secret, a remote membership) goes onto the station row's extras, with its counterpart on import, like `StationKeyTransfer` or `GroupsOnTheMove`.
6. **A table that needs logic** on import gets its own `TableImporter`, bound in the multibinder; everything else uses the generic one.
7. **Tests**: `src/test/java/dev/chojo/ember/tracking/DataTrackingTest.java` fails for an `UNVERIFIED` entry; `src/test/java/dev/chojo/ember/feature/station/service/AllTrackedTablesTransferTest.java` and `GenericTransferRoundtripTest.java` move every tracked table through export and import.

## Known limits

- Times that mean "since when here" are not carried; a station still waiting for its manager starts that wait again on the destination.
- Files that belong to a person rather than the station, such as the picture of their signature, stay on the source instance; the destination creates the accounts the bundle brings or asks existing ones to link.
- Partners on other instances learn the new address only when they next call the source and are refused with it.

## Traps

- **An untracked table is not silently skipped.** The tracking test fails until somebody decides; choose deliberately rather than marking everything `IGNORED`.
- **Ids change on import.** Any column holding an id of another row has to be mapped (foreign key or lookup); a plain integer column copied as it is points at the wrong row on the destination.
- **Secrets never travel in the clear.** They are sealed with the transfer token; a new kind of secret follows `StationKeyTransfer`.
