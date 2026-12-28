#!/usr/bin/env bash
#
# Verifies the installer of a release after its checksums were written, against the file they describe
# (release-workflow.md step 5, #793). Run it on the installer built from the commit that will be tagged, and again
# on the file downloaded from the draft release before it is published (step 8).
#
# Usage: scripts/verify-installer.sh <version> [--previous <version>] [--installer <file>]
#        make verify-installer [PREVIOUS=<version>]
#
#   --installer   the installer to check; default build/distributions/mystic-crypt-ui-<version>-installer.jar, with
#                 its .sha256, .sha512 and .asc next to it, and the SBOM mystic-crypt-ui-<version>-sbom.cdx.json with its
#                 .asc (#1110)
#
# The .asc is the maintainer's detached OpenPGP signature of the installer (#1108). It passes when it is good and made
# by the release key's signing subkey (release_key and release_subkey below); a signature by another subkey of the same
# key, such as the plugin signing subkey (#1093), or by the primary key itself fails. scripts/release-signature.py
# checks it with the key fetched from keys.openpgp.org, the way a user checks it.
#   --previous    a published release whose signer certificate the installer's must equal; its application jar is
#                 fetched with scripts/fetch-release-jar.sh
#
# Every check prints "ok <check>: <what it measured>" or "FAILED <check>: <why>". A check that cannot run, because
# what it reads is missing, is FAILED too, never skipped. The script exits non-zero when any check failed. The
# application jar and what the checks write go to build/verify-installer/<version>/. The JDK is $JAVA_HOME, or the
# one .sdkmanrc names, which is what the release is built with.

set -uo pipefail

version="${1:?usage: scripts/verify-installer.sh <version> [--previous <version>] [--installer <file>]}"
shift
previous=""
installer="build/distributions/mystic-crypt-ui-$version-installer.jar"
while [ $# -gt 0 ]; do
  case "$1" in
    --previous) previous="${2:?--previous needs a version}"; shift 2 ;;
    --installer) installer="${2:?--installer needs a file}"; shift 2 ;;
    *) printf 'verify-installer: unknown option %s\n' "$1" >&2; exit 2 ;;
  esac
done

