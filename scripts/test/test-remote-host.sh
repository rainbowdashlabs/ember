#!/usr/bin/env bash
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/helpers.sh"

set +e
source "$SCRIPTS/remote-host.sh"
set +e +u

scratch=$(mktemp -d)
TEST_SCRATCH_DIRS+=("$scratch")

expect_equal "a run alone takes the whole budget of a 32-core host" "28" "$(run_cores 32 3 2)"
expect_equal "with one other slot free a run takes two shares" "18" "$(run_cores 32 3 1)"
expect_equal "with no other slot free a run takes its own share" "9" "$(run_cores 32 3 0)"
expect_equal "a small host still gives a run one core" "1" "$(run_cores 4 3 0)"

gb=$((1024 * 1024))
expect_equal "with plenty of memory forks follow the cores" "14" "$(run_forks 28 $((125 * gb)) 3 2)"
expect_equal "with little memory per core forks follow the memory" "7" "$(run_forks 28 $((16 * gb)) 3 2)"
expect_equal "a run always gets one fork" "1" "$(run_forks 1 $((1 * gb)) 3 0)"

SLOT_DIR="$scratch/slots"
mkdir -p "$SLOT_DIR"
: >"$SLOT_DIR/slot-1.lock"
: >"$SLOT_DIR/slot-2.lock"
expect_equal "missing and unheld slot files count as free" "3" "$(free_slots 3)"
exec {held}<"$SLOT_DIR/slot-2.lock"
flock -n "$held"
expect_equal "a slot held through another descriptor counts as taken" "2" "$(free_slots 3)"
exec {held}<&-
expect_equal "a released slot counts as free again" "3" "$(free_slots 3)"

finish
