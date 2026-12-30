#!/usr/bin/env bash
# Runs a command in a delegated cgroup v2 scope of the current user, as the Linux worker sandbox requires.
# No root, no installation: systemd creates the scope and removes it when the command ends.
#
# Usage: bash run-in-delegated-scope.sh <command> [arguments...]
set -euo pipefail

if [ "${MINOS_BENCH_SCOPE:-}" != "entered" ]; then
  export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/run/user/$(id -u)}"
  export MINOS_BENCH_SCOPE=entered
  exec systemd-run --user --scope --quiet -p Delegate=yes bash "$0" "$@"
fi

scope="/sys/fs/cgroup$(sed -n 's/^0:://p' /proc/self/cgroup)"
# A cgroup that has processes cannot delegate its controllers: this shell moves to a leaf first.
mkdir "$scope/shell"
echo $$ > "$scope/shell/cgroup.procs"
echo '+memory +pids +cpu' > "$scope/cgroup.subtree_control"
export MINOS_SANDBOX_CGROUP_ROOT="$scope"
exec "$@"
