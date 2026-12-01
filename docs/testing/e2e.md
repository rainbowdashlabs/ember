# End to end stories

Stories are Playwright tests in `frontend/e2e/`, each file named `<feature>.e2e.ts`. A file with any other name is not run. Running them is described in [End to end tests locally](../getting-started/e2e-locally.md).

## Writing a story

- A story follows what a person does in the browser, from login to result, and checks what they see.
- People come from the cast (`fixtures/cast.ts`): the manager, a member, the administrator, guardians. The cast is settled once before the run; a story reads its part and never looks up accounts itself.
- Dates come from `fixtures/stationDay.ts`, so a story does not depend on the day it runs.
- Unique names come from `fixtures/unique.ts`, so stories running in parallel do not collide.
- Federation stories use the peer instance through `fixtures/peer.ts`.
- Compare people and records by id, never by address or name.

## Groups

CI runs the stories in groups (`frontend/e2e/groups.json`: cluster, inventory, station, instance, account). Every story belongs to exactly one group; `./toolchain.sh fe-e2e-groups` checks this. Add a new story file to the group of its area.

## Projects

Stories run in Chromium. A `*.ssr.e2e.ts` story runs with JavaScript switched off instead, to check pages that are rendered on the server.
