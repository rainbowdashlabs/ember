#!/usr/bin/env bash
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/helpers.sh"

set +e
source "$SCRIPTS/remote.sh"
set +e +u

scratch=$(mktemp -d)
TEST_SCRATCH_DIRS+=("$scratch")

hash() { printf '%s' "$1" | sha1sum | cut -c1-40; }
line() { printf '%s  %s\n' "$(hash "$1")" "$2"; }

expect_equal "a hyphenated command stays as it is" "be-verify" "$(normalise_command be-verify)"
expect_equal "a command in group form is joined" "be-verify" "$(normalise_command be verify)"
expect_equal "a group name alone is kept" "fe" "$(normalise_command fe)"
expect_equal "a command that is no group keeps its arguments apart" "verify" "$(normalise_command verify be)"

expect_pass "a backend test command may run remotely" allowed be-test1
expect_pass "a frontend build may run remotely" allowed fe-build
expect_pass "an end-to-end group may run remotely" allowed fe-e2e-group
expect_pass "the end-to-end stack may be driven remotely" allowed docker-e2e-down
expect_pass "the combined verification may run remotely" allowed verify
expect_fail "the dev server is refused" "interactive" allowed fe-dev
expect_fail "the development stack is refused" "fixed names" allowed docker-app-restart
expect_fail "a release is refused" "git state" allowed release-fix
expect_fail "a remote command is refused" "remote command" allowed remote-status
expect_fail "an unknown command is refused" "not a build" allowed ci-version
expect_fail "pruning every end-to-end stack of the host is refused" "other checkouts" allowed docker-e2e-prune

CONFIG_FILE="$scratch/remote.env"
printf 'EMBER_REMOTE_HOST=from-file\nEMBER_REMOTE_DIR=/srv/remote\n' >"$CONFIG_FILE"
start_connection() { :; }
remote_home() { printf '/home/builder'; }
expect_equal "the host comes from the file" "from-file" \
    "$(unset EMBER_REMOTE_HOST EMBER_REMOTE_DIR; load_config; printf %s "$EMBER_REMOTE_HOST")"
expect_equal "the environment wins over the file" "from-env /srv/remote" \
    "$(unset EMBER_REMOTE_DIR; EMBER_REMOTE_HOST=from-env; load_config; printf '%s %s' "$EMBER_REMOTE_HOST" "$EMBER_REMOTE_DIR")"
printf 'EMBER_REMOTE_HOST=$(touch %s/executed)\n' "$scratch" >"$CONFIG_FILE"
(unset EMBER_REMOTE_HOST EMBER_REMOTE_DIR; load_config) >/dev/null 2>&1
expect_equal "the file is read, never executed" "no" "$([ -e "$scratch/executed" ] && echo yes || echo no)"
printf 'EMBER_REMOTE_HOST=only-host\n' >"$CONFIG_FILE"
expect_equal "without a directory the default below the host user's home is used" "/home/builder/ember-remote" \
    "$(unset EMBER_REMOTE_HOST EMBER_REMOTE_DIR; load_config; printf %s "$EMBER_REMOTE_DIR")"
rm -f "$CONFIG_FILE"
expect_fail "without a host there is one line saying how to set one up" "remote-setup <ssh host>" \
    env -u EMBER_REMOTE_HOST bash -c "source '$SCRIPTS/remote.sh'; CONFIG_FILE='$CONFIG_FILE'; load_config"

repo="$scratch/repo"
git init -q "$repo"
mkdir -p "$repo/config" "$repo/src/config" "$repo/build" "$repo/frontend"
printf 'config/\n!src/config/\nbuild/\n' >"$repo/.gitignore"
printf 'kept\n' >"$repo/src/config/settings.json"
printf 'ignored\n' >"$repo/config/local.yml"
printf 'output\n' >"$repo/build/out.txt"
printf 'tracked\n' >"$repo/deleted.txt"
printf 'new\n' >"$repo/untracked.txt"
git -C "$repo" add .gitignore src/config/settings.json deleted.txt
rm "$repo/deleted.txt"
ROOT="$repo"
expect_equal "git decides what is sent: negated rules count, ignored and deleted files do not" \
    "$(printf '.gitignore\nsrc/config/settings.json\nuntracked.txt')" \
    "$(visible_files | tr '\0' '\n' | sort)"
