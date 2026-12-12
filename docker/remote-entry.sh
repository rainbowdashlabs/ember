#!/usr/bin/env bash
# Entry point of the remote build container: points HOME and the Gradle home at the caller's
# persistent remote home (the Gradle, npm and Playwright caches live there) and runs the given
# command.
#
# Gradle's daemon registry stays inside the container. Every container of one user shares the Gradle
# home and, on rootless Docker, one network namespace, so a shared registry would let one run hand its
# build to an idle daemon of another run, which dies with that other container.
set -euo pipefail

export HOME="${EMBER_REMOTE_HOME:?EMBER_REMOTE_HOME must name the persistent home directory}"
export GRADLE_USER_HOME="$HOME/.gradle"
export GRADLE_OPTS="${GRADLE_OPTS:-} -Dorg.gradle.daemon.registry.base=/tmp/gradle-daemons"
export USER="${EMBER_REMOTE_USER:-ember}"
export LANG="${LANG:-C.UTF-8}"
mkdir -p "$HOME"

exec "$@"
