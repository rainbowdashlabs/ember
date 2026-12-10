# Audience restrictions

How an entry is limited to part of a station ("only the youth group", "only these three people"), how the limit is stored and checked in SQL, and which parts of the frontend edit it. Paths are relative to `src/main/java/dev/chojo/ember` unless they start with `frontend/` or `src/`.

## What it is

- **One table shape per restrictable entry.** Every restriction table has a foreign key to its entry plus exactly one of `user_type`, `group_id`, `tag_id` or `member_id` per row (`feature/restriction/Restriction`). The entry itself carries the mode column. No rows means "everybody at the station".
- **The mode combines the kinds.** `feature/restriction/RestrictionMode`: `AND` (every kind that is named must match) or `OR` (any match is enough). Members named one by one always match, whatever the mode.
- **`feature/restriction/RestrictionType` describes each restrictable entry:** its restriction table and key column, the entry table and id column, its mode column and the manager permission that sees everything. An entry may have more than one: an appointment has `EVENT_VIEW` (who sees it) and `EVENT` (who may register). Two flags change what a type is for. `guardsVisibility` is false for audiences that decide nothing about seeing or using (the attendance time rules, procedure templates, station chats, event categories): they never go through a visibility check, so the manager bypass does not apply to them (an event category is read through `restrictedTo` without it), and they do not keep a group from being deleted. `privateAudience` hides who passes from everybody who does not hold the manager permission (a procedure's managing party).
- **The check runs in the database.** `check_restriction(...)`, a database function, resolves a member's user type, groups and tags against an entry's rows and mode. Private tags never take part: `RestrictionService.setRestrictions` and `setAudience` refuse a private tag (`feature/members/service/PrivateTags.requireChoosable`). `check_restriction` counts every tag a member carries and relies on none being saved; only the member reads of `feature/restriction/repository/RestrictionRepository` leave private tags out themselves.
- **Managers are let through in Java, not in SQL.** The manager permission of the type comes from the member's resolved permissions and reaches the statement as a bound boolean.
- **`feature/restriction/RestrictionSql` builds every predicate:**
  - `restrictedFlag(type, idExpr)`: a `restricted` result column, for lists that mark restricted entries;
  - `existsRestriction(type, idExpr)` and `unrestricted(type, idExpr)`: entries with or without any restriction, the second for public and partner reads, which must never show restricted content;
  - `admits(type, idExpr, memberExpr)`: the `check_restriction` call for one member, without the manager bypass;
  - `visibleFor(type, idExpr, memberExpr, managerExpr)`: `managerExpr OR admits(...)`, the normal read for members.
- **Example:** `feature/news/repository/NewsRepository.java` defines `NEWS_RESTRICTED`, `NEWS_UNRESTRICTED` and `NEWS_VISIBLE_FOR_MEMBER` once as constants and binds `:member_id` and `:is_manager`.
- **Writing and reading the audience** go through `feature/restriction/service/RestrictionService`: `setAudience(type, id, RestrictionAudience)` writes the rows and the mode in one transaction and is the default write, matching the shared audience editor in both directions; `setRestrictions(type, id, RestrictionSelection)` replaces only the rows, for a feature that stores the mode itself; `audienceOf` and `findRestrictionSet` read them, `manages` checks the manager permission, `matchingMembers` lists who passes (for notifications). `RestrictionAudience` is the shape on the wire in both directions; `RestrictionSelection` is the internal write shape behind `setRestrictions`.

## Frontend

- `frontend/src/components/input/RestrictionsField.vue` edits one audience (`v-model` of a `RestrictionSelection`, with the station's groups and tags as props); `RestrictionPicker.vue` is the picker inside it, and `components/input/restriction.ts` creates an empty selection and reads one from the server.
- `components/input/AudienceField.vue` is the labelled form for audiences of people who run something (owners of a budget, managers of a category).
- `frontend/src/composables/useBlockAudience.ts` sets who reads the content blocks below (public page or station members), so news and event blocks show only what that audience may see.
- `frontend/src/composables/useFieldAudiences.ts` reads which profile questions are put to which kind of member.

## Checklist: making an entry restrictable

1. **Tables.** A restriction table in the release's migration patch with the entry's key (`ON DELETE CASCADE`) and the four value columns, exactly one set per row; a mode column on the entry.
2. **Type.** A `RestrictionType` constant with the tables, columns and the manager permission, and the two flags: `guardsVisibility` false only for an audience that decides nothing about seeing or using, `privateAudience` true where who passes must stay with the managers.
3. **Reads.** Every member-facing list and detail query filters with `RestrictionSql.visibleFor` and binds the manager flag from `session.hasPermission(type.managerPermission())`. Every public, partner and anonymous read filters with `RestrictionSql.unrestricted`. Lists that show a lock icon select `restrictedFlag`.
4. **Single reads by id** check the same rule as the list, so an entry hidden from the list cannot be opened by its address. Example: `feature/news/service/NewsService.requireReadable` refuses an entry the member may not see with the same `NEWS_NOT_HERE_OR_NOT_YOURS` as a missing one.
5. **Writes.** The route takes the audience and the service writes it with `RestrictionService.setAudience` (rows and mode together), or with `setRestrictions` where the feature stores the mode itself.
6. **Sharing.** A restricted entry is not served to partners (`unrestricted` in the serving filter, `feature/events/repository/EventFederationRepository` combines it with the reach rule), and sharing one can be refused (`EventRefusal.RESTRICTED_EVENT_NOT_SHARED`, raised for single appointments by `EventShareService` and for event groups by `EventGroupPartnerService`).
7. **Frontend.** `RestrictionsField` in the editor, the lock badge in lists (example: `frontend/src/views/stationview/news/newsshared/NewsEntryHeader.vue`).
8. **Tests.** A repository test with one member inside and one outside the audience, a manager, and the public read.

## Traps

- **An unqualified id binds to the restriction row.** `existsRestriction` writes `EXISTS(SELECT 1 FROM <table> r WHERE r.<fk> = <idExpr>)`. Passed a bare `id`, the expression resolves to `r.id`, the restriction row's own id, and the check runs against the wrong entry. Always pass an alias- or table-qualified expression. This is the bug behind the 26.29.0 fix "New appointments read as restricted": `EventRepository` passed `"id"` in a `RETURNING` clause and now passes `"station_event.id"`.
- **The manager bypass is not in `admits`.** A query that uses `admits` alone hides restricted entries from managers too; use `visibleFor` for member reads.
- **A public read with `visibleFor`** has no member to bind; public and partner reads use `unrestricted`.
- **Expressions are spliced into SQL.** Only constants and named binds go into the expression arguments, never user values.
