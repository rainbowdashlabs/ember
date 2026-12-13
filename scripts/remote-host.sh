#!/usr/bin/env bash
# The host side of `./toolchain.sh remote`: everything that has to happen on the build host, as one
# script the local side uploads under a name derived from its content and calls over ssh with an
# action and its arguments. Several worktrees with different versions of it can therefore run at once.
#
# It works with rootless and with rootful Docker. Rootless Docker runs every container as the calling
# user and places it in that user's systemd manager, so the resource slice and its budget timer live
# in the user's own scope and need no root. Rootful Docker places containers in the system manager,
# so `install-system` (run once with sudo by `remote-setup`) installs the slice and the timer there,
# and the containers run with the caller's uid.
#
# Every container a run causes sits in `ember-remote.slice`, whose limits scripts/remote-budget.sh
# keeps at 90 % of the host minus everything outside it. Slots, held as flocks in one directory shared
# by every user of the host, admit only a fixed number of runs at once; their number is stored in the
# same directory, so every user admits against the same count.
set -euo pipefail

SETUP_VERSION=1
SLICE=ember-remote.slice
SLOT_DIR=/tmp/ember-remote-slots
DEFAULT_SLOTS=3
IMAGE_REPO=ember-remote
RUN_LABEL=ember.remote.run
SYSTEM_BUDGET=/usr/local/libexec/ember-remote-budget.sh
SYSTEM_MARKER=/etc/ember-remote/setup-version
MIN_DISK_GB=30

die() {
    echo "remote: $*" >&2
    exit 1
}

# Whether the Docker daemon this user talks to is rootless.
docker_rootless() {
    docker info --format '{{.SecurityOptions}}' 2>/dev/null | grep -q rootless
}

# The unix socket of the Docker daemon this user talks to, as a path on the host.
docker_socket() {
    local endpoint="${DOCKER_HOST:-}"
    [ -n "$endpoint" ] || endpoint="$(docker context inspect --format '{{.Endpoints.docker.Host}}' 2>/dev/null || true)"
    endpoint="${endpoint#unix://}"
    printf '%s' "${endpoint:-/var/run/docker.sock}"
}

# The systemctl scope the slice is managed in: the user's own manager for rootless Docker, the
# system manager otherwise.
slice_scope() {
    if docker_rootless; then printf -- '--user'; else printf -- '--system'; fi
}

# The SHA-1 of a file, empty when it does not exist.
file_sha() {
    [ -f "$1" ] && sha1sum "$1" | cut -d' ' -f1 || true
}

# Whether the slice and the budget timer this checkout's scripts expect are installed: the installed
# budget script must be the one with the given SHA-1, and the unit layout must be this version's.
setup_current() {
    local dir="$1" budget_sha="$2"
    if docker_rootless; then
        [ "$(cat "$dir/libexec/setup-version" 2>/dev/null)" = "$SETUP_VERSION" ] &&
            [ "$(file_sha "$dir/libexec/remote-budget.sh")" = "$budget_sha" ] &&
            systemctl --user is-enabled ember-remote-budget.timer >/dev/null 2>&1
    else
        [ "$(cat "$SYSTEM_MARKER" 2>/dev/null)" = "$SETUP_VERSION" ] &&
            [ "$(file_sha "$SYSTEM_BUDGET")" = "$budget_sha" ] &&
            [ -f "/etc/systemd/system/$SLICE" ]
    fi
}