expect_pass "a deleted tracked file does not break the manifest" local_manifest
expect_equal "the lock is in the checkout's git directory whatever the working directory" \
    "$repo/.git/ember-remote.lock" "$(cd "$scratch" && lock_path)"
EMBER_REMOTE_DIR=/remote
rsync_host() { :; }
uploaded="$scratch/uploaded-repo"
local_manifest >"$uploaded"
host_answer=fail
host_action() {
    case "$1" in
        existing) return 0 ;;
        manifest)
            case "$host_answer" in
                fail) printf 'deadbeef  partial\n'; return 255 ;;
                unmarked) printf '%s  src/config/settings.json\n' "$(hash other)" ;;
                empty) printf '#end\n' ;;
            esac ;;
    esac
}
files_before="$(visible_files | tr '\0' '\n' | sort)"
for host_answer in fail unmarked empty; do
    sync_back id "$uploaded" >/dev/null 2>&1 || true
    expect_equal "a host manifest that is $host_answer removes nothing here" "$files_before" \
        "$(visible_files | tr '\0' '\n' | sort)"
done
host_answer=fail
expect_equal "a host manifest that did not arrive fails the sync back" "1" \
    "$(sync_back id "$uploaded" >/dev/null 2>&1; echo $?)"

versions="$scratch/versions"
mkdir -p "$versions/.github/workflows" "$versions/frontend" "$versions/docker"
printf 'name: Verify\n\nenv:\n  JAVA_VERSION: 25\n  NODE_VERSION: "24"\n  TYPST_VERSION: 0.15.1\n' \
    >"$versions/.github/workflows/verify.yml"
printf '{\n  "packages": {\n    "node_modules/@playwright/test": {\n      "version": "1.64.1"\n    },\n    "node_modules/playwright": {\n      "version": "1.64.1",\n      "dev": true\n    }\n  }\n}\n' \
    >"$versions/frontend/package-lock.json"
printf 'FROM scratch\n' >"$versions/docker/remote.Dockerfile"
printf '#!/bin/sh\n' >"$versions/docker/remote-entry.sh"
ROOT="$versions"
expect_equal "the image versions come from the workflow and the lock file, quotes stripped" \
    "$(printf 'NODE_VERSION=24\nTYPST_VERSION=0.15.1\nPLAYWRIGHT_VERSION=1.64.1')" "$(image_versions)"
tag_before="$(image_tag)"
sed -i 's/0.15.1/0.16.0/' "$versions/.github/workflows/verify.yml"
expect_equal "a new Typst version gives a new image tag" "different" \
    "$([ "$(image_tag)" != "$tag_before" ] && echo different || echo same)"
sed -i '/TYPST_VERSION/d' "$versions/.github/workflows/verify.yml"
expect_fail "a version missing from the workflow is refused" "TYPST_VERSION is missing" image_versions
printf '{\n  "packages": {}\n}\n' >"$versions/frontend/package-lock.json"
printf '  TYPST_VERSION: 0.15.1\n' >>"$versions/.github/workflows/verify.yml"
expect_fail "a lock file without Playwright is refused" "Playwright version is missing" image_versions
ROOT="$repo"

