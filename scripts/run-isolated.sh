#!/usr/bin/env bash
#
# Starts the development build with the internal plugins built from this checkout, in a profile of its
# own (#498).
#
# The application finds its configuration directory - and the user's plugins directory under it - through
# the user.home system property. Pointed at a profile of its own, the development build reads and writes
# nothing under the installed release's ~/.config/mystic-crypt-ui.
#
# A release takes the internal plugins from the folder plugins of its installation (#1612). The development
# build is not installed, so its zips are copied into the folder shipped-plugins of the profile, and the
# property mystic.crypt.ui.shipped.plugins.dir names that folder. The profile's plugins directory holds
# only what somebody installed there.
#
# Usage: scripts/run-isolated.sh <isolated-home> [java options...]
set -euo pipefail

ISOLATED_HOME="${1:?usage: scripts/run-isolated.sh <isolated-home> [java options...]}"
shift

say() { printf '%s\n' "$*"; }
die() { printf 'run-isolated: %s\n' "$*" >&2; exit 1; }

# resolved without creating anything: the checks below come before the first write, or a refused
# profile inside the release's directory would already have been created there
isolated="$(realpath -m "$ISOLATED_HOME")"
real_home="$(realpath -m "$HOME")"

# fail closed: a profile that is the real home, or contains it, isolates nothing; one inside the
# release's configuration directory would share it
[ "$isolated" != "/" ] || die "'/' is not a profile"
case "$real_home/" in
  "$isolated"/*) die "'$isolated' is or contains the real home '$real_home' - that isolates nothing" ;;
esac
case "$isolated/" in
  "$real_home/.config/mystic-crypt-ui/"*) die "'$isolated' lies inside the installed release's configuration directory" ;;
esac

mkdir -p "$isolated"
# a checkout that was never built has no build/libs at all, and find failing there must end in the
# message below rather than in set -e's silent exit (#909)
jar="$(find build/libs -maxdepth 1 -name '*-all.jar' -print -quit 2>/dev/null || true)"
[ -n "$jar" ] || die "no *-all.jar in build/libs - 'make run' builds it first"

plugins="$isolated/shipped-plugins"
mkdir -p "$plugins" "$isolated/.config/mystic-crypt-ui"
# this folder is written by this script alone and holds the zips of the last start: one of an earlier
# version of a plugin must not stay beside the new one
find "$plugins" -mindepth 1 -maxdepth 1 \( -name '*-plugin-*.zip' -o -name '*-plugin-*.zip.asc' \) -exec rm -f {} +
count=0
for zip in plugins/*/build/plugin-dist/*.zip; do
  [ -f "$zip" ] || continue
  cp "$zip" "$plugins/"
  count=$((count + 1))
done
[ "$count" -gt 0 ] || die "no plugin zips under plugins/*/build/plugin-dist - 'make run' builds them first"
# before #1612 the zips went into the profile's plugins directory, signed with the key of that start, which
# nothing trusts any more: left there, each would be refused and named at the next start
own_plugins="$isolated/.config/mystic-crypt-ui/plugins"
if [ -d "$own_plugins" ]; then
  for plugin in plugins/*-plugin; do
    find "$own_plugins" -mindepth 1 -maxdepth 1 -name "$(basename "$plugin")-[0-9]*" -exec rm -rf {} +
  done
fi

say "==> $count plugins into $plugins"
# the plugin zips are signed with a key made for this run, which the development build trusts in this
# profile and nowhere else (#1093). The key is made by a class of the development source set, which
# the jar of a release version does not contain: a jar without it is no development build
java_command="${JAVA_HOME:+$JAVA_HOME/bin/}java"
"$java_command" -cp "$jar" io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner \
  "$isolated/.config/mystic-crypt-ui" "$plugins"/*-plugin-*.zip \
  || die "the plugin zips could not be signed - $jar holds no development class if its version is no SNAPSHOT: 'make run' starts development builds only"

say "==> starting $jar with user.home=$isolated"
exec "$java_command" -Duser.home="$isolated" -Dmystic.crypt.ui.shipped.plugins.dir="$plugins" --sun-misc-unsafe-memory-access=allow \
  "$@" -jar "$jar"
