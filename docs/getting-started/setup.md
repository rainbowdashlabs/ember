# Setup

## Install

- [Nix](https://nixos.org/download/) and [direnv](https://direnv.net/). The repository's `shell.nix` brings JDK 25, Node.js 24, Python, Typst, Pandoc, LibreOffice, libwebp, qpdf and the Playwright browsers.
- Docker with the Compose plugin, for the database and the dev stack.

Without Nix, install JDK 25, Node.js 24 and Docker yourself. The document tools (Typst, Pandoc, LibreOffice, libwebp, qpdf) are then needed on the `PATH` for the features that use them.

After cloning, allow the environment once:

```bash
direnv allow
```

A new git worktree needs this again; the toolchain script stops and shows the command when it is missing.

## The toolchain script

Every build, test, lint and formatting command goes through `./toolchain.sh`. It loads the Nix environment itself, so it works from any shell and any directory.

```bash
./toolchain.sh help          # every command, grouped
./toolchain.sh docker        # the commands of one group
```

The first hyphen of a command also reads as a space: `./toolchain.sh docker-app` and `./toolchain.sh docker app` are the same.

## Everyday commands

| Command | Does |
|---|---|
| `./toolchain.sh docker-app` | Starts backend, frontend and database with demo data |
| `./toolchain.sh docker-app-restart` | Rebuilds and restarts the stack, picking up backend changes |
| `./toolchain.sh be-compile` | Compiles backend and test sources |
| `./toolchain.sh be-spotless` | Formats the Java code |
| `./toolchain.sh be-test1 '<pattern>' [suite]` | Runs matching backend tests in one suite |
| `./toolchain.sh fe-build` | Formats, tests, lints, type-checks and builds the frontend |
| `./toolchain.sh fe-test1 <pattern>` | Runs matching frontend tests |
| `./toolchain.sh fe-lint [name]` | All frontend linters, or one of them |
| `./toolchain.sh api-types` | Rewrites the API description and the frontend's generated types after a backend API change |
| `./toolchain.sh verify` | Everything CI checks for backend and frontend, locally |

The full backend verification (`be-verify`) runs every suite and takes long; usually run the tests for what changed and let CI run the rest on the pull request.
