# Frontend

[Nuxt](https://nuxt.com/) with Vue 3 and TypeScript, styled with Tailwind CSS. Sources are in `frontend/src/`.

## Folders

| Folder | Holds |
|---|---|
| `pages/` | Nuxt file routing. A page file is thin: it sets its layout and route name and renders one view. |
| `views/` | One `<Name>View.vue` per page. Its parts go in a lowercase folder beside it (`LostView.vue`, `lostview/LostTable.vue`). Station views are in `views/stationview/<area>/`, help articles in `views/helpcenter/`. |
| `components/` | Shared building blocks (buttons, tables, dialogs, layout). Auto-imported; views are imported explicitly. |
| `composables/` | Shared logic (`useAsyncLoader`, `useConfirmAction`, `useSession`). |
| `api/` | One module per backend area (`procurement.ts`, `inventory.ts`), the HTTP client, and the generated wire types in `api/generated/schema.ts`. |
| `data/sidebar/` | The sidebars as data, one file per area. |
| `i18n/` | Texts: `de-DE.ts` for the app, `de-DE.helpcenter.ts` for help, `refusals/` for error texts. |
| `layouts/` | Page frames: `station`, `admin`, `cluster`, `account`, `helpcenter`, ... |
| `middleware/` | `auth.global.ts`, the one route guard (sign-in, consent, requirements). |
| `plugins/` | Icon registration and client start-up. |
| `util/` | Formatting, failures, toasts, navigation, browser state. |

## Server rendering

Signed-in areas (`/station/**`, `/admin/**`, `/cluster/**`, `/account/**`, ...) render in the browser only. Public pages (start page, login, public station pages) render on the server too; they load data with `useAsyncData` and set their social preview with `socialMeta()`. The list is in `routeRules` in `nuxt.config.ts`.

## Talking to the backend

`api/client.ts` is the one HTTP client. It prefixes `/api/v1`, adds the CSRF header and the station of the browser tab, and handles step-up prompts. Area modules wrap it in typed functions, and views call those, never the client directly. Wire types and enum constants come only from `api/generated/schema.ts`, which `./toolchain.sh api-types` writes from the backend's API description.
