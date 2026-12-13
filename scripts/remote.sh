#!/usr/bin/env bash
# The local side of `./toolchain.sh remote`: runs a build or test command of this checkout on a
# stronger build host and brings the results back as if it had run here.
#
# A run pushes the checkout's git history into a bare repository on the host, sends every file git
# sees in the working tree to the remote copy of this checkout, runs `./toolchain.sh <command>` in the
# build container there (scripts/remote-host.sh does the host side), and syncs back the reports and
# every source file the command changed, unless that file was edited here in the meantime.
#
# The host comes from ~/.config/ember/remote.env, which `remote-setup <host>` writes, or from
# EMBER_REMOTE_HOST. Nothing here names a particular host or user.
#
# Usage: scripts/remote.sh run <toolchain command> [args...]
#        scripts/remote.sh setup [host] [--slots N] | status | shell | sync | image | prune
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
HOST_SCRIPT="$ROOT/scripts/remote-host.sh"
BUDGET_SCRIPT="$ROOT/scripts/remote-budget.sh"
CONFIG_FILE="${XDG_CONFIG_HOME:-$HOME/.config}/ember/remote.env"
DEFAULT_SLOTS=3
REPORT_DIRS=(
    build/reports build/test-results build/jacoco build/signing-samples
    frontend/e2e/report frontend/e2e/results frontend/coverage
)
COMMAND_GROUPS=(fe be docker ci release db)

die() {
    echo "remote: $*" >&2
    exit 1
}

info() {
    echo "remote: $*" >&2
}

# Quotes one argument for the remote login shell, whatever shell that is.
quote() {
    printf "'%s'" "${1//\'/\'\\\'\'}"
}

# Quotes every argument and joins them with spaces.
quote_all() {
    local arg out=""
    for arg in "$@"; do out+="$(quote "$arg") "; done
    printf '%s' "${out% }"
}

# One value of the user's configuration file, empty when the file or the key is missing. The file
# holds plain KEY=value lines and is read, never executed.
config_value() {
    [ -f "$CONFIG_FILE" ] || return 0
    sed -n "s/^$1=//p" "$CONFIG_FILE" | tail -1
}

# The home directory of the ssh user on the host.
remote_home() {
    ssh_host 'printf %s "$HOME"'
}

# Reads the user's configuration, the environment winning over the file, and opens the connection.
# Without a configured directory the default below the host user's home is used.
load_config() {
    EMBER_REMOTE_HOST="${EMBER_REMOTE_HOST:-$(config_value EMBER_REMOTE_HOST)}"
    [ -n "$EMBER_REMOTE_HOST" ] ||
        die "no build host configured. Set one up once with: ./toolchain.sh remote-setup <ssh host>"
    start_connection
    EMBER_REMOTE_DIR="${EMBER_REMOTE_DIR:-$(config_value EMBER_REMOTE_DIR)}"
    [ -n "$EMBER_REMOTE_DIR" ] || EMBER_REMOTE_DIR="$(remote_home)/ember-remote"
}

# Opens the shared connection before any lock or FIFO exists, so the background process that keeps
# it open does not inherit them and hold them after this run ends. It also proves that the host is
# reachable without a password prompt, which every later call relies on.
start_connection() {
    local -a options
    mapfile -t options < <(ssh_options)
    ssh "${options[@]}" -O check "$EMBER_REMOTE_HOST" >/dev/null 2>&1 && return 0
    ssh "${options[@]}" -o BatchMode=yes -fN "$EMBER_REMOTE_HOST" </dev/null ||
        die "cannot reach $EMBER_REMOTE_HOST over ssh without a password prompt (an ssh key in the agent is needed)"
}

# ssh options shared by every connection of one run, so all of them reuse one authenticated
# connection instead of opening a new one each.
ssh_options() {
    local control="${XDG_RUNTIME_DIR:-/tmp}/ember-remote-%C"
    printf '%s\n' -o ControlMaster=auto -o "ControlPath=$control" -o ControlPersist=60 -o ServerAliveInterval=30 \
        -o ClearAllForwardings=yes
}

ssh_host() {
    local -a options
    mapfile -t options < <(ssh_options)
    ssh "${options[@]}" -o BatchMode=yes "$EMBER_REMOTE_HOST" "$@"
}

rsync_host() {
    rsync -e "ssh $(ssh_options | tr '\n' ' ') -o BatchMode=yes" "$@"
}

