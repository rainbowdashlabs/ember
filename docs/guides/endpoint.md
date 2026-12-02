# Adding an endpoint

Worked example: `PUT` and `DELETE /procurement/{id}/ordered` in `feature/inventory/route/ProcurementRoutes.java`, which mark a procurement ordered or planned again. The frontend half is in [Adding a page](page.md).

## Steps

1. **Schema**, if the endpoint needs new columns or tables: see [Database migrations](migrations.md).
2. **Entity**: add the fields to the record and its `map()` (`entity/Procurement.java`).
3. **Repository**: one method with the SQL (`ProcurementRepository.setOrdered`). Named binds (`:id`), text blocks.
4. **Service**: the logic (`ProcurementService.setOrdered`). Turn every expected failure into a refusal; put access decisions that go beyond the route's permissions into a `*Guards` class.
5. **Refusal**, for each new way a request can be turned down: append to the area enum (`InventoryRefusal.PROCUREMENT_NOT_OPEN_TO_ORDER`, code I-339) and add the German text to `frontend/src/i18n/refusals/<area>.ts`.
6. **Route**: register the path in the route class's `register` method with its permissions and module:
   ```java
   routes.put(prefix + "/procurement/{id}/ordered", this::markOrdered,
           StationPermission.INVENTORY_PROCUREMENT, StationModule.INVENTORY_PROCUREMENT);
   ```
   - Several permissions mean "any one of them". A module role never stands alone.
   - The handler is a short `private void markOrdered(Context ctx)`: `StationSession.from(ctx)`, `pathInt(ctx, "id")`, `requireOwnedOrNotFound(...)`, the service call, the status.
   - Register a literal path before a path with a parameter in the same place, otherwise the parameter path takes its requests.
7. **API description**: one `@OpenApi` annotation on the handler, with the full path (including `/api/v1`), method, summary, tag, parameters and responses. Request and response records are nested in the route class; mark nullable fields `@Nullable`.
8. **Binding**: a new route class gets `routesBinder.addBinding().to(YourRoutes.class)` in `EmberModule`. A new method on an existing class needs nothing.
9. **Tests**:
   - a route test with `RouteHarness`: the permitted member gets the answer, a member without the permission gets 403, an id of another station gets 404 (`ProcurementRoutesTest`);
   - service and repository tests for the logic.
10. **Generated files**: `./toolchain.sh api-types`, and commit `src/main/resources/api/openapi.json` and `frontend/src/api/generated/schema.ts`.

## Checks a route has to pass

These run in the `testOther` suite:

- Every handler is registered, and every registered path has exactly one `@OpenApi`.
- A handler taking an id checks the station (through `requireOwnedOrNotFound`, `requireSameStation`, a `*Guards` class, ...), or is marked `@StationFree("reason")`.
- Every route of a module's feature is gated by that module, or marked `@ModuleFree("reason")`.
- No path is shadowed by an earlier one.
- Handlers stay at most 40 lines; path parameters go through `pathInt` and `pathUuid`.
- Routes never use repositories.
