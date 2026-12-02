# A request, end to end

Followed here: clicking "Als bestellt markieren" on a planned procurement.

## In the browser

1. `procurementview/ProcurementEntryRow.vue`: the button emits `ordered` with the procurement id.
2. `ProcurementView.vue` calls `procurement.markOrdered(id)`, then reloads the list. A failure is shown through `describeFailure`.
3. `api/procurement.ts`: `markOrdered` sends `PUT /procurement/{id}/ordered`. The client adds `/api/v1`, the CSRF header and `X-Station-Id`.

## In the backend

4. **Access gate** (`api/auth/AccessGate`), before the handler runs:
   - reads the session cookie and the station header, checks CSRF;
   - the module guard checks that the procurement module is switched on, otherwise `MODULE_SWITCHED_OFF` (404);
   - the role check needs one of the route's permissions, here `INVENTORY_PROCUREMENT`, otherwise 403.
5. **Route** `ProcurementRoutes.markOrdered`: takes the station session, reads the id with `pathInt`, and loads the procurement through `requireOwnedOrNotFound`, which answers 404 for a missing id or one of another station.
6. **Service** `ProcurementService.setOrdered` calls the repository and turns "nothing changed" into the refusal `PROCUREMENT_NOT_OPEN_TO_ORDER` (I-339).
7. **Repository** `ProcurementRepository.setOrdered` runs one `UPDATE` on `equipment_procurement`.
8. The route answers `204`. A refusal thrown anywhere on the way is turned into its status, code and sentence by `ExceptionMapping`.

## Back in the browser

9. On success the list reloads and the row shows "Bestellt". On a refusal, the text for `I-339` from `i18n/refusals/inventory.ts` is shown.