scripts_copy="$scratch/scripts"
mkdir -p "$scripts_copy"
printf 'host one\n' >"$scripts_copy/remote-host.sh"
printf 'budget one\n' >"$scripts_copy/remote-budget.sh"
named_copies="$(
    HOST_SCRIPT="$scripts_copy/remote-host.sh" BUDGET_SCRIPT="$scripts_copy/remote-budget.sh"
    EMBER_REMOTE_DIR=/remote
    snapshot_scripts
    before="$(host_copy "$HOST_SCRIPT") $(host_copy "$BUDGET_SCRIPT")"
    printf 'host two\n' >"$scripts_copy/remote-host.sh"
    printf 'budget two\n' >"$scripts_copy/remote-budget.sh"
    [ "$(host_copy "$HOST_SCRIPT") $(host_copy "$BUDGET_SCRIPT")" = "$before" ] && echo stable || echo moved
)"
expect_equal "scripts edited during a run keep the names their upload had" "stable" "$named_copies"

removed="$scratch/removed"
pruned="$(
    source "$SCRIPTS/remote.sh"
    set +e +u
    EMBER_REMOTE_DIR=/remote
    load_config() { :; }
    upload_scripts() { :; }
    hostname() { printf 'laptop'; }
    ssh_host() {
        case "$1" in
            *"'list'"*) printf 'one\tlaptop\t/gone/one\ntwo\tlaptop\t/gone/two\nthree\tother\t/gone/three\nfour\tlaptop\t%s\n' "$scratch" ;;
            *"'remove'"*) cat >/dev/null; printf '%s\n' "${1##* }" | tr -d "'" >>"$removed" ;;
        esac
    }
    cmd_prune >/dev/null 2>&1
    cat "$removed"
)"
expect_equal "prune removes every copy of this machine whose checkout is gone, and only those" \
    "$(printf 'one\ntwo')" "$pruned"

expect_equal "the checkout id is stable" "$(checkout_id)" "$(checkout_id)"
expect_equal "the checkout id starts with the directory name" "repo-" "$(checkout_id | cut -c1-5)"

expect_equal "a plain argument survives the remote shell" "a b" "$(sh -c "printf %s $(quote 'a b')")"
expect_equal "a single quote survives the remote shell" "it's" "$(sh -c "printf %s $(quote "it's")")"
expect_equal "a pattern is not expanded by the remote shell" '*Test*' "$(cd "$scratch" && touch aTestb && sh -c "printf %s $(quote '*Test*')")"
expect_equal "several arguments keep their boundaries" "[a b][c]" \
    "$(sh -c "printf '[%s]' $(quote_all 'a b' c)")"

{
    line one same.txt
    line one formatted.java
    line one edited.java
    line one removed.json
    line one removed-edited.json
} >"$scratch/uploaded"
{
    line one same.txt
    line one formatted.java
    line two edited.java
    line one removed.json
    line two removed-edited.json
    line one local-new.ts
} >"$scratch/current"
{
    line one same.txt
    line three formatted.java
    line three edited.java
    line one generated.ts
    line one local-new.ts
} >"$scratch/remote"
classified="$(classify_changes "$scratch/uploaded" "$scratch/current" "$scratch/remote" | sort)"
expect_equal "only the files the run changed are named, each with what happens to it" \
    "$(printf 'copy\tformatted.java\ncopy\tgenerated.ts\ndelete\tremoved.json\nskip\tedited.java\nskip\tremoved-edited.json')" \
    "$classified"

{
    line one same-new.ts
    line one gone-everywhere.ts
} >"$scratch/uploaded"
{
    line two same-new.ts
    line two arrived-here.ts
} >"$scratch/current"
{
    line two same-new.ts
    line two arrived-here.ts
} >"$scratch/remote"
expect_equal "files that already match here, or are gone on both sides, need nothing" "" \
    "$(classify_changes "$scratch/uploaded" "$scratch/current" "$scratch/remote")"

{ line one 'a b  c.txt'; } >"$scratch/uploaded"
{ line one 'a b  c.txt'; } >"$scratch/current"
{ line two 'a b  c.txt'; } >"$scratch/remote"
expect_equal "a path with spaces keeps them" "$(printf 'copy\ta b  c.txt')" \
    "$(classify_changes "$scratch/uploaded" "$scratch/current" "$scratch/remote")"

finish
