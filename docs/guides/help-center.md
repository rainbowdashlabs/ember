# Writing a help article

Every screen of the station, the association and the administration has an article in the help centre that explains what the screen shows and how to use it. This page explains what an article is made of, where its parts go, and how it is written. Paths are relative to `frontend/src` unless they start with `frontend/` or `src/`.

## What an article is

- **One article per screen.** Every article belongs to exactly one existing view, and every view has one. A screen with a create and an edit mode is one article with a section for each. No articles for screens that do not exist yet or only redirect, and no article mixing two screens. `./toolchain.sh fe-lint helpcenter` fails when a route has no help counterpart.
- **The real components with sample data.** An article shows what the reader will see by mounting the same components the screen uses, with static sample values and no requests, no event handlers and no `v-model` (`:model-value` instead). When the screen's components change, the article changes with them. A shared component that would fetch data gets it handed in instead: the federation groups in articles come from `provideSampleGroups` in `views/helpcenter/stationview/federationGroupSamples.ts`.
- **Everything is explained, simply.** Every tab, button, filter, column, dialog and status visible on the screen is mentioned: what it does and when to use it, never how it works inside.

## Where the parts go

| Part | Where | Example |
|---|---|---|
| The article | `views/helpcenter/<area>/...`, mirroring the view's folder | `views/helpcenter/stationview/manage/FederationGroupsHelp.vue` |
| The page | `pages/helpcenter/...` at the same path as the screen's route, name `help-<route name>`, and the panel's help layout: `helpcenter` for the station, `helpcenter-admin` for the administration, `helpcenter-cluster` for the association | `pages/helpcenter/station/federate/groups/index.vue` with `help-station-federation-groups` |
| The sidebar link | Station: `views/helpcenterstationview/HelpCenterSidebar.vue` and its groups (`ModuleSidebarGroups.vue`, `InventorySidebarGroup.vue`, `QuizSidebarGroup.vue`, `MembersSidebarGroup.vue`, `DocumentsSidebarGroup.vue`); administration: `views/HelpCenterAdminView.vue`; association: `views/HelpCenterClusterView.vue` | `SidebarLink name="help-station-federation-groups"` |
| The texts | `i18n/de-DE.helpcenter.ts` under `helpCenter.<feature>` | `helpCenter.federationGroup.tip` |
| The search index | `composables/helpPages.generated.ts`, written by `./toolchain.sh fe-help-index` | never edited by hand |

The help texts are loaded separately from the application's (`loadHelpcenterMessages`), so a component test of an article does not see them; tests check test ids and the application's own keys instead.

## Building blocks

From `components/helpcenter/`:

- `HelpArticle` (`title`, `subtitle`): the page frame. The title comes from `helpCenter.<feature>.title`.
- `HelpSection` (`title`): every piece of content, sample screens included, sits inside one.
- `HelpTip`: a highlighted tip. Every article has at least one.
- `HelpPermissionGuard` (`permissions`, `label`): wraps a section only some readers need. A signed-in reader sees it only with one of the permissions; a visitor sees it folded behind the label.
- `HelpRoleToggle` (`perspectives`): for a screen that looks entirely different by permission. A signed-in reader gets the perspective that fits; a visitor switches by hand.
- `HelpWizardTip`: the note that the same thing can also be created with a wizard, linking to the wizard's article.
- `HelpList` for a plain list in the article's style, and `HelpFeatureItem`, an icon, title and description card for introducing a capability or a requirement.

Permissions are the specific ones the screen checks (`StationPermission.STATION_FEDERATION`, `NEWS_MANAGER`), imported from `@/api/generated/schema`, not a broad one like `STATION_ADMINISTRATOR`.

## Kinds of article

- **A page article** explains one screen: what it shows, how to use it step by step, at least one sample of the screen, at least one tip.
- **A module overview** opens a section with two or more pages: a short introduction and a list of its pages with icons and one line each. Most are named `help-<section>-module-overview` (for example `help-news-module-overview`), a few older ones `help-<section>-overview` (for example `help-cluster-overview`). Example: `views/helpcenter/clusterview/ClusterOverviewHelp.vue`.
- **Basics** under `views/helpcenter/basics/` explain ideas that belong to no single screen.

## The sample screen

The sample is the most useful part of an article. Before writing it, open the real view and go through what it has:

- every tab, action button, column and filter;
- dialogs, shown inline as they look when open;
- empty states, and at least two different statuses where items have them, with the same badge components;
- what changes by permission (`HelpPermissionGuard`, `HelpRoleToggle`);
- partner and federation features (badges of shared items, partner filters, group badges, copy-to-station buttons);
- where the phone layout differs, mention it.

Use the components the view uses and no others: if the view shows a pending state with `InfoBadge`, the sample does too. Never show a button the screen does not have. Sample data is realistic: German names, plausible dates and values, nothing like "Test 123". Sample labels are texts as well, so they live in the help texts; the screen's own keys may be reused for labels that mirror it. The ESLint config `ember/help-center-text`, which turns on `@intlify/vue-i18n/no-raw-text` for `src/views/helpcenter/**/*.vue`, refuses raw text in help articles.

## How it is written

- **German, addressed with "du".** Friendly and simple, written as if a twelve-year-old were using the software for the first time.
- **Short sentences**, about fifteen words at most, and sections of two to four sentences.
- **Concrete and active**: "Klicke auf den orangen Knopf", not a passive description.
- **No technical words** (API, SMTP, JSON, environment variable). Where one cannot be avoided, explain it once in a simple sentence ("Eine CSV-Datei ist eine Tabelle, die du mit Excel erstellen kannst.").
- **Positions only when they are right.** "Oben rechts" must be checked against the real screen; when unsure, name the button by its label or icon instead.
- **The project's writing rules apply** (see [Writing rules](writing.md)): no em dash, "Organisation" for a station, things do not speak.

## Checklist: a new article

1. The screen exists and is not a redirect.
2. The article sits in the folder that mirrors the view, the page file under `pages/helpcenter/` at the screen's path with name `help-<route name>` and the panel's help layout (`helpcenter`, `helpcenter-admin` or `helpcenter-cluster`).
3. A sidebar link in the panel's help sidebar: `HelpCenterSidebar.vue` or one of its group components for the station, `HelpCenterAdminView.vue` for the administration, `HelpCenterClusterView.vue` for the association.
4. Texts in `de-DE.helpcenter.ts` under `helpCenter.<feature>`, title, subtitle, a "what is" and a "how to" section, at least one tip.
5. The sample screen uses the view's components, covers its tabs, buttons, columns, filters, dialogs and statuses, and makes no requests.
6. Permission-dependent parts are guarded with the screen's permissions.
7. `./toolchain.sh fe-help-index`, then `./toolchain.sh fe-lint helpcenter` and `fe-lint help-index`.

## Checklist: the screen changed

1. Read the view again and compare it with the article: new tabs, buttons, columns, filters, dialogs in; removed ones out.
2. Check badge and component kinds and every position the text mentions.
3. Rerun `fe-help-index` when texts or pages moved.