# The SHA-1 of a local file.
sha_of() {
    sha1sum "$1" | cut -d' ' -f1
}

# Copies the host and budget scripts aside once, at the start, and uses those copies for the rest of
# the process. Their names on the host follow their content, so after a script was edited, or
# switched with a branch, while a run is going, the run would otherwise look for a copy that was
# never uploaded.
snapshot_scripts() {
    SNAPSHOT_DIR="$(mktemp -d)"
    trap 'rm -rf "$SNAPSHOT_DIR"' EXIT
    cp "$HOST_SCRIPT" "$SNAPSHOT_DIR/remote-host.sh"
    cp "$BUDGET_SCRIPT" "$SNAPSHOT_DIR/remote-budget.sh"
    HOST_SCRIPT="$SNAPSHOT_DIR/remote-host.sh"
    BUDGET_SCRIPT="$SNAPSHOT_DIR/remote-budget.sh"
}

# Where a script of this checkout lives on the host: named after its content, so worktrees with
# different versions of it never overwrite each other's copy.
host_copy() {
    local name="${1##*/}"
    printf '%s/bin/%s-%s.sh' "$EMBER_REMOTE_DIR" "${name%.sh}" "$(sha_of "$1" | cut -c1-12)"
}

# Runs an action of this checkout's host script. No action reads input, so ssh gets none; inside a
# loop that reads its own input, ssh would otherwise swallow the rest of it.
host_action() {
    ssh_host "bash $(quote "$(host_copy "$HOST_SCRIPT")") $(quote_all "$@")" </dev/null
}

upload_scripts() {
    ssh_host "mkdir -p $(quote "$EMBER_REMOTE_DIR/bin")"
    rsync_host -q --chmod=F755 "$HOST_SCRIPT" "$EMBER_REMOTE_HOST:$(host_copy "$HOST_SCRIPT")"
    rsync_host -q --chmod=F755 "$BUDGET_SCRIPT" "$EMBER_REMOTE_HOST:$(host_copy "$BUDGET_SCRIPT")"
}

# Creates the per-user parts on the host and stops unless the slice setup there matches this
# checkout's scripts, before anything expensive (an image build) can start.
prepare_host() {
    local facts
    facts="$(host_action prepare "$EMBER_REMOTE_DIR" "$(checkout_id)" "$(hostname)	$ROOT" "$(sha_of "$BUDGET_SCRIPT")")"
    grep -qx 'setup=current' <<<"$facts" ||
        die "the host is not set up for this version of the tooling. Run once: ./toolchain.sh remote-setup"
}

# The id of this checkout on the host: the directory name for people reading `docker ps`, and a
# checksum of machine and path so that two worktrees, or two machines, never share one.
checkout_id() {
    local slug sum
    slug="$(printf '%s' "${ROOT##*/}" | tr '[:upper:]' '[:lower:]' | tr -c 'a-z0-9_-' '-')"
    sum="$(printf '%s:%s' "$(hostname)" "$ROOT" | cksum | cut -d' ' -f1)"
    printf '%s-%s' "${slug:0:24}" "$sum"
}

image_files() {
    printf '%s\n' docker/remote.Dockerfile docker/remote-entry.sh
}

# The versions the build image installs, as KEY=value build arguments, from where CI and the frontend
# already define them: Node and Typst from the Verify workflow, Playwright from the lock file.
image_versions() {
    local workflow="$ROOT/.github/workflows/verify.yml" key value
    for key in NODE_VERSION TYPST_VERSION; do
        value="$(sed -n "s/^  $key: *//p" "$workflow" | head -1 | tr -d "\"' ")"
        [ -n "$value" ] || die "$key is missing from the env of .github/workflows/verify.yml"
        printf '%s=%s\n' "$key" "$value"
    done
    value="$(awk '/^    "node_modules\/playwright": \{/ { found = 1; next }
        found && /"version":/ { gsub(/[",]/, "", $2); print $2; exit }' "$ROOT/frontend/package-lock.json")"
    [ -n "$value" ] || die "the Playwright version is missing from frontend/package-lock.json"
    printf 'PLAYWRIGHT_VERSION=%s\n' "$value"
}

# The tag of the build image this checkout needs: a checksum of everything the image is built from.
image_tag() {
    {
        image_files | while read -r file; do cat "$ROOT/$file"; done
        image_versions
    } | sha256sum | cut -c1-16
}

ensure_image() {
    local tag context
    tag="$(image_tag)"
    context="$EMBER_REMOTE_DIR/image/$tag"
    if ! ssh_host "docker image inspect $(quote "ember-remote:$tag") >/dev/null 2>&1"; then
        ssh_host "mkdir -p $(quote "$context")"
        (cd "$ROOT" && image_files | rsync_host -q --files-from=- ./ "$EMBER_REMOTE_HOST:$context/")
    fi
    local -a versions
    mapfile -t versions < <(image_versions)
    host_action ensure-image "$EMBER_REMOTE_DIR" "$(checkout_id)" "$tag" "$context" "${versions[@]}"
    IMAGE_TAG="$tag"
}

# Normalises a toolchain command given in group form (`be verify`) to its hyphenated name.
normalise_command() {
    local group
    for group in "${COMMAND_GROUPS[@]}"; do
        if [ "${1:-}" = "$group" ] && [ $# -ge 2 ]; then
            printf '%s-%s' "$1" "$2"
            return 0
        fi
    done
    printf '%s' "${1:-}"
}

# Whether a toolchain command may run remotely; prints the reason when it may not.
allowed() {
    case "$1" in
        fe-dev | fe-preview | fe-e2e-report | fe-test-watch)
            echo "'$1' is interactive or serves something to look at here; run it locally" ;;
        docker-app* | docker-storage*)
            echo "'$1' drives the development stack with its fixed names and ports; run it locally" ;;
        docker-e2e-prune)
            echo "'$1' would take down stacks of other checkouts on the host; remote-prune cleans up there" ;;
        release-* | db-renumber-patch | be-wrapper)
            echo "'$1' changes git state or publishes; run it locally" ;;
        remote*)
            echo "'$1' is a remote command itself" ;;
        fe-* | be-* | docker-e2e* | docker-frontend | docker-backend | ci-test | verify | api-types | format-check | help)
            return 0 ;;
        *)
            echo "'$1' is not a build, test or verification command" ;;
    esac
    return 1
}

