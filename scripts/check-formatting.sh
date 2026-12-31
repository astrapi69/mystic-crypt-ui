#!/usr/bin/env bash
#
# Refuses a commit whose files Spotless would format (#592). The pre-commit hook runs it; CI checks
# the same with spotlessCheck in the build, which is where a forgotten spotlessApply used to surface,
# a gate run or a CI run later.
#
# Only what Spotless covers counts, and only when the commit stages it:
#   src/**/*.java, plugin-api/src/**/*.java, certificate-wizard/src/**/*.java
#                                            spotlessJavaCheck, in the host's build, whose projects these are (#1092)
#   *.gradle, *.md, .gitignore at the top    spotlessMiscCheck, in the host's build
#   plugins/<name>/src/**/*.java             spotlessJavaCheck, in that plugin's build
# Every plugin build is a Gradle build of its own that checks its Java sources with the host's formatter and
# license header (#666), so each build a commit touches costs one Gradle run, and a commit that touches nothing
# of the above costs none. In the host's build, with a daemon running, a check takes under a second (measured
# 0.5 to 0.9 s on 2026-10-17; 5.3 s without one). Through a slot script each run waits for the slot first and
# runs without a daemon.
#
# Spotless checks the files as they are in the working tree, so a file staged in one form and edited
# further is checked in its edited form.
#
# Gradle runs only inside the build slot (#1116): see run_gradle below.
#
#   scripts/check-formatting.sh            GRADLEW overrides the Gradle wrapper, for the test
set -euo pipefail

root="$(git rev-parse --show-toplevel)"
gradlew="${GRADLEW:-$root/gradlew}"

java=false
misc=false
plugins=()
while IFS= read -r -d '' path; do
  case "$path" in
    src/*.java | plugin-api/src/*.java | certificate-wizard/src/*.java) java=true ;;
    plugins/*/src/*.java)
      plugin="${path#plugins/}"
      plugin="plugins/${plugin%%/*}"
      # only the src directory of the plugin build itself, not one further down (plugins/<name>/docs/src)
      case "$path" in "$plugin"/src/*) plugins+=("$plugin") ;; esac
      ;;
    */*) ;;
    *.gradle | *.md | .gitignore) misc=true ;;
  esac
done < <(git -C "$root" diff --cached --name-only --diff-filter=ACMR -z)

tasks=()
[ "$java" = true ] && tasks+=(spotlessJavaCheck)
[ "$misc" = true ] && tasks+=(spotlessMiscCheck)
[ "${#tasks[@]}" -gt 0 ] || [ "${#plugins[@]}" -gt 0 ] || exit 0

# Gradle only inside the build slot, as the Makefile asks of every target that starts it: inside a slot or
# on a CI runner the check runs Gradle itself, with GRADLE_SLOT_RUNNER it queues through that slot script
# (<runner> <tree> <log file> <gradle arguments...>), and otherwise it refuses before Gradle starts.
#
#   run_gradle <build> <gradle arguments...>     <build> below the root, empty for the host's
run_gradle()
{
  local build=$1
  shift
  if [ "${GITHUB_ACTIONS:-}" = true ] || [ -n "${GRADLE_SLOT:-}" ]; then
    "$gradlew" -p "$root${build:+/$build}" "$@" 2>&1
    return
  fi
  # the slot script starts Gradle in the tree it is given, which stays the root: a plugin build is named to Gradle
  [ -z "$build" ] || set -- -p "$build" "$@"
  # log is not local: the EXIT trap runs when this subshell ends, after the function returned, and must still see it
  local status
  if ! log="$(mktemp "${TMPDIR:-/tmp}/check-formatting.XXXXXX" 2>/dev/null)"; then
    echo "==> the formatting check could not create its temporary file in ${TMPDIR:-/tmp}" >&2
    return 2
  fi
  # run_gradle runs in a subshell of its own, so the trap removes the file when that ends; a signal ends it
  # through exit, which runs the EXIT trap as well
  trap 'rm -f "$log"' EXIT
  trap 'exit 129' HUP
  trap 'exit 130' INT
  trap 'exit 143' TERM
  echo "==> the formatting check is waiting for the build slot ($GRADLE_SLOT_RUNNER)" >&2
  "$GRADLE_SLOT_RUNNER" "$root" "$log" "$@" >&2
  status=$?
  cat "$log"
  return "$status"
}

if [ "${GITHUB_ACTIONS:-}" != true ] && [ -z "${GRADLE_SLOT:-}" ] && [ -z "${GRADLE_SLOT_RUNNER:-}" ]; then
  {
    echo "==> commit refused: the formatting check starts Gradle, and Gradle runs only inside the build slot"
    echo "    (GRADLE_SLOT and GRADLE_SLOT_RUNNER are empty)"
    echo "    through the slot:           GRADLE_SLOT_RUNNER=<the slot script> git commit ..."
    echo "    deliberately without slot:  GRADLE_SLOT=none git commit ..."
  } >&2
  exit 1
fi

# One Gradle run in one build. Gradle ends a failed build with 1, which here is a file Spotless would format: the
# build is remembered and the check goes on, so that one refused commit names every build that needs formatting.
# Anything else is a check that did not run, and says nothing about formatting: it ends the check at once.
#
#   check_build <build> <tasks...>               <build> below the root, empty for the host's
unformatted=()
check_build()
{
  local build=$1 status=0 output
  shift
  output="$(run_gradle "$build" "$@" -q --console=plain)" || status=$?
  [ "$status" -ne 0 ] || return 0
  {
    [ -z "$build" ] || echo "==> in the build $build, which the paths that follow are relative to:"
    printf '%s\n' "$output"
    echo
  } >&2
  if [ "$status" -ne 1 ]; then
    echo "==> commit refused: the formatting check could not run (exit $status), see the lines above" >&2
    exit 1
  fi
  unformatted+=("${build:-.}")
}

if [ "${#tasks[@]}" -gt 0 ]; then
  check_build "" "${tasks[@]}"
fi
if [ "${#plugins[@]}" -gt 0 ]; then
  # the list on a descriptor of its own: Gradle inherits standard input and could read the list away
  while IFS= read -r plugin <&3; do
    check_build "$plugin" spotlessJavaCheck
  done 3< <(printf '%s\n' "${plugins[@]}" | LC_ALL=C sort -u)
fi

[ "${#unformatted[@]}" -gt 0 ] || exit 0
{
  echo "==> commit refused: Spotless would format the files named above (#592)"
  for build in "${unformatted[@]}"; do
    if [ "$build" = . ]; then
      echo "    format them:      ./gradlew spotlessApply     (or make spotless-java / make spotless-misc)"
    else
      echo "    format them:      ./gradlew -p $build spotlessApply"
    fi
  done
  echo "    then stage them again with git add, and commit again"
} >&2
exit 1