case "$installer" in /*) ;; *) installer="$PWD/$installer" ;; esac
root="$(git rev-parse --show-toplevel)" || { printf 'verify-installer: not inside the repository\n' >&2; exit 2; }
cd "$root" || exit 2
scripts="$root/scripts"
out="$root/build/verify-installer/$version"
app="$out/mystic-crypt-ui-$version-app.jar"
if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_HOME="$HOME/.sdkman/candidates/java/$(sed -n 's/^java=//p' .sdkmanrc)"
fi
bin="$JAVA_HOME/bin"

failed=0
ok() { printf 'ok %s: %s\n' "$1" "$2"; }
fail() { printf 'FAILED %s: %s\n' "$1" "$2"; failed=$((failed + 1)); }

if [ ! -f "$installer" ]; then
  printf 'verify-installer: no installer at %s\n' "$installer" >&2
  exit 1
fi
rm -rf "$out" && mkdir -p "$out" || { printf 'verify-installer: cannot write %s\n' "$out" >&2; exit 1; }

if unzip -tq "$installer" > "$out/archive.txt" 2>&1; then ok archive "$(tail -1 "$out/archive.txt")"
else fail archive "$(tail -1 "$out/archive.txt")"; fi

dir="$(dirname "$installer")"; name="$(basename "$installer")"
for sum in sha256 sha512; do
  if [ ! -f "$dir/$name.$sum" ]; then fail "$sum" "no $name.$sum next to the installer"
  elif (cd "$dir" && "${sum}sum" -c "$name.$sum") > "$out/$sum.txt" 2>&1; then ok "$sum" "$(cat "$out/$sum.txt")"
  else fail "$sum" "$(head -1 "$out/$sum.txt")"; fi
done

# the release key that docs/decisions/release-key-openpgp-2026-10-29.md names, with the fingerprint lethenon's
# docs/launch/release-key.md publishes
release_key="5B2FA6B11E298BC09287F423D8C403518C49CA75"
# its signing subkey, the one the signing commands of release-workflow.md step 5 name; a new release subkey changes it
release_subkey="6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D"
if [ ! -f "$dir/$name.asc" ]; then fail openpgp "no $name.asc next to the installer"
elif python3 -I "$scripts/release-signature.py" verify "$installer" "$dir/$name.asc" "$release_key" \
  --subkey "$release_subkey" > "$out/openpgp.txt" 2>&1
then ok openpgp "$(tail -1 "$out/openpgp.txt")"
else fail openpgp "$(tail -1 "$out/openpgp.txt")"; fi

# IzPack records the absolute path of every packed file, and with it the account that built the installer (#920)
if python3 -I "$scripts/installer-build-path.py" check "$installer" > "$out/build-path.txt" 2>&1
then ok "build path" "$(tail -1 "$out/build-path.txt")"
else fail "build path" "$(tail -1 "$out/build-path.txt")"; fi

if python3 -I "$scripts/installer-pack.py" application-jar "$installer" "$app" "$version" > "$out/application-jar.txt" 2>&1
then ok "application jar" "$(stat -c %s "$app") bytes, Implementation-Version $version"
else fail "application jar" "$(tail -1 "$out/application-jar.txt")"; rm -f "$app"; fi

# a release is never a SNAPSHOT: the version names what was packed and signed (#1093)
case "$version" in
  *-SNAPSHOT) fail "release version" "$version is a SNAPSHOT, no release" ;;
  *) ok "release version" "$version" ;;
esac

needs_app() { [ -f "$app" ] || { fail "$1" "not run, there is no application jar"; return 1; }; }

if needs_app signature; then
  "$bin/jarsigner" -J-Duser.language=en -verify "$app" > "$out/jarsigner.txt" 2>&1
  if grep -qx 'jar verified.' "$out/jarsigner.txt"; then
    ok signature "$(grep -m1 -oE 'X\.509, [^]]+' <("$bin/jarsigner" -J-Duser.language=en -verify -verbose -certs "$app" 2>/dev/null) || echo 'jar verified')"
  else fail signature "$(grep -m1 -E '^jar ' "$out/jarsigner.txt" || tail -1 "$out/jarsigner.txt")"; fi
fi

certificate() { unzip -p "$1" 'META-INF/*.RSA' 'META-INF/*.EC' 'META-INF/*.DSA' 2>/dev/null | "$bin/keytool" -printcert 2>/dev/null | sed -n 's/^.*SHA256: //p' | head -1; }
if [ -n "$previous" ] && needs_app "signer"; then
  if "$scripts/fetch-release-jar.sh" "$previous" > "$out/previous.txt" 2>&1; then
    mine="$(certificate "$app")"
    theirs="$(certificate "${MYSTIC_CRYPT_UI_RELEASE_JARS:-$HOME/.cache/mystic-crypt-ui/release-jars}/$previous/mystic-crypt-ui-$previous-app.jar")"
    if [ -n "$mine" ] && [ "$mine" = "$theirs" ]; then ok signer "the certificate of $previous, SHA256 $mine"
    else fail signer "certificate SHA256 '${mine:-none}', $previous has '${theirs:-none}'"; fi
  else fail signer "the application jar of $previous cannot be fetched: $(tail -1 "$out/previous.txt")"; fi
fi

if needs_app "class major"; then
  majors="$(python3 -I -c '
import collections, sys, zipfile
z = zipfile.ZipFile(sys.argv[1]); c = collections.Counter()
for n in z.namelist():
    if n.startswith("io/github/astrapi69/mystic/crypt/") and n.endswith(".class"): c[z.read(n)[7]] += 1
print(" ".join(f"{major}:{count}" for major, count in sorted(c.items())))' "$app")"
  expected="$("$bin/java" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java.class.version = \([0-9]*\).*/\1/p')"
  case "$majors" in
    "$expected":*) [ "${majors#* }" = "$majors" ] && ok "class major" "$majors, the JDK's $expected" || fail "class major" "$majors, more than one" ;;
    *) fail "class major" "${majors:-no class}, the JDK's is $expected" ;;
  esac
fi

# the development source set of the plugin trust (a build with -Dmystic.crypt.ui.development) never ships (#1093)
if needs_app "development code"; then
  if python3 -I "$scripts/installer-pack.py" development-code "$app" > "$out/development-code.txt" 2>&1
  then ok "development code" "$(tail -1 "$out/development-code.txt")"
  else fail "development code" "$(tail -1 "$out/development-code.txt")"; fi
fi