# Every file of the checkout git would see (tracked, or untracked and not ignored) that exists,
# NUL-separated and relative to the checkout. Git decides what is ignored, with every rule it knows
# (negations, the user's excludes file); index entries whose file is gone are left out.
visible_files() {
    local file
    (cd "$ROOT" && git ls-files -co --exclude-standard --deduplicate -z |
        while IFS= read -r -d '' file; do
            if [ -f "$file" ]; then printf '%s\0' "$file"; fi
        done)
}

# Every visible file of the checkout with its SHA-1, one per line.
local_manifest() {
    visible_files | (cd "$ROOT" && xargs -0 -r sha1sum --)
}

# Pushes HEAD and origin/main into the bare repository on the host, under refs of this checkout,
# points the remote checkout at them, then sends exactly the visible files and removes on the host
# the visible files that are not among them. Ignored files are neither sent nor deleted there, so its
# build directories and node_modules stay warm.
sync_up() {
    local id="$1" list="$2"
    local -a refspecs=("+HEAD:refs/ember-remote/$id/head")
    git -C "$ROOT" rev-parse -q --verify refs/remotes/origin/main >/dev/null &&
        refspecs+=("+refs/remotes/origin/main:refs/ember-remote/$id/origin-main")
    GIT_SSH_COMMAND="ssh $(ssh_options | tr '\n' ' ') -o BatchMode=yes" \
        git -C "$ROOT" push -q --no-verify "$EMBER_REMOTE_HOST:$EMBER_REMOTE_DIR/repo.git" "${refspecs[@]}"
    host_action checkout "$EMBER_REMOTE_DIR" "$id"

    rsync_host -q "$list" "$EMBER_REMOTE_HOST:$EMBER_REMOTE_DIR/state/$id/upload.list"
    rsync_host -a --from0 --files-from="$list" "$ROOT/" "$EMBER_REMOTE_HOST:$EMBER_REMOTE_DIR/checkouts/$id/"
    host_action clean-tree "$EMBER_REMOTE_DIR" "$id"
}

# Decides, from three manifests (what was uploaded, what is here now, what the host holds after the
# run), what happens to each file the run changed. Prints one line per such file: `copy` when the
# local file is still what was uploaded, `delete` when the run removed a file that is unchanged here,
# and `skip` when the file was also edited here meanwhile. Files the run left alone, and files that
# already match the host's copy here, print nothing.
classify_changes() {
    awk -v uploaded="$1" -v current="$2" '
        function path(line) { return substr(line, 43) }
        FILENAME == uploaded { up[path($0)] = substr($0, 1, 40); next }
        FILENAME == current { now[path($0)] = substr($0, 1, 40); next }
        {
            p = path($0); h = substr($0, 1, 40); seen[p] = 1
            if (up[p] == h || now[p] == h) next
            if (now[p] == up[p]) print "copy\t" p
            else print "skip\t" p
        }
        END {
            for (p in up) if (!(p in seen) && (p in now)) {
                if (now[p] == up[p]) print "delete\t" p
                else print "skip\t" p
            }
        }' "$1" "$2" "$3"
}

