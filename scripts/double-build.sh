#!/usr/bin/env bash
# Builds what mystic-crypt-ui ships twice from one commit and compares it by SHA-256, the second build
# in another language, time zone and directory (the method of check-reproducible.sh, RL-094, adapted to
# an application: the host jars, the jar of the plugin API, every plugin zip, the signed jar and the installer), each step as
# make izpack-installer runs it: createAllDependendiesJar -PcreateIzPackInstaller=true, then checksumInstaller.
#
# Usage: double-build.sh <repository> <commit> <java home> <keystore> <alias> [archives|installer]
# archives: the host jars, the jar of the plugin API and the plugin zips only, no izpack (a release version signs the
# host jars in this mode too)
# Exit code 0: every artifact of build 1 is in build 2 and identical; 1: an artifact differs, only one build has
# it, or none was compared; 2: a build failed, or a locale is missing. The installer mode ends with 1 as long as the
# signed jars and the installer differ between two builds (#920).
# The keystore is a throwaway one; its two passwords come from MYSTIC_CRYPT_STORE_PASSWORD and
# MYSTIC_CRYPT_KEY_PASSWORD in the environment, as scripts/with-signing-passwords.sh hands them over, and
# never on a command line (AG-036).
#
# Nothing of the machine's own Gradle configuration may reach the measurement (#1000): the throwaway
# keystore's three properties go to EVERY Gradle call as -P, which beats a gradle.properties, and each build
# gets a Gradle user home of its own, so no property of ~/.gradle (which names the release keystore) is read.
# The dependencies come from the existing cache, read-only (GRADLE_RO_DEP_CACHE, by default the caches of
# the Gradle user home the script was started with), and the wrapper distribution is linked.
#
# GRADLE_SLOT_RUNNER: optional path of a wrapper run as <wrapper> <tree> <log file> <gradle arguments...>, such as
# a build-slot script that waits until a shared machine has a build slot free; unset runs ./gradlew directly.
# GRADLE_SLOT is what a build slot sets to its slot number for what it runs, never a path: set, the double build is
# inside a slot already and runs ./gradlew directly, as the pre-commit hook does, instead of asking for a second one.
# DOUBLE_BUILD_INIT: optional init script for the measurement.
set -uo pipefail
repo=$1; commit=$2; java=$3; keystore=$4; alias=$5; mode=${6:-installer}
scripts=$(cd "$(dirname "$0")" && pwd) || exit 2
# offline in the archives mode: everything it needs is in the Gradle cache, and Central throttles.
# DOUBLE_BUILD_ONLINE: set, the archives mode may download, for a machine that starts without that cache (a CI runner).
offline=(); [ "$mode" = archives ] && [ -z "${DOUBLE_BUILD_ONLINE:-}" ] && offline=(--offline)
init=(); [ -n "${DOUBLE_BUILD_INIT:-}" ] && init=(-I "$DOUBLE_BUILD_INIT")
sign=("-Prelease.mystic-crypt.store.file=$keystore" -Prelease.mystic-crypt.store.type=PKCS12
	"-Prelease.mystic-crypt.key.alias=$alias")
outer_home=${GRADLE_USER_HOME:-$HOME/.gradle}
ro_cache=${GRADLE_RO_DEP_CACHE:-$outer_home/caches}
work=$(mktemp -d "${TMPDIR:-/tmp}/double-build.XXXXXX")
for l in de_DE.UTF-8 en_US.UTF-8; do
	locale -a | grep -qiE "^${l/UTF-8/utf8}$" || { echo "locale $l is missing" >&2; exit 2; }
done

# one Gradle call of build $n in $dir, its output appended to the build's log
gradle_call()
{
	local common=(--no-build-cache "${offline[@]}" "${init[@]}" -q "${sign[@]}")
	if [ -n "${GRADLE_SLOT_RUNNER:-}" ] && [ -z "${GRADLE_SLOT:-}" ]; then
		"$GRADLE_SLOT_RUNNER" "$dir" "$work/step$n.log" "${common[@]}" "$@"
		local status=$?
		cat "$work/step$n.log" >> "$work/build$n.log"
		return $status
	fi
	./gradlew --no-daemon "${common[@]}" "$@" >> "$work/build$n.log" 2>&1
}

