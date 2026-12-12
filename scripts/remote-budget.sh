#!/usr/bin/env bash
# Keeps the resource slice of `./toolchain.sh remote` within 90 % of the build host minus whatever
# runs outside it, so at least 10 % of the host's CPU and memory stay free however many remote runs
# are active. A systemd timer runs it every ten seconds; `remote-setup` installs it, in the user's own
# systemd manager for rootless Docker and in the system manager for rootful Docker.
#
# Memory outside the slice is the host's used memory (total minus available) minus the slice's own
# non-cache memory. CPU outside the slice is the host's busy time since the previous call minus the
# slice's CPU time in the same interval. Another user's slice counts as outside, so the rule holds
# across users too. Neither limit goes below a floor that still lets a run start; when the host's own
# workload leaves less than that, the runs are squeezed, never the host.
#
# Usage: remote-budget.sh --user | --system
set -euo pipefail

SLICE=ember-remote.slice
MIN_MEMORY=$((1024 * 1024 * 1024))

scope="${1:---user}"
cgroup="$(systemctl "$scope" show -p ControlGroup --value "$SLICE" 2>/dev/null || true)"
path="/sys/fs/cgroup${cgroup}"

total=$(awk '$1 == "MemTotal:" { printf "%.0f\n", $2 * 1024 }' /proc/meminfo)
available=$(awk '$1 == "MemAvailable:" { printf "%.0f\n", $2 * 1024 }' /proc/meminfo)
slice_memory=0
if [ -n "$cgroup" ] && [ -r "$path/memory.current" ]; then
    slice_memory=$(($(cat "$path/memory.current") - $(awk '$1 == "file" { print $2 }' "$path/memory.stat")))
fi
outside=$((total - available - slice_memory))
[ "$outside" -ge 0 ] || outside=0
memory=$((total * 9 / 10 - outside))
[ "$memory" -ge "$MIN_MEMORY" ] || memory=$MIN_MEMORY

cpus=$(nproc)
now=$(date +%s%N)
busy=$(awk -v hz="$(getconf CLK_TCK)" \
    '$1 == "cpu" { printf "%.0f\n", ($2 + $3 + $4 + $7 + $8 + $9) * 1000000 / hz }' /proc/stat)
slice_cpu=0
if [ -n "$cgroup" ] && [ -r "$path/cpu.stat" ]; then
    slice_cpu=$(awk '$1 == "usage_usec" { print $2 }' "$path/cpu.stat")
fi
state="${XDG_RUNTIME_DIR:-/run}/ember-remote-budget.state"
quota=$((cpus * 90))
if [ -r "$state" ]; then
    read -r previous_now previous_busy previous_slice <"$state" || true
    if [ -n "${previous_now:-}" ] && [ "$now" -gt "$previous_now" ] && [ "$slice_cpu" -ge "${previous_slice:-0}" ]; then
        quota=$(awk -v cpus="$cpus" -v interval="$(((now - previous_now) / 1000))" \
            -v busy="$((busy - previous_busy))" -v slice="$((slice_cpu - previous_slice))" \
            'BEGIN { outside = (busy - slice) / interval; if (outside < 0) outside = 0
                     q = int((cpus * 0.9 - outside) * 100); if (q < 100) q = 100; print q }')
    fi
fi
printf '%s %s %s\n' "$now" "$busy" "$slice_cpu" >"$state"

systemctl "$scope" set-property --runtime "$SLICE" \
    "MemoryMax=$memory" "MemoryHigh=$((memory / 100 * 95))" "CPUQuota=${quota}%"
