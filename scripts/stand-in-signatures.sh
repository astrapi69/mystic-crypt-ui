#!/usr/bin/env bash
# Writes a file that is no signature beside every plugin zip of a tree, as <zip>.asc, so that an installer can be
# built where nobody signs: install.xml packs a <zip>.asc for each plugin zip (#1093) and IzPack stops without them.
# For an installer that is looked at or compared and never released: make izpack-installer signs nothing of it,
# check-plugin-zip-signatures and verify-installer refuse it, and an installed application loads no plugin from it.
#
# Usage: stand-in-signatures.sh <tree>
# A .asc that is there already is never replaced: the script stops and names it.
set -euo pipefail
tree="${1:?usage: stand-in-signatures.sh <tree>}"
shopt -s nullglob
zips=("$tree"/plugins/*/build/plugin-dist/*.zip)
if [ "${#zips[@]}" -eq 0 ]; then
	echo "no plugin zip under $tree/plugins, build them first" >&2
	exit 1
fi
for zip in "${zips[@]}"; do
	if [ -e "$zip.asc" ]; then
		echo "$zip.asc is there already, it is not replaced" >&2
		exit 1
	fi
done
for zip in "${zips[@]}"; do
	echo "This is no signature. The installer was built to be looked at, not to be released." > "$zip.asc"
done
echo "${#zips[@]} plugin zips have a file in the place of their signature"
