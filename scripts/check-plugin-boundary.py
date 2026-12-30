#!/usr/bin/env python3
"""Fails when a plugin uses a class of the host outside the plugin API that the list does not name (#1092).

  check-plugin-boundary.py <host jar> <plugins directory>
      <host jar> is build/libs/mystic-crypt-ui-<version>.jar, the classes of the application without its libraries, and
      <plugins directory> holds a directory per plugin, each with the one zip its build left in build/plugin-dist, and
      the list host-classes.txt

The plugin API is every class under io.github.astrapi69.mystic.crypt.plugin.api. What a plugin uses is what jdeps finds
in the classes of its zip and in the jars it brings under lib/. The mystic-crypt library has packages under the same
name as the application, so a class counts as one of the host only when the host jar holds it.

A line of the list is a plugin and a class it still uses, without the common io.github.astrapi69.mystic.crypt; a nested
class counts as its outer one. The list says exactly what is used: a use it does not name is refused, and so is a line
whose use is gone, so it gets shorter and is empty once every plugin builds against the API alone. "<plugin> * # reason"
exempts a plugin, and without a reason it is refused.

A copy of a host class in a plugin zip is refused as well. Not seen is a class that is only named in a string, for
reflection.

Run it with python3 -I. jdeps comes from JAVA_HOME, or from the PATH when that is not set.
"""
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

BASE = "io.github.astrapi69.mystic.crypt."
API = "plugin.api."
LIST = "host-classes.txt"
DEPENDENCY = re.compile(r"^\s+\S+\s+->\s+(\S+)\s+\S")


def archive_at(path):
    try:
        return zipfile.ZipFile(path)
    except zipfile.BadZipFile as error:
        sys.exit(f"{path} cannot be read as a zip archive: {error}")
    except OSError as error:
        sys.exit(f"{path} cannot be read: {error}")


def outer_class(name):
    """The name without the common start and without a nested class's own part"""
    return name.removeprefix(BASE).partition("$")[0]


def classes_in(archive, below=""):
    """The names of the application's or the library's classes the archive holds below a directory, nested ones as their
    outer class"""
    names = (name[len(below):].removesuffix(".class").replace("/", ".") for name in archive.namelist()
             if name.startswith(below) and name.endswith(".class"))
    return {outer_class(name) for name in names if name.startswith(BASE)}


def host_classes(jar):
    with archive_at(jar) as archive:
        names = classes_in(archive)
    if not any(name.startswith(API) for name in names):
        sys.exit(f"{jar} holds no class of the plugin API, so it is not the jar of the application")
    return names


def zips_of(plugins):
    """The zip of every plugin directory, by the name of the directory, which is the plugin's id"""
    directories = sorted(file.parent for file in plugins.glob("*/build.gradle"))
    if not directories:
        sys.exit(f"no plugin in {plugins}")
    zips = {}
    for directory in directories:
        found = sorted((directory / "build" / "plugin-dist").glob("*.zip"))
        if len(found) != 1:
            sys.exit(f"{directory.name} has {len(found)} zips in {directory}/build/plugin-dist, expected is the one "
                     "`make plugins` builds")
        zips[directory.name] = found[0]
    return zips


def listed_uses(path, plugins):
    """The classes the list names for each plugin, and the exempt plugins with their reasons"""
    listed, exempt = {plugin: set() for plugin in plugins}, {}
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError as error:
        sys.exit(f"{path} cannot be read: {error}")
    for number, line in enumerate(lines, 1):
        use, _, reason = line.partition("#")
        words = use.split()
        if not words:
            continue
        if len(words) != 2:
            sys.exit(f"line {number} of {path} is not a plugin and a class: {line}")
        plugin, name = words
        if plugin not in listed:
            sys.exit(f"line {number} of {path} names {plugin}, which is no plugin here")
        if name == "*":
            if not reason.strip():
                sys.exit(f"line {number} of {path} exempts {plugin} without a reason: {plugin} * # <reason>")
            exempt[plugin] = reason.strip()
        elif name in listed[plugin]:
            sys.exit(f"line {number} of {path} names {name} for {plugin} a second time")
        else:
            listed[plugin].add(name)
    return listed, exempt


def jdeps():
    home = os.environ.get("JAVA_HOME")
    return str(Path(home) / "bin" / "jdeps") if home else "jdeps"


def used_and_copied(plugin_zip, host):
    """The host classes outside the API the zip's classes and jars use, and the host classes it holds a copy of"""
    with archive_at(plugin_zip) as archive, tempfile.TemporaryDirectory() as directory:
        archive.extractall(directory)
        copied = classes_in(archive, "classes/") & host
        jars = sorted(Path(directory).glob("lib/**/*.jar"))
        for jar in jars:
            with archive_at(jar) as library:
                copied |= classes_in(library) & host
        classes = Path(directory) / "classes"
        if not any(classes.rglob("*.class")):
            sys.exit(f"{plugin_zip} holds no class")
        answer = subprocess.run([jdeps(), "--multi-release", "base", "-verbose:class", "-filter:none", str(classes),
                                 *map(str, jars)], capture_output=True, text=True, check=False)
    if answer.returncode != 0:
        sys.exit(f"jdeps could not read {plugin_zip}: {answer.stdout}{answer.stderr}")
    targets = {found.group(1) for found in map(DEPENDENCY.match, answer.stdout.splitlines()) if found}
    if not targets:
        sys.exit(f"jdeps named no class {plugin_zip} uses")
    used = {outer_class(name) for name in targets if name.startswith(BASE)} & host
    return {name for name in used if not name.startswith(API)} - copied, copied


def judged(plugin, used, copied, listed, exempt, path):
    """The lines about a plugin, the refused ones first, and how many of them refuse it"""
    refused = [f"{plugin}: brings a copy of the host's {name}, take it out of the zip" for name in sorted(copied)]
    if exempt:
        return refused + [f"{plugin}: exempt, uses {len(used)} host classes outside the plugin API: {exempt}"], len(refused)
    refused += [f"{plugin}: uses {name} of the host, which is outside the plugin API (docs/plugin-development.md, "
                "'What a plugin may use of the host')" for name in sorted(used - listed - copied)]
    refused += [f"{plugin}: no longer uses {name}, take the line out of {path}" for name in sorted(listed - used - copied)]
    if refused:
        return refused, len(refused)
    return [f"{plugin}: {len(used)} host classes outside the plugin API" if used else f"{plugin}: only the plugin API"], 0


def check(host_jar, plugins):
    host = host_classes(host_jar)
    zips = zips_of(plugins)
    listed, exempt = listed_uses(plugins / LIST, zips)
    refused = uses = 0
    for plugin, plugin_zip in zips.items():
        used, copied = used_and_copied(plugin_zip, host)
        lines, refusals = judged(plugin, used, copied, listed[plugin], exempt.get(plugin), plugins / LIST)
        print("\n".join(lines))
        refused += refusals
        uses += 0 if plugin in exempt else len(used)
    if refused:
        sys.exit(f"{len(zips)} plugins read, {refused} findings about host classes outside the plugin API")
    print(f"{len(zips)} plugins read, {uses} uses of host classes outside the plugin API, all of them listed")


def main(arguments):
    if len(arguments) != 2:
        sys.exit("usage: check-plugin-boundary.py <host jar> <plugins directory>")
    check(Path(arguments[0]), Path(arguments[1]))


if __name__ == "__main__":
    main(sys.argv[1:])