# Creates the given number of labelled probe networks and removes them again, after removing any
# probe an earlier check left behind, because each end-to-end run needs a network of its own and a
# daemon whose address pools are used up refuses them. Prints the reason when it fails: the place of
# the setting for used-up pools, otherwise the daemon's own first line of error.
probe_networks() {
    local count="$1" label=ember.remote.probe i error="" config
    docker network ls -q --filter "label=$label" | xargs -r docker network rm >/dev/null 2>&1 || true
    for i in $(seq 1 "$count"); do
        error="$(docker network create --label "$label" "ember-remote-probe-$$-$i" 2>&1 >/dev/null)" || break
        error=""
    done
    if ! docker network ls -q --filter "label=$label" | xargs -r docker network rm >/dev/null 2>&1; then
        error="${error:-the probe networks could not be removed again}"
    fi
    [ -z "$error" ] && return 0
    if grep -q "address pool" <<<"$error"; then
        if docker_rootless; then config="${XDG_CONFIG_HOME:-$HOME/.config}/docker/daemon.json"; else config=/etc/docker/daemon.json; fi
        printf 'its address pools are used up; add "default-address-pools" to %s and restart Docker' "$config"
    else
        printf '%s' "$(head -n1 <<<"$error")"
    fi
    return 1
}

# Checks everything the host needs, printing one line per check, and fails when anything is missing.
# Ends with key=value facts the local side records.
action_check() {
    local budget_sha="${1:-}" slots="${2:-1}" missing=0 tool
    report() {
        if [ "$1" = ok ]; then echo "  ok       $2"; else echo "  missing  $2"; missing=1; fi
    }

    [ "$(uname -s)" = Linux ] && report ok "Linux" || report no "Linux (this host runs $(uname -s))"
    [ -d /run/systemd/system ] && report ok "systemd" || report no "systemd as the init system"
    [ -f /sys/fs/cgroup/cgroup.controllers ] && report ok "cgroup v2" || report no "cgroup v2"
    for tool in docker rsync git flock cksum sha1sum awk bash; do
        command -v "$tool" >/dev/null 2>&1 && report ok "$tool" || report no "$tool on PATH"
    done
    if docker info >/dev/null 2>&1; then
        report ok "Docker reachable without sudo"
        local networks_error
        if networks_error="$(probe_networks "$slots")"; then
            report ok "Docker can create a network for each of $slots end-to-end runs at once"
        else
            report no "Docker can create a network for each of $slots end-to-end runs at once ($networks_error)"
        fi
        [ "$(docker info --format '{{.CgroupDriver}}')" = systemd ] &&
            report ok "Docker on the systemd cgroup driver" ||
            report no "Docker on the systemd cgroup driver (set \"exec-opts\": [\"native.cgroupdriver=systemd\"])"
        if docker_rootless; then
            local uid controllers
            uid="$(id -u)"
            controllers="/sys/fs/cgroup/user.slice/user-$uid.slice/user@$uid.service/cgroup.controllers"
            grep -qw cpu "$controllers" 2>/dev/null && grep -qw memory "$controllers" 2>/dev/null &&
                report ok "cpu and memory controllers delegated to this user" ||
                report no "cpu and memory controllers delegated to this user (a drop-in for user@.service with Delegate=cpu memory pids, then a new login)"
            loginctl show-user "$(id -un)" -p Linger 2>/dev/null | grep -q yes &&
                report ok "lingering enabled, so the budget timer runs without a login" ||
                report no "lingering for this user (sudo loginctl enable-linger $(id -un))"
        elif [ -e /etc/NIXOS ]; then
            report no "a host where units can be written to /etc/systemd/system (on NixOS with rootful Docker, declare the slice and timer in the system configuration, or use rootless Docker)"
        fi
    else
        report no "Docker reachable without sudo"
    fi
    local free_gb
    free_gb=$(df -Pk "$HOME" | awk 'NR == 2 { print int($4 / 1024 / 1024) }')
    [ "${free_gb:-0}" -ge "$MIN_DISK_GB" ] && report ok "${free_gb} GB free in $HOME" ||
        report no "at least $MIN_DISK_GB GB free in $HOME (${free_gb:-0} GB now)"

    echo "fact home=$HOME"
    echo "fact user=$(id -un)"
    echo "fact cpus=$(nproc)"
    echo "fact memory_gb=$(awk '$1 == "MemTotal:" { printf "%d\n", $2 / 1024 / 1024 }' /proc/meminfo)"
    if docker info >/dev/null 2>&1; then
        if docker_rootless; then echo "fact docker=rootless"; else echo "fact docker=rootful"; fi
        if ! docker_rootless && [ -n "$budget_sha" ] && setup_current "" "$budget_sha"; then
            echo "fact system_setup=current"
        fi
    fi
    return "$missing"
}

