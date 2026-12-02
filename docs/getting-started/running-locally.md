# Running locally

## Start the dev stack

```bash
./toolchain.sh docker-app          # build and start, in the background
./toolchain.sh docker-app-logs     # follow the logs
./toolchain.sh docker-app-restart  # rebuild and restart after a backend change
./toolchain.sh docker-app-down     # stop; add -v to delete the data
```

The first start takes a few minutes: the backend compiles inside its container. Watch the logs until it reports being ready.

| Service | Address | Login |
|---|---|---|
| Frontend | http://localhost:3000 | see below |
| Backend API | http://localhost:8888 | |
| PostgreSQL | localhost:5432 | `ember` / `ember`, database `ember` |
| S3 storage (RustFS) | http://localhost:9000, console on 9001 | `emberadmin` / `emberadmin` |
| SFTP | localhost:2222 | `ember` / `ember` |
| SMB | smb://localhost:1445 | `ember` / `ember` |

`./toolchain.sh docker-storage` starts only the database and the storage servers, for running the backend from the IDE instead.

## How changes arrive

- **Frontend**: the Nuxt dev server reloads changed files in the browser.
- **Backend**: no hot reload. `./toolchain.sh docker-app-restart` recompiles and restarts it.

## Demo data and logins

The dev stack runs in dev mode (`DEMO_DEV=true`) and fills the database with demo stations, members, events and gear. It seeds again whenever the database schema changed, and skips seeding otherwise.

- Administrator: `admin@ember.local`, password `demo`.
- Every demo account has the password `demo`. The demo members and their addresses are listed on the station's member pages once logged in as administrator.

`docker-app-down -v` followed by `docker-app` starts from an empty database with fresh demo data.

## Mail

The dev stack sends no mail. The last mail to an address is shown by `GET http://localhost:8888/api/v1/dev/mails/latest?recipient=<address>`. Links in those mails point at the container's address and do not open from the host browser.

## Configuration

The backend reads `config/config.yaml` from its working directory; the dev stack mounts `docker/config` there. Every setting can be overridden by an environment variable named after its section and field in upper case, such as `DB_HOST` or `DEMO_DEV`. `./toolchain.sh be-settings-catalog` writes the list of all settings.

## A second instance

For trying federation or moving a station between instances, the `transfer` profile starts a second stack (frontend on 3001, API on 8889, database on 5433):

```bash
docker compose -f docker/compose.dev.yaml --profile transfer up
```