# The host's manifest of the checkout, without its end marker. Fails unless the marker arrived, so a
# broken connection or a failing host script can never pass for a checkout whose files are all gone.
remote_manifest() {
    local manifest
    manifest="$(host_action manifest "$EMBER_REMOTE_DIR" "$1")" || return 1
    [ "$(tail -n1 <<<"$manifest")" = "#end" ] || return 1
    sed '$d' <<<"$manifest"
}

# Brings the reports back, replacing the local ones, and every file the run changed on the host,
# as long as the local copy is still what was uploaded. A file edited here during the run is left
# alone and listed.
#
# It runs where errexit does not apply (its caller must not abort on it), so every step that can
# fail returns explicitly: nothing is copied or deleted from manifests that did not arrive whole, and
# an empty host manifest never deletes anything.
sync_back() {
    local id="$1" uploaded="$2" remote_dir="$EMBER_REMOTE_DIR/checkouts/$1" dir existing
    existing="$(host_action existing "$remote_dir" "${REPORT_DIRS[@]}")" || return 1
    while read -r dir; do
        [ -n "$dir" ] || continue
        mkdir -p "$ROOT/$dir" || return 1
        rsync_host -a --delete "$EMBER_REMOTE_HOST:$remote_dir/$dir/" "$ROOT/$dir/" || return 1
    done <<<"$existing"

    local remote current changed
    remote="$(mktemp)" || return 1
    current="$(mktemp)" || return 1
    changed="$(mktemp)" || return 1
    remote_manifest "$id" >"$remote" || { rm -f "$remote" "$current" "$changed"; return 1; }
    local_manifest >"$current" || { rm -f "$remote" "$current" "$changed"; return 1; }
    classify_changes "$uploaded" "$current" "$remote" >"$changed" || { rm -f "$remote" "$current" "$changed"; return 1; }
    apply_changes "$remote_dir" "$changed" "$([ -s "$remote" ] && echo deletions || echo none)"
    local status=$?
    rm -f "$remote" "$current" "$changed"
    return "$status"
}

# Carries out what classify_changes decided: copies the changed files back from the host, deletes the
# ones the run removed (only when the third argument allows deletions), and lists the skipped ones.
apply_changes() {
    local remote_dir="$1" changed="$2" deletions="$3" copies file
    copies="$(awk -F'\t' '$1 == "copy" { print $2 }' "$changed")"
    if [ -n "$copies" ]; then
        rsync_host -a --files-from=- "$EMBER_REMOTE_HOST:$remote_dir/" "$ROOT/" <<<"$copies" || return 1
        info "brought back $(wc -l <<<"$copies") file(s) the run changed:"
        sed 's/^/remote:   /' <<<"$copies" >&2
    fi
    if [ "$deletions" = deletions ]; then
        while IFS= read -r file; do
            [ -n "$file" ] || continue
            rm -f "$ROOT/$file"
            info "removed $file, which the run deleted"
        done < <(awk -F'\t' '$1 == "delete" { print $2 }' "$changed")
    fi
    while IFS= read -r file; do
        [ -n "$file" ] && info "kept the local $file: the run changed it, but it was edited here meanwhile"
    done < <(awk -F'\t' '$1 == "skip" { print $2 }' "$changed")
    return 0
}

# The lock file of this checkout, in its own git directory, as an absolute path.
lock_path() {
    printf '%s/ember-remote.lock' "$(git -C "$ROOT" rev-parse --absolute-git-dir)"
}

# Holds the lock of this checkout on FD 9 for the rest of the process, so a second remote run from
# the same checkout waits for the first instead of syncing over it.
lock_checkout() {
    command -v flock >/dev/null 2>&1 || return 0
    exec 9>"$(lock_path)"
    if ! flock -n 9; then
        info "another remote run of this checkout is active; waiting for it"
        flock 9
    fi
}