# The slice unit and the budget service and timer, written for the given manager.
write_units() {
    local unit_dir="$1" budget="$2" scope="$3" wanted_by="$4" bash
    bash="$(command -v bash)"
    mkdir -p "$unit_dir"
    cat >"$unit_dir/$SLICE" <<EOF
[Unit]
Description=Builds and tests started by ./toolchain.sh remote

[Slice]
CPUAccounting=yes
MemoryAccounting=yes
CPUWeight=20
EOF
    cat >"$unit_dir/ember-remote-budget.service" <<EOF
[Unit]
Description=Keeps $SLICE within 90 % of the host minus what runs outside it

[Service]
Type=oneshot
ExecStart=$bash $budget $scope
EOF
    cat >"$unit_dir/ember-remote-budget.timer" <<EOF
[Unit]
Description=Recomputes the limits of $SLICE

[Timer]
OnActiveSec=0
OnUnitActiveSec=10s
AccuracySec=1s

[Install]
WantedBy=$wanted_by
EOF
}

# Installs the slice and its budget timer in the calling user's systemd manager (rootless Docker).
# The budget script is copied to a fixed place, so the timer keeps running the installed version
# whatever later uploads do.
action_install_user() {
    local dir="$1" budget="$2"
    docker_rootless || die "Docker on this host is rootful; the slice is installed with install-system"
    install -D -m 755 "$budget" "$dir/libexec/remote-budget.sh"
    write_units "${XDG_CONFIG_HOME:-$HOME/.config}/systemd/user" "$dir/libexec/remote-budget.sh" --user default.target
    systemctl --user daemon-reload
    systemctl --user enable --now ember-remote-budget.timer >/dev/null
    bash "$dir/libexec/remote-budget.sh" --user
    printf '%s\n' "$SETUP_VERSION" >"$dir/libexec/setup-version"
}

# Installs the slice and its budget timer in the system manager (rootful Docker). Runs as root.
action_install_system() {
    local budget="$2"
    [ "$(id -u)" -eq 0 ] || die "install-system needs root"
    install -D -m 755 "$budget" "$SYSTEM_BUDGET"
    write_units /etc/systemd/system "$SYSTEM_BUDGET" --system timers.target
    systemctl daemon-reload
    systemctl enable --now ember-remote-budget.timer >/dev/null
    bash "$SYSTEM_BUDGET" --system
    install -D -m 644 /dev/null "$SYSTEM_MARKER"
    printf '%s\n' "$SETUP_VERSION" >"$SYSTEM_MARKER"
}

# The directory shared by every user of the host: slot locks, their descriptions, the slot count and
# the image lock.
shared_dir() {
    if [ ! -d "$SLOT_DIR" ]; then
        mkdir -p "$SLOT_DIR" 2>/dev/null || true
        chmod 1777 "$SLOT_DIR" 2>/dev/null || true
    fi
}

# Creates a lock file in the shared directory unless it exists. Another user may create it in the
# same moment, which is as good.
shared_lock_file() {
    [ -e "$1" ] || { (umask 022 && : >"$1") 2>/dev/null || true; }
}

# The number of slots on this host. The shared directory holds it for every user; after a reboot
# empties it, the caller's own record of what remote-setup set puts it back.
host_slots() {
    local dir="$1" slots
    shared_dir
    slots="$(cat "$SLOT_DIR/slots" 2>/dev/null || true)"
    if ! [[ "$slots" =~ ^[1-9][0-9]*$ ]]; then
        slots="$(cat "$dir/slots" 2>/dev/null || echo "$DEFAULT_SLOTS")"
        [[ "$slots" =~ ^[1-9][0-9]*$ ]] || slots=$DEFAULT_SLOTS
        (umask 022 && printf '%s\n' "$slots" >"$SLOT_DIR/slots") 2>/dev/null || true
    fi
    printf '%s' "$slots"
}