if needs_app mystic-crypt; then
  lib="$(sed -n 's/^mystic-crypt-version *= *"\(.*\)"/\1/p' gradle/libs.versions.toml)"
  url="https://repo1.maven.org/maven2/io/github/astrapi69/mystic-crypt/$lib/mystic-crypt-$lib.jar"
  if [ -n "$lib" ] && curl -fsSL --retry 3 -o "$out/mystic-crypt-$lib.jar" "$url" && curl -fsSL --retry 3 -o "$out/mystic-crypt-$lib.jar.sha1" "$url.sha1" \
    && [ "$(cut -c1-40 "$out/mystic-crypt-$lib.jar.sha1")" = "$(sha1sum "$out/mystic-crypt-$lib.jar" | cut -c1-40)" ]; then
    # module-info.class is left out of the all-dependencies jar on purpose (#771)
    verdict="$(python3 -I -c '
import sys, zipfile
lib, app = zipfile.ZipFile(sys.argv[1]), zipfile.ZipFile(sys.argv[2]); names = set(app.namelist())
classes = [n for n in lib.namelist() if n.endswith(".class") and n != "module-info.class"]
missing = [n for n in classes if n not in names]; differ = [n for n in classes if n in names and lib.read(n) != app.read(n)]
print(f"{len(classes) - len(missing) - len(differ)} of {len(classes)} classes byte-equal, missing {missing[:3]}, different {differ[:3]}")
sys.exit(1 if missing or differ else 0)' "$out/mystic-crypt-$lib.jar" "$app")"
    if [ $? -eq 0 ]; then ok mystic-crypt "$lib from Maven Central, $verdict"; else fail mystic-crypt "$lib from Maven Central, $verdict"; fi
  else fail mystic-crypt "mystic-crypt ${lib:-of unknown version} cannot be fetched from Maven Central with a matching sha1"; fi
fi

# the menu designer is development tooling, built but not shipped (architecture.md)
makefile_plugins="$(sed -n 's/^plugins: //p' Makefile | tr ' ' '\n' | sed -n 's/^plugin-\(.*\)$/\1-plugin/p' | grep -vx 'menu-designer-plugin' | sort)"
install_plugins="$(grep -oE 'plugins/[a-z-]+-plugin/build/plugin-dist/[a-z-]+-plugin-[0-9.]+\.zip"' src/main/izpack/install.xml | sed -E 's#plugins/([a-z-]+)/.*#\1#' | sort)"
if packed="$(python3 -I "$scripts/installer-pack.py" plugins "$installer" 2> "$out/plugins.txt" | sort)"; then
  if [ "$install_plugins" = "$makefile_plugins" ] && [ "$packed" = "$install_plugins" ]; then
    ok plugins "$(printf '%s\n' "$packed" | wc -l) in the pack, the ones install.xml and the Makefile name"
  else fail plugins "pack [$(echo $packed)], install.xml [$(echo $install_plugins)], Makefile [$(echo $makefile_plugins)]"; fi
else fail plugins "$(tail -1 "$out/plugins.txt")"; fi

# Every plugin zip the installer lays down comes with a detached signature by the plugin signing subkey of the release
# key (#1093), made 2026-12-23, expiring 2028-12-22, published on keys.openpgp.org with the release key. Its fingerprint
# is pinned here for the release steps (scripts/plugin-zip-signatures.py reads it from here) and in the application,
# beside the certificate it embeds (PluginTrust); a new plugin subkey changes both and that certificate together.
# Each signature is checked against the certificate the application jar embeds, since that is what the installed
# application judges the zips by: a certificate that is missing, or that does not carry the subkey that signed, fails
# here and not on the user's machine. make check-plugin-zip-signatures checked them against keys.openpgp.org before the
# installer was packed.
plugin_subkey="1FE473B1B777570A73CA8C3722E9BA0CD1F35C4D"
embedded_certificate="plugin-trust/release-key.asc"
if ! needs_app "plugin signatures"; then :
elif ! python3 -I -c 'import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as jar:
    certificate = jar.read(sys.argv[2])
with open(sys.argv[3], "wb") as out:
    out.write(certificate)' "$app" "$embedded_certificate" "$out/embedded-certificate.asc" 2> "$out/embedded-certificate.txt"; then
  fail "plugin signatures" "the application jar embeds no $embedded_certificate, so the plugin zips cannot be checked the way the application checks them"
