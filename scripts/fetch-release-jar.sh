#!/usr/bin/env bash
#
# Fetches the application jar of a published release, so a test can open a vault this build writes
# with the release a user may still be running (#402).
#
# "The release" means the file users downloaded, not a rebuild from the tag: the installer is taken
# from GitHub Releases, its sha256 is checked against the checksum file published next to it, and
# the application jar is extracted from the installer's pack. A jar built from the tag would prove
# what the tag compiles to today, with today's dependency cache - not what is installed.
#
# The installer packs its files as zlib streams one after another in
# resources/packs/pack-executables; the application jar is the stream that is a zip holding
# StartMysticCryptApplication, and its manifest has to name the version asked for. scripts/installer-pack.py
# reads it, the same that scripts/verify-installer.sh uses (#793).
#
# The result is cached per version under $MYSTIC_CRYPT_UI_RELEASE_JARS (default
# ~/.cache/mystic-crypt-ui/release-jars), which is also where CI's cache step points. The installer is
# kept there too, beside the jar, as downloaded and checked: the release smoke installs the very file
# users downloaded (#1004). A cached jar and installer are used as they are: a published release does
# not change, and the checksum was checked when they were written. A jar cached before the installer
# was kept gets its installer on the next call and is itself left as it is.
#
# Usage: scripts/fetch-release-jar.sh <version>        e.g. 8.5.1
#        scripts/fetch-release-jar.sh <version> --with-signature
#        scripts/fetch-release-jar.sh <version> --without-published-checksum
# Exits non-zero with the reason when anything cannot be done - no network, a checksum that does not
# match, an installer without the jar. Whether that fails a build is the caller's decision.
#
# --with-signature also keeps the installer's detached signature, the .asc published beside it since
# 8.18, and fails when the release publishes none. It is kept as published and not checked here:
# checking it is what the test does that asks for it (#1427).
#
# --without-published-checksum is for the releases before 8.2, which publish no checksum file (7.x,
# 8.1.1). Nothing can be checked then: the installer's sha256 is printed, so that whoever uses the
# jar can record it, and the jar is cached apart, under $MYSTIC_CRYPT_UI_RELEASE_JARS_UNVERIFIED
# (default ~/.cache/mystic-crypt-ui/release-jars-unverified), never next to the checked ones (#624).

set -euo pipefail

version="${1:?usage: scripts/fetch-release-jar.sh <version> [--with-signature|--without-published-checksum], e.g. 8.5.1}"
unverified=false
with_signature=false
case "${2:-}" in
  "") ;;
  --with-signature) with_signature=true ;;
  --without-published-checksum) unverified=true ;;
  *) printf 'fetch-release-jar: unknown option %s\n' "$2" >&2; exit 2 ;;
esac
if [ "$unverified" = true ]; then
  cache_root="${MYSTIC_CRYPT_UI_RELEASE_JARS_UNVERIFIED:-$HOME/.cache/mystic-crypt-ui/release-jars-unverified}"
else
  cache_root="${MYSTIC_CRYPT_UI_RELEASE_JARS:-$HOME/.cache/mystic-crypt-ui/release-jars}"
fi
target_dir="$cache_root/$version"
target="$target_dir/mystic-crypt-ui-$version-app.jar"
installer_name="mystic-crypt-ui-$version-installer.jar"
kept_installer="$target_dir/$installer_name"
kept_signature="$kept_installer.asc"
base_url="https://github.com/astrapi69/mystic-crypt-ui/releases/download/RELEASE-$version"

say() { printf '==> %s\n' "$*"; }
die() { printf 'fetch-release-jar: %s\n' "$*" >&2; exit 1; }

fetch_signature() {
  say "downloading $installer_name.asc from RELEASE-$version"
  curl -fsSL --retry 3 -o "$work/$installer_name.asc" "$base_url/$installer_name.asc" \
    || die "could not download $base_url/$installer_name.asc (no network, or the release publishes no signature)"
  cp "$work/$installer_name.asc" "$kept_signature.partial"
  mv "$kept_signature.partial" "$kept_signature"
  say "cached: $kept_signature"
}

signature_is_missing() {
  [ "$with_signature" = true ] && [ ! -f "$kept_signature" ]
}

jar_and_installer_are_cached() {
  [ -f "$target" ] && [ -f "$kept_installer" ]
}

if jar_and_installer_are_cached && ! signature_is_missing; then
  say "release jar and installer $version already cached: $target_dir"
  exit 0
fi

command -v curl >/dev/null 2>&1 || die "curl is not installed"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

if jar_and_installer_are_cached; then
  fetch_signature
  exit 0
fi

command -v python3 >/dev/null 2>&1 || die "python3 is not installed, it extracts the jar from the installer pack"
command -v sha256sum >/dev/null 2>&1 || die "sha256sum is not installed"

say "downloading $installer_name from RELEASE-$version"
curl -fsSL --retry 3 -o "$work/$installer_name" "$base_url/$installer_name" \
  || die "could not download $base_url/$installer_name (no network, or no such release)"
if [ "$unverified" = true ]; then
  say "RELEASE-$version publishes no checksum, nothing is checked; the installer's sha256:"
  (cd "$work" && sha256sum "$installer_name")
else
  curl -fsSL --retry 3 -o "$work/$installer_name.sha256" "$base_url/$installer_name.sha256" \
    || die "could not download the published checksum $base_url/$installer_name.sha256"
  (cd "$work" && sha256sum -c "$installer_name.sha256") \
    || die "the installer does not match the checksum published with RELEASE-$version - not using it"
fi

mkdir -p "$target_dir"
if [ ! -f "$target" ]; then
  python3 -I "${BASH_SOURCE[0]%/*}/installer-pack.py" application-jar "$work/$installer_name" "$target.partial" "$version"
  mv "$target.partial" "$target"
fi
cp "$work/$installer_name" "$kept_installer.partial"
mv "$kept_installer.partial" "$kept_installer"
say "cached: $target and $kept_installer"
if signature_is_missing; then
  fetch_signature
fi