# Sets the host's slot count, unless another user set it already; prints the count in force.
action_set_slots() {
    local dir="$1" slots="$2" owner
    printf '%s\n' "$slots" >"$dir/slots"
    shared_dir
    owner="$(stat -c %U "$SLOT_DIR/slots" 2>/dev/null || true)"
    if [ -z "$owner" ] || [ "$owner" = "$(id -un)" ]; then
        (umask 022 && printf '%s\n' "$slots" >"$SLOT_DIR/slots")
    elif [ "$(cat "$SLOT_DIR/slots")" != "$slots" ]; then
        echo "remote: $owner set this host to $(cat "$SLOT_DIR/slots") slots; that count stays in force" >&2
    fi
    host_slots "$dir"
}

# Records that the checkout uses the image with the given tag, then builds it from the context the
# local side uploaded unless it exists, with every further KEY=value argument as a build argument.
# Recording comes first, so prune-images keeps an image (and its context) from the moment a checkout
# asks for it, not only after its first run. One build at a time on the host, so two runs that need
# the same new image build it once. The build runs in the slice like every run, because installing
# and unpacking packages takes every core it is given like any other work.
action_ensure_image() {
    local dir="$1" id="$2" tag="$3" context="$4" image="$IMAGE_REPO:$3" lock argument
    shift 4
    local -a build_args=()
    for argument in "$@"; do build_args+=(--build-arg "$argument"); done
    printf '%s\n' "$tag" >"$dir/state/$id/image"
    docker image inspect "$image" >/dev/null 2>&1 && return 0
    [ -f "$context/docker/remote.Dockerfile" ] || die "the build context of $image is missing; run the command again"
    shared_dir
    shared_lock_file "$SLOT_DIR/image.lock"
    exec {lock}<"$SLOT_DIR/image.lock"
    flock "$lock"
    if ! docker image inspect "$image" >/dev/null 2>&1; then
        echo "remote: building the build image $image once; this takes a while" >&2
        docker build --cgroup-parent "$SLICE" "${build_args[@]}" -f "$context/docker/remote.Dockerfile" \
            -t "$image" "$context" >&2
    fi
    exec {lock}<&-
}

# Creates the per-user parts on first use: remote directory, home, bare repository, the checkout's
# state directory with its origin. Prints whether the slice setup is current and the slot count.
action_prepare() {
    local dir="$1" id="$2" origin="$3" budget_sha="$4"
    mkdir -p "$dir/bin" "$dir/home" "$dir/checkouts" "$dir/state/$id" "$dir/image"
    [ -d "$dir/repo.git" ] || git init -q --bare "$dir/repo.git"
    printf '%s\n' "$origin" >"$dir/state/$id/origin"
    if setup_current "$dir" "$budget_sha"; then echo "setup=current"; else echo "setup=outdated"; fi
    echo "slots=$(host_slots "$dir")"
}

# Points the checkout's git at the commit the local side just pushed, without touching its files:
# HEAD and index follow the push, the working tree is rsync's business.
action_checkout() {
    local dir="$1" id="$2" checkout="$1/checkouts/$2"
    if [ ! -e "$checkout/.git" ]; then
        mkdir -p "$checkout"
        git -C "$dir/repo.git" worktree prune
        git -C "$dir/repo.git" worktree add -q -f --no-checkout --detach "$checkout" "refs/ember-remote/$id/head"
    fi
    git -C "$checkout" reset -q --mixed "refs/ember-remote/$id/head"
}

# Every file of the current directory's checkout git would see (tracked, or untracked and not
# ignored) that exists, NUL-separated. Index entries whose file is gone are left out.
visible_files() {
    local file
    git ls-files -co --exclude-standard --deduplicate -z |
        while IFS= read -r -d '' file; do
            if [ -f "$file" ]; then printf '%s\0' "$file"; fi
        done
}