build()
{
	local n=$1 lang=$2 tz=$3
	local dir="$work/tree$n"
	local home="$work/gradle-home$n"
	git -C "$repo" worktree add -q --detach "$dir" "$commit" || exit 2
	mkdir -p "$home" && ln -s "$outer_home/wrapper" "$home/wrapper" || exit 2
	echo "build $n in $dir ($lang, $tz, Gradle user home $home)"
	: > "$work/build$n.log"
	(cd "$dir" && export JAVA_HOME="$java" LANG="$lang" LC_ALL="$lang" TZ="$tz" GRADLE_USER_HOME="$home" \
		GRADLE_RO_DEP_CACHE="$ro_cache" &&
		gradle_call publishToMavenLocal -x test &&
		for plugin in plugins/*/; do
			gradle_call -p "$plugin" pluginZip -x test || exit 1
		done &&
		if [ "$mode" = archives ]; then
			gradle_call jar withAllDependendiesJar
		else
			"$scripts/stand-in-signatures.sh" "$dir" >> "$work/build$n.log" 2>&1 &&
			gradle_call createAllDependendiesJar -PcreateIzPackInstaller=true &&
			gradle_call checksumInstaller
		fi) \
		|| { echo "build $n failed:" >&2; tail -30 "$work/build$n.log" >&2; exit 2; }
	mkdir -p "$work/a$n"
	cp "$dir"/build/libs/mystic-crypt-ui-*[0-9T].jar "$dir"/build/libs/mystic-crypt-ui-*-all.jar \
		"$dir"/plugin-api/build/libs/mystic-crypt-ui-plugin-api-*[0-9T].jar "$work/a$n/"
	if [ "$mode" != archives ]; then
		for signed in "$dir"/build/signed/*.jar; do cp "$signed" "$work/a$n/signed-$(basename "$signed")"; done
		cp "$dir"/build/distributions/*-installer.jar "$work/a$n/"
	fi
	cp "$dir"/plugins/*/build/plugin-dist/*.zip "$work/a$n/"
	(cd "$work/a$n" && sha256sum -- * | sort -k2 > "$work/sha$n.txt")
}

build 1 de_DE.UTF-8 Europe/Berlin
build 2 en_US.UTF-8 Pacific/Auckland
echo "artifacts: $(wc -l < "$work/sha1.txt")"
join -j 2 "$work/sha1.txt" "$work/sha2.txt" | awk '{printf "%-58s %s %s %s\n", $1, substr($2,1,16), substr($3,1,16), ($2==$3 ? "identical" : "DIFFERENT")}'
join -j 2 "$work/sha1.txt" "$work/sha2.txt" | awk '$2 != $3 {print $1}' | while read -r file; do
	python3 -I - "$work/a1/$file" "$work/a2/$file" <<'PY'
import sys, zipfile
a, b = zipfile.ZipFile(sys.argv[1]), zipfile.ZipFile(sys.argv[2])
na, nb = [i.filename for i in a.infolist()], [i.filename for i in b.infolist()]
print(f"  {sys.argv[1].rsplit('/',1)[1]}: {len(na)} and {len(nb)} entries, same names in the same order: {na == nb}")
times = sum(1 for x, y in zip(a.infolist(), b.infolist()) if x.date_time != y.date_time)
print(f"    entries whose time differs: {times}; first times: {a.infolist()[0].date_time} / {b.infolist()[0].date_time}")
differing = [n for n in na if n in nb and a.read(n) != b.read(n)]
print(f"    entries whose content differs: {len(differing)}: {differing[:12]}")
PY
done
join -j 2 -v 1 "$work/sha1.txt" "$work/sha2.txt" | awk '{print "only in build 1: " $1}'
join -j 2 -v 2 "$work/sha1.txt" "$work/sha2.txt" | awk '{print "only in build 2: " $1}'
echo "work directory: $work"
compared=$(join -j 2 "$work/sha1.txt" "$work/sha2.txt" | wc -l)
different=$(join -j 2 "$work/sha1.txt" "$work/sha2.txt" | awk '$2 != $3' | wc -l)
alone=$(join -j 2 -v 1 -v 2 "$work/sha1.txt" "$work/sha2.txt" | wc -l)
if [ "$compared" -eq 0 ] && [ "$alone" -eq 0 ]; then
	echo "no artifact was compared"
	exit 1
fi
if [ "$different" -gt 0 ] || [ "$alone" -gt 0 ]; then
	echo "$different of $compared artifacts differ, $alone in one build only"
	exit 1
fi
echo "$compared artifacts, all identical"
