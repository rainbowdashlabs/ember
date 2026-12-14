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

To see mails arrive in a real inbox, point a dev or demo backend at one SMTP server through the environment. With `DEV_SMTP_HOST` set, every mail of the instance and of all organisations goes through that server, whatever mail providers the instance and the organisations have configured, and a demo instance sends mail as well, which it otherwise never does. A local catcher such as Mailpit is the usual target.

| Variable | Default | Meaning |
|---|---|---|
| `DEV_SMTP_HOST` | empty | The server; empty switches the whole thing off |
| `DEV_SMTP_PORT` | `1025` | Its port |
| `DEV_SMTP_ENCRYPTION` | `NONE` | `NONE`, `STARTTLS` or `IMPLICIT_TLS` |
| `DEV_SMTP_USER`, `DEV_SMTP_PASSWORD` | empty | Login, where the server asks for one |
| `DEV_SMTP_SENDERADDRESS` | `ember@localhost` | The address every mail is sent from; organisations keep their own display name |

The values are read from the environment only and never written to `config/config.yaml`. There is no daily limit on this server. It only takes effect where `DEMO_DEV` or `DEMO_ENABLED` is set; on any other instance the backend ignores it and logs a warning at start, so a host left in a production environment sends nothing through it.

Seeding the demo sends no mail, also not with a server set: the seeders run without mail, and the last seeding band marks every seeded notification and message as already mailed, so the digests do not mail every demo account after a reset either.

## Configuration

The backend reads `config/config.yaml` from its working directory; the dev stack mounts `docker/config` there. Every setting can be overridden by an environment variable named after its section and field in upper case, such as `DB_HOST` or `DEMO_DEV`. `./toolchain.sh be-settings-catalog` writes the list of all settings.

## A second instance

For trying federation or moving a station between instances, the `transfer` profile starts a second stack (frontend on 3001, API on 8889, database on 5433):

```bash
docker compose -f docker/compose.dev.yaml --profile transfer up
```
