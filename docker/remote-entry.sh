#!/usr/bin/env bash
# Entry point of the remote build container: enters the project's nix shell environment that the
# image captured at build time, points HOME and the Gradle home at the caller's persistent remote
# home (Gradle and npm caches live there), and runs the given command.
#
# Gradle's daemon registry stays inside the container. Every container of one user shares the Gradle
# home and, on rootless Docker, one network namespace, so a shared registry would let one run hand its
# build to an idle daemon of another run, which dies with that other container.
set -euo pipefail

source /opt/ember/shell.env

export HOME="${EMBER_REMOTE_HOME:?EMBER_REMOTE_HOME must name the persistent home directory}"
export GRADLE_USER_HOME="$HOME/.gradle"
export GRADLE_OPTS="${GRADLE_OPTS:-} -Dorg.gradle.daemon.registry.base=/tmp/gradle-daemons"
export USER="${EMBER_REMOTE_USER:-ember}"
export LANG="${LANG:-C.UTF-8}"
export SSL_CERT_FILE="${SSL_CERT_FILE:-/opt/ember/tools/etc/ssl/certs/ca-bundle.crt}"
mkdir -p "$HOME"

exec "$@"
