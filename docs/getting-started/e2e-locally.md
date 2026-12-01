# End to end tests locally

The stories in `frontend/e2e/` run against their own stack: a database and two backend instances (a home and a peer, for federation), separate from the dev stack. Every checkout gets its own stack and ports, so several worktrees can run stories side by side.

## Run stories

```bash
./toolchain.sh fe-e2e1 inventory        # one story file, by name
./toolchain.sh fe-e2e1 inventory -g "a damaged piece is replaced"   # one test by title
./toolchain.sh fe-e2e-group inventory   # one of the groups CI runs
./toolchain.sh fe-e2e-list              # list the stories without running them
./toolchain.sh fe-e2e-report            # open the last report
```

The first run starts the stack and builds the frontend when no build exists.

## After changes

| Changed | Run |
|---|---|
| Frontend | `./toolchain.sh fe-e2e-built <project> <story>` (rebuilds the frontend first) |
| Backend | `./toolchain.sh docker-e2e-restart`, then the story |
| Another branch migrated the e2e database further | `./toolchain.sh docker-e2e-reset` |
| Anything, from scratch | `./toolchain.sh fe-e2e-fresh` |

`./toolchain.sh docker-e2e-down -v` removes the stack and its data. `./toolchain.sh docker-e2e-prune` removes stacks of worktrees that no longer exist.

Writing stories is described in [End to end stories](../testing/e2e.md).
