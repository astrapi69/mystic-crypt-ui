#!/usr/bin/env bash
# make measure-vault-limits (#1394): builds the measurement through Gradle, inside the build slot, then starts it with java
# in the foreground, on the terminal of whoever started it: the password is read from that terminal, and without one the
# tool refuses (a pipe such as `| tee` takes the terminal away).
#
# The Gradle step respects the slot as every Gradle target of the Makefile does (the guard of scripts/gradle_slot_guard_test.py):
#   - GRADLE_SLOT set (the slot script runs make, or make without-slot) or GITHUB_ACTIONS=true: gradlew runs here;
#   - else GRADLE_SLOT_RUNNER set: the build goes through the slot runner, which queues for a slot and writes its output
#     to build/vault-limits/gradle.log; java then runs here, outside the slot, with the terminal;
#   - else it refuses and starts nothing.
# Do not start it through `gradle-slot.sh --make`: that runs the whole of make with its output in a log file, and the
# tool would have no terminal.
#
# The vault and the key file arrive as the environment variables VAULT and KEYFILE and are never put into a command line
# that a shell parses again, and nothing here prints them. XMX (for example 4g) gives the JVM -Xmx.
# Exit codes: the tool's (0 measured, 1 refused, 2 failed, 3 not started, 4 out of memory), 3 here when nothing is started,
# 5 when the Gradle step fails. GNU make reports 2 for every failed recipe, so this script prints the code itself.
# VAULT_LIMITS_TREE names another tree to build in: for the tests of this script only.
set -euo pipefail

main_class=io.github.astrapi69.mystic.crypt.vault.limits.VaultLimitsMain
tree=${VAULT_LIMITS_TREE:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}
vault=${VAULT:-}
key_file=${KEYFILE:-}
heap=${XMX:-}

if [ -z "$vault" ]; then
	echo "usage: make measure-vault-limits VAULT=<vault file> [KEYFILE=<key file>] [XMX=<heap, for example 4g>]" >&2
	exit 3
fi

cd "$tree"
# The JVM flags are the launchers' (#1009): the one file that names them, sourced here the way start.sh and mystic-crypt do,
# so that a second copy cannot drift. Without them XStream makes JDK 25 print four warnings on every run. Without the
# file nothing is started, as with any other input this script needs and does not have.
launcher_options=$tree/src/main/resources/doc/find-java.sh
if [ ! -r "$launcher_options" ]; then
	echo "measure-vault-limits: the launchers' find-java.sh is missing in the tree, so the JVM flags are unknown; nothing is started." >&2
	exit 3
fi
# shellcheck source=../src/main/resources/doc/find-java.sh
. "$launcher_options"
log=build/vault-limits/gradle.log
if [ -n "${GRADLE_SLOT:-}" ] || [ "${GITHUB_ACTIONS:-}" = true ]; then
	./gradlew vaultLimitsClasspath -q --console=plain || { echo "measure-vault-limits: the Gradle step failed" >&2; exit 5; }
elif [ -n "${GRADLE_SLOT_RUNNER:-}" ]; then
	mkdir -p build/vault-limits
	if ! "$GRADLE_SLOT_RUNNER" "$tree" "$tree/$log" vaultLimitsClasspath -q --console=plain; then
		echo "measure-vault-limits: the Gradle step failed; the end of its log:" >&2
		tail -n 40 "$log" >&2 || true
		exit 5
	fi
else
	echo "measure-vault-limits starts Gradle and is not running inside the build slot: GRADLE_SLOT and GRADLE_SLOT_RUNNER are empty." >&2
	echo "Set GRADLE_SLOT_RUNNER to the slot script, or deliberately without a slot: make without-slot TARGET=measure-vault-limits VAULT=<file>" >&2
	exit 3
fi

class_path=$(cat build/vault-limits/classpath.txt)
java_command=java
if [ -n "${JAVA_HOME:-}" ]; then
	java_command=$JAVA_HOME/bin/java
fi
options=("${JVM_FLAGS[@]}")
if [ -n "$heap" ]; then
	options+=("-Xmx$heap")
fi
arguments=("$vault")
if [ -n "$key_file" ]; then
	arguments+=("$key_file")
fi

code=0
"$java_command" ${options[@]+"${options[@]}"} -cp "$class_path" "$main_class" "${arguments[@]}" || code=$?
if [ "$code" -ne 0 ]; then
	echo "measure-vault-limits: exit code $code (0 measured, 1 refused by the mapper, 2 failed, 3 not started, 4 out of memory; make shows 2 for every failure)" >&2
fi
exit "$code"