# Removes every visible file of the checkout that is not in the NUL-separated list the local side
# uploaded, which is how a file deleted or renamed locally disappears on the host too. Ignored files
# (build directories, node_modules) are never visible, so they stay.
action_clean_tree() {
    local dir="$1" id="$2" list="$1/state/$2/upload.list"
    (cd "$dir/checkouts/$id" &&
        visible_files | LC_ALL=C sort -z | LC_ALL=C comm -z -23 - <(LC_ALL=C sort -z "$list") | xargs -0 -r rm -f --)
}

# One line per visible file of the checkout, its SHA-1 and its path, then `#end`. The marker comes
# only when every line before it did, so the caller can tell a whole manifest from a broken one.
action_manifest() {
    (cd "$1/checkouts/$2" && visible_files | xargs -0 -r sha1sum --)
    echo "#end"
}

# Which of the given directories exist below the base directory, one per line.
action_existing() {
    local base="$1" path
    shift
    for path in "$@"; do
        [ -d "$base/$path" ] && printf '%s\n' "$path"
    done
    return 0
}

# Takes a free slot, waiting while all are held, and leaves its lock open on SLOT_FD. A shared lock on
# the directory itself is held as well, because systemd-tmpfiles skips a locked directory when it ages
# out old files in /tmp. The holder's description goes into a file of its own per user, because the
# shared directory is sticky and one user cannot overwrite another's file.
acquire_slot() {
    local slots="$1" description="$2" slot waited=""
    shared_dir
    exec {SLOT_DIR_FD}<"$SLOT_DIR"
    flock -s "$SLOT_DIR_FD"
    while :; do
        for slot in $(seq 1 "$slots"); do
            shared_lock_file "$SLOT_DIR/slot-$slot.lock"
            exec {SLOT_FD}<"$SLOT_DIR/slot-$slot.lock"
            if flock -n "$SLOT_FD"; then
                printf '%s\t%s\n' "$(date +%s)" "$description" >"$SLOT_DIR/slot-$slot.$(id -un).info"
                return 0
            fi
            exec {SLOT_FD}<&-
        done
        if [ -z "$waited" ]; then
            echo "remote: all $slots slots on this host are taken; waiting for one to free up." >&2
            describe_slots "$slots" | sed 's/^/remote:   /' >&2
            waited=1
        fi
        sleep 5
    done
}

# How many of the host's slots nobody holds right now.
free_slots() {
    local slots="$1" slot fd free=0
    for slot in $(seq 1 "$slots"); do
        if [ -e "$SLOT_DIR/slot-$slot.lock" ]; then
            exec {fd}<"$SLOT_DIR/slot-$slot.lock"
            flock -n "$fd" && free=$((free + 1))
            exec {fd}<&-
        else
            free=$((free + 1))
        fi
    done
    printf '%s' "$free"
}

# The cores a run sizes its test forks and workers for: the share of its own slot plus the shares of
# every slot free when it starts, out of about 90 % of the host, which the slice may use. A run alone
# takes nearly the whole budget; runs that start later find fewer free slots and size themselves
# smaller. The slice's limits hold either way, so this decides how much parallel work a run attempts,
# never how much of the host remote runs may use.
run_cores() {
    local cpus="$1" slots="$2" free="$3" cores
    cores=$((cpus * 9 / 10 * (1 + free) / slots))
    [ "$cores" -ge 1 ] || cores=1
    printf '%s' "$cores"
}

# The test forks a run starts: one per two of its cores, but no more than its share of the host's
# memory holds at about 2 GB per fork (a 1 GB heap, the JVM around it and a test database), so a host
# with little memory per core does not have a run killed by the slice's memory limit halfway through.
run_forks() {
    local cores="$1" memory_kb="$2" slots="$3" free="$4" forks by_memory
    forks=$((cores / 2))
    by_memory=$((memory_kb * 9 / 10 * (1 + free) / slots / (2 * 1024 * 1024)))
    [ "$forks" -le "$by_memory" ] || forks=$by_memory
    [ "$forks" -ge 1 ] || forks=1
    printf '%s' "$forks"
}

