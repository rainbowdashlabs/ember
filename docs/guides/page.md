# Adding a page

Worked example: the lost gear page at `/org/inventory/lost`. The backend half is in [Adding an endpoint](endpoint.md).

## Steps

1. **API function** in the area's module, `frontend/src/api/procurement.ts`:
   ```ts
   /** Marks a planned order as ordered. */
   export async function markOrdered(id: number): Promise<void> {
       await client.put(`/procurement/${id}/ordered`)
   }
   ```
   Plain list, create, update and remove calls come from `createCrudResource` in `api/crud.ts`. A new module is exported from `api/index.ts`.
2. **Page** `pages/org/inventory/lost.vue`: `definePageMeta({layout: 'station', name: 'inventory-lost'})` and the view. The name is how links, the sidebar and the help centre find the page.
3. **View** `views/stationview/inventory/LostView.vue`, its parts in `lostview/`:
   - the root is `<ViewContent>` with title and subtitle from `pages.<route-name>`;
   - data through `useAsyncLoader` and `AsyncSection` (loading, failure, empty);
   - confirmations through `useConfirmAction`, buttons in `ButtonRow`, more than three icon buttons in an `ActionsMenu`;
   - actions gated with `hasPermission(...)` and, for module features, `isModuleEnabled(...)`.
4. **Sidebar entry** in `data/sidebar/stationNav.ts`:
   ```ts
   {kind: 'page', key: 'inventory-lost', label: 'sidebar.inventoryLost', icon: 'circle-question',
    to: '/org/inventory/lost', visible: can(StationPermission.INVENTORY_READ)}
   ```
   A page reached only from inside another page uses `paletteOnly`. The entry's `visible` also decides who may open the address: `middleware/auth.global.ts` sends everybody else to the dashboard. A page without an entry, such as an edit page, names its permission in `PAGE_RULES` (`data/sidebar/stationAccess.ts`), or stands in the test beside it as open to every member; the test fails for a page in neither. A rule there also replaces the entry's condition, for a listed page that a notice or another page opens to more readers. A new icon is registered in `plugins/fontawesome.ts`.
5. **Texts** in `i18n/de-DE.ts`: the sidebar label, `pages.<route-name>.title` and `.subtitle`, and the view's own keys.
6. **Help article**: every page has one.
   - the article in `views/helpcenter/stationview/<area>/<Name>Help.vue`, built from `HelpArticle`, `HelpSection`, `HelpTip`, reusing the real components with sample data;
   - the page in `pages/helpcenter/org/<area>/<name>.vue`, named `help-<route-name>`, so the page's help link finds it;
   - texts under `helpCenter.*` in `i18n/de-DE.helpcenter.ts`;
   - the entry in the help sidebar group (`views/helpcenterstationview/`);
   - `./toolchain.sh fe-help-index` to update the help search.
7. **Tests**: a view test next to the view (`LostView.test.ts`), a test for each part with logic, and a story in `frontend/e2e/` for the main path.

## Checks a page has to pass

- The view's `ViewContent` has a title, and the view does not open with its own header.
- No template block in a view spans 50 lines or more; move it into a component in the view's folder.
- No level of a template holds six or more sections side by side.
- Every sidebar address has a page file, and every app page has a help page.
- Translation keys are all used, and all exist.
