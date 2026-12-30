#!/usr/bin/env python3
"""Prints the plugin zips the installer ships, one path a line, relative to the repository (#1614).

  shipped-plugin-zips.py [<repository>]
      the repository is the working directory unless it is named

src/main/izpack/install.xml names each zip as ../plugins/<plugin>/build/plugin-dist/<plugin>-@{<plugin>.version}.zip,
and the version is plugin.version in plugins/<plugin>/src/main/resources/plugin.properties, the one place it stands.
gradle/izpack.gradle hands the same version to IzPack, so the paths printed here are the files the installer packs.

It prints nothing and fails when install.xml names no plugin zip, a zip in any other form (a version written out, the
version of another plugin, another directory), the same zip twice, or a plugin whose descriptor does not declare one
version MAJOR.MINOR.PATCH: whoever signs, checks or describes the zips of this list would otherwise miss one.

Run it with python3 -I.
"""
import re
import sys
from pathlib import Path

ZIP_SOURCE = re.compile(r'\ssrc="([^"]*\.zip)"')
SHIPPED = re.compile(r"\.\./plugins/([a-z0-9-]+-plugin)/build/plugin-dist/\1-@\{\1\.version\}\.zip")
VERSION = re.compile(r"(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)", re.ASCII)


class Refusal(Exception):
    """The list cannot be made, and the message says why"""


def read(path):
    try:
        return path.read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError) as error:
        raise Refusal(f"{path} cannot be read: {error}")


def version_of(repository, plugin):
    """The version the descriptor of the plugin declares"""
    descriptor = repository / "plugins" / plugin / "src" / "main" / "resources" / "plugin.properties"
    declared = [line.partition("=")[2].strip() for line in read(descriptor).splitlines()
                if line.partition("=")[0].strip() == "plugin.version"]
    if len(declared) != 1 or not VERSION.fullmatch(declared[0]):
        raise Refusal(f"{descriptor} declares plugin.version {declared}, not one version MAJOR.MINOR.PATCH")
    return declared[0]


def shipped_zips(repository):
    """The paths of the shipped plugin zips, in the order install.xml names them"""
    install_xml = repository / "src" / "main" / "izpack" / "install.xml"
    plugins = []
    for source in ZIP_SOURCE.findall(read(install_xml)):
        shipped = SHIPPED.fullmatch(source)
        if not shipped:
            raise Refusal(f"{install_xml} names the zip {source}, not "
                          "../plugins/<plugin>/build/plugin-dist/<plugin>-@{<plugin>.version}.zip")
        if shipped.group(1) in plugins:
            raise Refusal(f"{install_xml} names the zip of {shipped.group(1)} twice")
        plugins.append(shipped.group(1))
    if not plugins:
        raise Refusal(f"{install_xml} names no plugin zip")
    return [f"plugins/{plugin}/build/plugin-dist/{plugin}-{version_of(repository, plugin)}.zip" for plugin in plugins]


def main(arguments):
    if len(arguments) > 1:
        sys.exit("usage: shipped-plugin-zips.py [<repository>]")
    try:
        zips = shipped_zips(Path(arguments[0] if arguments else "."))
    except Refusal as refusal:
        sys.exit(f"shipped-plugin-zips: {refusal}")
    print("\n".join(zips))


if __name__ == "__main__":
    main(sys.argv[1:])