# One line per slot: free, or who holds it with what since when.
describe_slots() {
    local slots="$1" slot info started what fd held
    for slot in $(seq 1 "$slots"); do
        held=""
        if [ -e "$SLOT_DIR/slot-$slot.lock" ]; then
            exec {fd}<"$SLOT_DIR/slot-$slot.lock"
            flock -n "$fd" || held=1
            exec {fd}<&-
        fi
        if [ -n "$held" ]; then
            info="$(ls -t "$SLOT_DIR"/slot-"$slot".*.info 2>/dev/null | head -1)"
            if [ -n "$info" ]; then
                IFS=$'\t' read -r started what <"$info"
                printf 'slot %s  %s  running %s min\n' "$slot" "$what" "$((($(date +%s) - started) / 60))"
            else
                printf 'slot %s  held\n' "$slot"
            fi
        else
            printf 'slot %s  free\n' "$slot"
        fi
    done
}

# Removes the build container of a run and every container its tests started, which carry the run's
# label. Tests stop their containers from a JVM shutdown hook, which never runs when the build
# container is killed.
remove_run() {
    local name="$1"
    docker rm -f "$name" >/dev/null 2>&1 || true
    docker ps -aq --filter "label=$RUN_LABEL=$name" | xargs -r docker rm -f >/dev/null 2>&1 || true
}

# Runs one command in the build container of the checkout, inside a slot, and exits with its status.
#
# Without a terminal the local side keeps this session's stdin open for as long as its ssh client
# lives. A watchdog, started before the run even queues for a slot, reads it; when it ends, the
# watchdog stops this script, wherever it is, and removes the run's containers. That is how a local
# caller that is killed (an agent's timed-out tool call) leaves nothing behind, not even a queued run
# that would otherwise take a slot later with nobody waiting for it. With a terminal the hangup of
# the terminal does the same through the trap.
action_run() {
    local dir="$1" id="$2" tag="$3" tty="$4" description="$5"
    shift 5
    local checkout="$dir/checkouts/$id" name socket slots cores forks workers
    name="ember-remote-$(id -un)-$id"
    socket="$(docker_socket)"
    slots="$(host_slots "$dir")"

    local watchdog="" finished="$dir/state/$id/finished"
    rm -f "$finished"
    if [ "$tty" = 1 ]; then
        trap 'remove_run "$name"; exit 129' HUP INT TERM
    else
        local main=$$
        exec 3<&0
        (
            cat <&3 >/dev/null 2>&1
            [ -e "$finished" ] && exit 0
            kill -TERM "$main" 2>/dev/null
            for _ in 1 2 3 4 5 6 7 8 9 10; do
                sleep 1
                remove_run "$name"
                pgrep -f -- "--name $name" >/dev/null || break
            done
        ) >/dev/null 2>&1 &
        watchdog=$!
        exec 3<&-
    fi

    acquire_slot "$slots" "$(id -un)  $description"
    local free
    free="$(free_slots "$slots")"
    cores="$(run_cores "$(nproc)" "$slots" "$free")"
    forks="$(run_forks "$cores" "$(awk '$1 == "MemTotal:" { print $2 }' /proc/meminfo)" "$slots" "$free")"
    workers=$((cores / 2))
    [ "$workers" -le 4 ] || workers=4
    [ "$workers" -ge 1 ] || workers=1
    echo "remote: this run sizes itself for $cores cores ($forks test forks)" >&2
    if docker_rootless && [ -x "$dir/libexec/remote-budget.sh" ]; then
        bash "$dir/libexec/remote-budget.sh" --user >/dev/null 2>&1 || true
    fi

    local -a options=(
        --rm --init --name "$name"
        --network host --shm-size 2g
        --cgroup-parent "$SLICE"
        -v "$socket:/var/run/docker.sock"
        -v "$dir:$dir" -w "$checkout"
        -e "EMBER_REMOTE_HOME=$dir/home"
        -e "EMBER_REMOTE_USER=$(id -un)"
        -e "EMBER_REMOTE_RUN=$name"
        -e "EMBER_E2E_BIND=127.0.0.1:"
        -e "EMBER_CGROUP_PARENT=$SLICE"
        -e "TESTCONTAINERS_HOST_OVERRIDE=localhost"
        -e "ORG_GRADLE_PROJECT_testForks=$forks"
        -e "ORG_GRADLE_PROJECT_coverageBase=refs/ember-remote/$id/origin-main"
        -e "GRADLE_OPTS=-Dorg.gradle.workers.max=$cores"
        -e "E2E_WORKERS=$workers"
    )
    if ! docker_rootless; then
        options+=(--user "$(id -u):$(id -g)" --group-add "$(stat -c %g "$socket")")
    fi
    [ "$tty" = 1 ] && options+=(-it)

    remove_run "$name"
    local status=0 inner='
        stamp="$1" image="$2"; shift 2
        installed="$(sha1sum frontend/package-lock.json) $image"
        if [ ! -d frontend/node_modules ] || [ "$(cat "$stamp" 2>/dev/null)" != "$installed" ]; then
            ./toolchain.sh fe-install-clean || exit $?
            ./toolchain.sh fe-e2e-install || exit $?
            printf "%s\n" "$installed" >"$stamp"
        fi
        exec "$@"
    '
    local -a stamp=("$dir/state/$id/frontend-install" "$tag")
    if [ "$tty" = 1 ]; then
        docker run "${options[@]}" "$IMAGE_REPO:$tag" bash -c "$inner" remote-run "${stamp[@]}" "$@" || status=$?
    else
        docker run "${options[@]}" "$IMAGE_REPO:$tag" bash -c "$inner" remote-run "${stamp[@]}" "$@" </dev/null || status=$?
    fi

    : >"$finished"
    remove_run "$name"
    if [ -n "$watchdog" ]; then
        pkill -P "$watchdog" cat 2>/dev/null || true
        wait "$watchdog" 2>/dev/null || true
    fi
    rm -f "$finished"
    exit "$status"
}

