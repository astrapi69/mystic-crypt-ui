#!/usr/bin/env python3
"""Fails when a plugin changed since a published release and its version did not go up (#1614).

  check-plugin-versions.py compare <installer> <release> <plugin zip>...
      <installer> is the published installer of <release>, for example 8.20; the plugin zips are the built ones of
      every plugin the application ships, as scripts/shipped-plugin-zips.py lists them. Two zips of one plugin.id are
      compared by their entries, name and content, and not by the bytes of the archive, so a time or another
      compression is no change. Prints a line per plugin and one that says how many were compared
  check-plugin-versions.py release-before <version>
      reads the tags of the published releases from standard input, one a line, and prints the highest release below
      <version>, a -SNAPSHOT at its end left out: the release a user of <version> updates from. A hotfix is so compared
      with the release it patches and not with a newer one

"compare" fails when a zip holds something else than the published one and its version is not higher, when a version
went down, when a zip cannot be read, and when no plugin at all could be compared, so that a check that compared
nothing never reads green. A plugin the release did not ship is listed as new and passes. Whether a change is a major, a
minor or a patch step is not its business: docs/plugin-development.md, "The version of a plugin", says how to choose.

Run it with python3 -I.
"""
import importlib.util
import io
import re
import sys
import zipfile
from pathlib import Path

_spec = importlib.util.spec_from_file_location("installer_pack", Path(__file__).resolve().parent / "installer-pack.py")
installer_pack = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(installer_pack)

PLUGIN_VERSION = re.compile(r"(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)", re.ASCII)
RELEASE_VERSION = re.compile(r"\d+(\.\d+)+", re.ASCII)
TAG_PREFIX = "RELEASE-"
NAMED_AT_MOST = 5


class PluginZip:
    """What a plugin zip says it is and what it holds"""

    def __init__(self, content, what):
        try:
            with zipfile.ZipFile(io.BytesIO(content)) as archive:
                self.entries = {name: archive.read(name) for name in archive.namelist()}
        except (zipfile.BadZipFile, OSError) as error:
            sys.exit(f"{what} cannot be read as a zip archive: {error}")
        self.plugin = self._declared("plugin.id", what)
        self.version = self._declared("plugin.version", what)
        if not PLUGIN_VERSION.fullmatch(self.version):
            sys.exit(f"{what} has the version {self.version}, not MAJOR.MINOR.PATCH")

    def _declared(self, key, what):
        properties = self.entries.get("plugin.properties", b"").decode("utf-8", "replace")
        values = [line.partition("=")[2].strip() for line in properties.splitlines()
                  if line.partition("=")[0].strip() == key]
        if len(values) != 1:
            sys.exit(f"{what} declares {len(values)} {key} in its plugin.properties")
        return values[0]

    def order(self):
        return tuple(int(part) for part in self.version.split("."))


def changed_entries(built, published):
    """The names of the entries only one of the two zips holds, or that differ in content"""
    return sorted(name for name in built.entries.keys() | published.entries.keys()
                  if built.entries.get(name) != published.entries.get(name))


def named(names):
    more = len(names) - NAMED_AT_MOST
    return ", ".join(names[:NAMED_AT_MOST]) + (f" and {more} more" if more > 0 else "")


def judged(built, published, release):
    """The line about a plugin both sides hold, and whether it is in order"""
    changed = changed_entries(built, published)
    if not changed:
        return f"{built.plugin} {built.version}: as in {release}", True
    if built.order() > published.order():
        return f"{built.plugin} {published.version} -> {built.version}: {len(changed)} entries changed", True
    return (f"{built.plugin} {built.version}: CHANGED since {release}, which shipped {published.version}, so its version "
            f"has to be higher; changed: {named(changed)}"), False


def compare(installer, release, paths):
    published = {plugin: PluginZip(content, f"the zip of {plugin} in {installer}")
                 for plugin, content in installer_pack.plugin_zips_of(installer).items()}
    built = {}
    for path in paths:
        try:
            plugin = PluginZip(Path(path).read_bytes(), path)
        except OSError as error:
            sys.exit(f"{path} cannot be read: {error}")
        if plugin.plugin in built:
            sys.exit(f"two of the built zips name the plugin.id {plugin.plugin}, the second is {path}")
        built[plugin.plugin] = plugin
    compared = sorted(built.keys() & published.keys())
    refused = 0
    for plugin in sorted(built):
        if plugin not in published:
            print(f"{plugin} {built[plugin].version}: new, {release} did not ship it")
            continue
        line, in_order = judged(built[plugin], published[plugin], release)
        print(line)
        refused += not in_order
    for plugin in sorted(published.keys() - built.keys()):
        print(f"{plugin}: no longer shipped, {release} shipped {published[plugin].version}")
    print(f"{len(compared)} plugins compared with {release}, {refused} of them changed without a higher version")
    if not compared:
        sys.exit(f"no built plugin is one {release} shipped, so nothing was compared")
    if refused:
        sys.exit("a changed plugin needs a higher version: plugin.version in its plugin.properties "
                 "(docs/plugin-development.md, 'The version of a plugin')")


def order_of_release(version):
    """The numbers of a release version, without zeros at the end, since 8.20 and 8.20.0 are one release"""
    numbers = [int(part) for part in version.split(".")]
    while numbers and numbers[-1] == 0:
        numbers.pop()
    return numbers


def release_before(version, tags):
    built = version.removesuffix("-SNAPSHOT")
    if not RELEASE_VERSION.fullmatch(built):
        sys.exit(f"'{version}' is no version of a release")
    releases = [tag.removeprefix(TAG_PREFIX) for tag in tags if tag.startswith(TAG_PREFIX)]
    below = [release for release in releases
             if RELEASE_VERSION.fullmatch(release) and order_of_release(release) < order_of_release(built)]
    if not below:
        sys.exit(f"none of the {len(tags)} tags read is a release below {built}")
    print(max(below, key=order_of_release))


def main(arguments):
    if len(arguments) >= 4 and arguments[0] == "compare":
        compare(arguments[1], arguments[2], arguments[3:])
    elif len(arguments) == 2 and arguments[0] == "release-before":
        release_before(arguments[1], sys.stdin.read().split())
    else:
        sys.exit("usage: check-plugin-versions.py compare <installer> <release> <plugin zip>... "
                 "| release-before <version> < <tags of the published releases>")


if __name__ == "__main__":
    main(sys.argv[1:])