# Runs a command in this checkout's build container on the host, with a terminal when there is one.
#
# Without a terminal the ssh client's stdin is a FIFO opened for reading and writing, so it never
# sees an end of file on its own; the session's stdin on the host ends only when the ssh client
# exits, and the host's watchdog then removes the run. This process kills its ssh client when it is
# itself told to stop, so stopping either one ends the run.
run_on_host() {
    local id="$1" description="$2"
    shift 2
    local tty=0
    [ -t 0 ] && [ -t 1 ] && tty=1
    local command
    command="bash $(quote "$(host_copy "$HOST_SCRIPT")") $(quote_all run "$EMBER_REMOTE_DIR" "$id" "$IMAGE_TAG" "$tty" "$description" "$@")"
    local -a options
    mapfile -t options < <(ssh_options)
    if [ "$tty" = 1 ]; then
        ssh "${options[@]}" -t "$EMBER_REMOTE_HOST" "$command"
        return
    fi
    local fifo_dir client status=0
    fifo_dir="$(mktemp -d)"
    mkfifo "$fifo_dir/stdin"
    exec 8<>"$fifo_dir/stdin"
    rm -rf "$fifo_dir"
    ssh "${options[@]}" -o BatchMode=yes "$EMBER_REMOTE_HOST" "$command" <&8 &
    client=$!
    trap 'kill "$client" 2>/dev/null; exit 143' TERM INT HUP
    wait "$client" || status=$?
    trap - TERM INT HUP
    exec 8<&-
    return "$status"
}

# Takes the lock, uploads the scripts and checks the host's setup: what every command touching this
# checkout's remote copy does first.
begin() {
    load_config
    lock_checkout
    upload_scripts
    prepare_host
}