# Slots, the slice's usage against its current limits, and this user's running build containers.
action_status() {
    local dir="$1" slots scope
    slots="$(host_slots "$dir")"
    echo "Slots ($slots on this host, shared by every user)"
    describe_slots "$slots" | sed 's/^/  /'
    scope="$(slice_scope)"
    echo "Slice $SLICE ($([ "$scope" = --user ] && echo "user $(id -un)" || echo system))"
    systemctl "$scope" show "$SLICE" -p MemoryCurrent -p MemoryMax -p CPUQuotaPerSecUSec 2>/dev/null |
        awk -F= '
            $1 == "MemoryCurrent" || $1 == "MemoryMax" {
                v = ($2 ~ /^[0-9]+$/) ? sprintf("%.1f GB", $2 / 1073741824) : $2
                printf "  %-14s %s\n", ($1 == "MemoryCurrent" ? "memory used" : "memory limit"), v
            }
            $1 == "CPUQuotaPerSecUSec" { printf "  %-14s %s per second\n", "cpu limit", $2 }'
    echo "Build containers of $(id -un)"
    docker ps --filter "name=^ember-remote-" --format '  {{.Names}}  {{.RunningFor}}' | grep . || echo "  none"
}

# Every checkout this user has on the host, with the machine and path it belongs to.
action_list() {
    local dir="$1" state
    for state in "$dir"/state/*/; do
        [ -f "$state/origin" ] || continue
        printf '%s\t%s\n' "$(basename "$state")" "$(cat "$state/origin")"
    done
}

# Removes one checkout: its end-to-end stack with volumes, its git worktree, its files and state.
action_remove() {
    local dir="$1" id="$2" checkout="$1/checkouts/$2" image
    image="$IMAGE_REPO:$(cat "$dir/state/$id/image" 2>/dev/null || true)"
    docker image inspect "$image" >/dev/null 2>&1 ||
        image="$(docker images "$IMAGE_REPO" --format '{{.Repository}}:{{.Tag}}' | head -1)"
    local -a options=(--rm -v "$(docker_socket):/var/run/docker.sock" -v "$dir:$dir" -e "EMBER_REMOTE_HOME=$dir/home")
    docker_rootless || options+=(--user 0)
    if [ -d "$checkout" ] && [ -n "$image" ]; then
        docker run "${options[@]}" -w "$checkout" "$image" ./toolchain.sh docker-e2e-down -v >/dev/null 2>&1 || true
    fi
    git -C "$dir/repo.git" worktree remove --force "$checkout" 2>/dev/null || true
    rm -rf "$checkout" 2>/dev/null || true
    if [ -e "$checkout" ] && [ -n "$image" ]; then
        docker run "${options[@]}" "$image" rm -rf "$checkout" >/dev/null 2>&1 || true
    fi
    git -C "$dir/repo.git" worktree prune
    git -C "$dir/repo.git" for-each-ref --format='%(refname)' "refs/ember-remote/$id/" |
        xargs -r -n1 git -C "$dir/repo.git" update-ref -d
    rm -rf "$dir/state/$id"
}

# Removes the build images and build contexts no remaining checkout of this user names, and copies
# of the scripts not uploaded for 30 days. On rootful Docker the images are shared with other users
# whose checkouts this user cannot see, so only the contexts go there. While any image is being
# built it leaves images alone, because the build holds the lock it takes.
action_prune_images() {
    local dir="$1" tag image lock
    find "$dir/bin" -maxdepth 1 -name 'remote-*-*.sh' -mtime +30 -delete 2>/dev/null || true
    shared_dir
    shared_lock_file "$SLOT_DIR/image.lock"
    exec {lock}<"$SLOT_DIR/image.lock"
    if ! flock -n "$lock"; then
        echo "remote: an image is being built on this host; images were left alone" >&2
        return 0
    fi
    local -A wanted=()
    for tag in $(cat "$dir"/state/*/image 2>/dev/null || true); do wanted[$tag]=1; done
    for image in "$dir"/image/*/; do
        [ -d "$image" ] || continue
        tag="$(basename "$image")"
        [ -n "${wanted[$tag]:-}" ] || rm -rf "$image"
    done
    if ! docker_rootless; then
        echo "remote: images are shared with other users on rootful Docker; none were removed" >&2
        return 0
    fi
    for image in $(docker images "$IMAGE_REPO" --format '{{.Tag}}'); do
        [ -n "${wanted[$image]:-}" ] || docker image rm "$IMAGE_REPO:$image" >/dev/null 2>&1 || true
    done
}

main() {
    case "${1:-}" in
        check) shift; action_check "$@" ;;
        install-user) shift; action_install_user "$@" ;;
        install-system) shift; action_install_system "$@" ;;
        set-slots) shift; action_set_slots "$@" ;;
        ensure-image) shift; action_ensure_image "$@" ;;
        prepare) shift; action_prepare "$@" ;;
        checkout) shift; action_checkout "$@" ;;
        clean-tree) shift; action_clean_tree "$@" ;;
        manifest) shift; action_manifest "$@" ;;
        existing) shift; action_existing "$@" ;;
        run) shift; action_run "$@" ;;
        status) shift; action_status "$@" ;;
        list) shift; action_list "$@" ;;
        remove) shift; action_remove "$@" ;;
        prune-images) shift; action_prune_images "$@" ;;
        *) die "unknown host action: ${1:-}" ;;
    esac
}

if [ "${BASH_SOURCE[0]:-$0}" = "$0" ]; then
    main "$@"
    exit $?
fi