elif pairs="$(python3 -I "$scripts/installer-pack.py" plugin-signatures "$installer" "$out/plugin-signatures" 2> "$out/plugin-signatures.txt")"; then
  bad=""; count=0
  while IFS= read -r signature; do
    count=$((count + 1))
    python3 -I "$scripts/release-signature.py" verify "${signature%.asc}" "$signature" "$release_key" \
      --key-file "$out/embedded-certificate.asc" --subkey "$plugin_subkey" > "$out/plugin-signature.txt" 2>&1 \
      || bad="$bad $(basename "${signature%.asc}"): $(tail -1 "$out/plugin-signature.txt");"
  done <<< "$pairs"
  if [ -z "$bad" ]; then ok "plugin signatures" "$count plugin zips, each signed by the plugin signing subkey, checked against the certificate the application embeds"
  else fail "plugin signatures" "$bad"; fi
else fail "plugin signatures" "$(tail -1 "$out/plugin-signatures.txt")"; fi

# The SBOM of the release (#1110) lies beside the installer, signed by the same key, and names exactly the modules the
# application jar is packed from, the jars of the plugin zips in the installer and those plugins, no more and no fewer
check_sbom() {
  local zip
  local -a plugin_arguments=()
  python3 -I "$scripts/installer-pack.py" plugin-zips "$installer" "$out/plugin-zips" > "$out/plugin-zips.txt" 2> "$out/sbom.txt" || return 1
  while IFS= read -r zip; do plugin_arguments+=(--plugin "$zip"); done < "$out/plugin-zips.txt"
  python3 -I "$scripts/sbom.py" check "$sbom" --version "$version" --application-jar "$app" "${plugin_arguments[@]}" > "$out/sbom-check.txt" 2>> "$out/sbom.txt"
}
sbom="$dir/mystic-crypt-ui-$version-sbom.cdx.json"
if [ ! -f "$sbom" ]; then fail sbom "no $(basename "$sbom") next to the installer"
elif needs_app sbom; then
  if check_sbom; then ok sbom "$(sed -e 's/^ok [^ ]*: //' "$out/sbom-check.txt")"
  else fail sbom "$(tr '\n' ' ' < "$out/sbom.txt")"; fi
fi
if [ ! -f "$sbom" ]; then fail "sbom openpgp" "no $(basename "$sbom") next to the installer"
elif [ ! -f "$sbom.asc" ]; then fail "sbom openpgp" "no $(basename "$sbom").asc next to the SBOM"
elif python3 -I "$scripts/release-signature.py" verify "$sbom" "$sbom.asc" "$release_key" \
  --subkey "$release_subkey" > "$out/sbom-openpgp.txt" 2>&1
then ok "sbom openpgp" "$(tail -1 "$out/sbom-openpgp.txt")"
else fail "sbom openpgp" "$(tail -1 "$out/sbom-openpgp.txt")"; fi

if needs_app "jar tests"; then
  JAVA_HOME="$JAVA_HOME" ./gradlew test --rerun --tests '*.RuntimeDependenciesTest' --tests '*.SharedLibraryFilesTest' \
    -PapplicationJarUnderTest="$app" > "$out/jar-tests.txt" 2>&1
  gradle=$?
  verdict="$(python3 -I -c '
import glob, sys, xml.etree.ElementTree as ET
parts = []; bad = False
for name in ("RuntimeDependenciesTest", "SharedLibraryFilesTest"):
    files = glob.glob(f"build/test-results/test/TEST-*.{name}.xml")
    if not files: parts.append(f"{name}: no result"); bad = True; continue
    r = ET.parse(files[0]).getroot(); t, f, e, s = (int(r.get(k)) for k in ("tests", "failures", "errors", "skipped"))
    parts.append(f"{name} {t} tests, {f} failures, {e} errors, {s} skipped"); bad |= t == 0 or f + e + s > 0
print("; ".join(parts)); sys.exit(1 if bad else 0)')"
  if [ $? -eq 0 ] && [ $gradle -eq 0 ]; then ok "jar tests" "$verdict"; else fail "jar tests" "gradle exit $gradle; $verdict"; fi
fi

if needs_app start; then
  if timeout 120 "$bin/java" -Djava.awt.headless=true -jar "$app" --cli --version > "$out/start.txt" 2>&1
  then ok start "--cli --version exit 0"; else fail start "--cli --version exit $?, $(tail -1 "$out/start.txt")"; fi
fi

if [ "$failed" -gt 0 ]; then
  printf 'verify-installer: %s failed for %s\n' "$failed" "$installer" >&2
  exit 1
fi
printf 'verify-installer: every check passed for %s\n' "$installer"