cmd_run() {
    [ $# -ge 1 ] || die "usage: ./toolchain.sh remote <command> [args...]"
    local command reason
    command="$(normalise_command "$@")"
    [ "$command" = "$1" ] || shift
    shift
    reason="$(allowed "$command")" || die "$reason"

    begin
    ensure_image
    local id list uploaded status=0
    id="$(checkout_id)"
    list="$(mktemp)"
    uploaded="$(mktemp)"
    visible_files >"$list"
    (cd "$ROOT" && xargs -0 -r sha1sum -- <"$list") >"$uploaded"
    sync_up "$id" "$list"
    info "running '$command' on $EMBER_REMOTE_HOST"
    run_on_host "$id" "${ROOT##*/}: $command $*" ./toolchain.sh "$command" "$@" || status=$?
    if [ "$status" -eq 255 ]; then
        info "the connection to $EMBER_REMOTE_HOST broke; nothing was brought back"
    else
        sync_back "$id" "$uploaded" || info "bringing the results back from $EMBER_REMOTE_HOST failed"
    fi
    rm -f "$list" "$uploaded"
    [ "$status" -eq 0 ] || info "'$command' failed on $EMBER_REMOTE_HOST with exit code $status"
    return "$status"
}

cmd_shell() {
    [ -t 0 ] && [ -t 1 ] || die "remote-shell needs a terminal"
    begin
    ensure_image
    local id list
    id="$(checkout_id)"
    list="$(mktemp)"
    visible_files >"$list"
    sync_up "$id" "$list"
    rm -f "$list"
    run_on_host "$id" "${ROOT##*/}: shell" bash
}

cmd_sync() {
    begin
    local id list
    id="$(checkout_id)"
    list="$(mktemp)"
    visible_files >"$list"
    sync_up "$id" "$list"
    rm -f "$list"
    info "synced to $EMBER_REMOTE_HOST:$EMBER_REMOTE_DIR/checkouts/$id"
}

cmd_image() {
    load_config
    upload_scripts
    prepare_host
    ensure_image
    info "build image ember-remote:$IMAGE_TAG is ready on $EMBER_REMOTE_HOST"
}

cmd_status() {
    load_config
    upload_scripts
    host_action status "$EMBER_REMOTE_DIR"
}

cmd_prune() {
    load_config
    upload_scripts
    local here id machine path
    here="$(hostname)"
    while IFS=$'\t' read -r id machine path; do
        [ -n "$id" ] && [ "$machine" = "$here" ] || continue
        [ -d "$path" ] && continue
        info "removing the remote copy of $path, which no longer exists here"
        host_action remove "$EMBER_REMOTE_DIR" "$id"
    done < <(host_action list "$EMBER_REMOTE_DIR")
    host_action prune-images "$EMBER_REMOTE_DIR"
}

# Checks and prepares a build host, then records it in the user's configuration.
#
# The checks run before anything is changed on the host. The resource slice and its budget timer are
# installed in the user's own systemd scope for rootless Docker; for rootful Docker they go into the
# system scope, which asks for sudo once, unless another user installed this very version already.
# The slot count is stored on the host for every user. The build image is built at the end, so the
# first real run does not wait for it.
cmd_setup() {
    local host="" slots=""
    while [ $# -gt 0 ]; do
        case "$1" in
            --slots) slots="${2:?--slots needs a number}"; shift 2 ;;
            -*) die "unknown option $1" ;;
            *) host="$1"; shift ;;
        esac
    done
    [ -n "$host" ] || host="$(config_value EMBER_REMOTE_HOST)"
    [ -n "$host" ] || die "usage: ./toolchain.sh remote-setup <ssh host> [--slots N]"
    slots="${slots:-$DEFAULT_SLOTS}"
    [[ "$slots" =~ ^[1-9][0-9]*$ ]] || die "--slots needs a positive number"

    local tool
    for tool in ssh rsync git sha1sum; do
        command -v "$tool" >/dev/null 2>&1 || die "$tool is missing on this machine"
    done

    EMBER_REMOTE_HOST="$host"
    start_connection
    info "checking $host"
    local report status=0
    report="$(ssh_host bash -s -- check "$(sha_of "$BUDGET_SCRIPT")" "$slots" <"$HOST_SCRIPT")" || status=$?
    grep -v '^fact ' <<<"$report" >&2
    [ "$status" -eq 0 ] || die "$host is missing what is listed above; nothing was changed"

    local configured_host user docker
    configured_host="$(config_value EMBER_REMOTE_HOST)"
    EMBER_REMOTE_DIR="${EMBER_REMOTE_DIR:-}"
    [ -n "$EMBER_REMOTE_DIR" ] || [ "$configured_host" != "$host" ] || EMBER_REMOTE_DIR="$(config_value EMBER_REMOTE_DIR)"
    [ -n "$EMBER_REMOTE_DIR" ] || EMBER_REMOTE_DIR="$(sed -n 's/^fact home=//p' <<<"$report")/ember-remote"
    user="$(sed -n 's/^fact user=//p' <<<"$report")"
    docker="$(sed -n 's/^fact docker=//p' <<<"$report")"
    upload_scripts
    host_action prepare "$EMBER_REMOTE_DIR" "$(checkout_id)" "$(hostname)	$ROOT" "$(sha_of "$BUDGET_SCRIPT")" >/dev/null

    if [ "$docker" = rootless ]; then
        info "installing the resource slice and its budget timer for $user (rootless Docker, no sudo needed)"
        host_action install-user "$EMBER_REMOTE_DIR" "$(host_copy "$BUDGET_SCRIPT")"
    elif grep -qx 'fact system_setup=current' <<<"$report"; then
        info "the resource slice and its budget timer are already installed system-wide"
    else
        info "installing the resource slice and its budget timer system-wide (rootful Docker); sudo asks for a password"
        ssh -t -o ClearAllForwardings=yes "$host" \
            "sudo bash $(quote "$(host_copy "$HOST_SCRIPT")") install-system $(quote "$EMBER_REMOTE_DIR") $(quote "$(host_copy "$BUDGET_SCRIPT")")"
    fi
    info "slots on $host: $(host_action set-slots "$EMBER_REMOTE_DIR" "$slots")"

    prepare_host
    ensure_image

    mkdir -p "$(dirname "$CONFIG_FILE")"
    {
        printf 'EMBER_REMOTE_HOST=%s\n' "$host"
        printf 'EMBER_REMOTE_DIR=%s\n' "$EMBER_REMOTE_DIR"
    } >"$CONFIG_FILE"
    info "$host is ready. Run any build or test there with: ./toolchain.sh remote <command>"
}

main() {
    snapshot_scripts
    case "${1:-}" in
        run) shift; cmd_run "$@" ;;
        setup) shift; cmd_setup "$@" ;;
        status) shift; cmd_status "$@" ;;
        shell) shift; cmd_shell "$@" ;;
        sync) shift; cmd_sync "$@" ;;
        image) shift; cmd_image "$@" ;;
        prune) shift; cmd_prune "$@" ;;
        *) die "unknown remote command: ${1:-}" ;;
    esac
}

if [ "${BASH_SOURCE[0]}" = "$0" ]; then
    main "$@"
    exit $?
fi
