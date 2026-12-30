"""Reads what an IzPack installer of this application packs (#793, shared with fetch-release-jar.sh since #402).

The installer keeps the files of a pack as zlib streams one after another in resources/packs/<pack>. This reads them in
order and takes those that are zip archives:

  installer-pack.py application-jar <installer> <target> <version>
      writes the application jar, the zip in pack-executables that holds StartMysticCryptApplication, to <target>,
      and fails unless its manifest names Implementation-Version <version>
  installer-pack.py plugins <installer>
      prints the plugin.id of every plugin zip in pack-plugins, one per line, and fails when there is none
  installer-pack.py plugin-zips <installer> <directory>
      writes every plugin zip in pack-plugins to <directory>/<plugin.id>.zip and prints the paths, one per line; fails
      when there is none, when two zips name one plugin.id or when a plugin.id is no file name (#1110)

  installer-pack.py plugin-signatures <installer> <directory>
      writes every plugin zip and the .asc stream that follows it in pack-plugins to <directory>/<plugin.id>.zip and
      .zip.asc and prints the .asc paths; fails when a zip has no .asc, when an .asc has no zip before it or when a
      zip is followed by two (#1093)
  installer-pack.py development-code <jar>
      fails when the jar holds the development source set of the plugin trust or its service file (#1093)

Run it with python3 -I. It exits with the reason on standard error when the installer is not what it should be.
"""
import io
import os
import re
import sys
import zipfile
import zlib

APPLICATION_CLASS = "io/github/astrapi69/mystic/crypt/StartMysticCryptApplication.class"


def open_zip(source, what):
    """The zip archive, or the exit with the reason when what is given is not a readable one"""
    try:
        return zipfile.ZipFile(source)
    except (zipfile.BadZipFile, OSError) as error:
        sys.exit(f"{what} cannot be read as a zip archive: {error}")


def chunks(installer, pack):
    """Every zlib stream of the given pack, zip or not, in the order the installer holds them"""
    with open_zip(installer, installer) as outer:
        try:
            data = outer.read("resources/packs/" + pack)
        except KeyError:
            sys.exit(f"{installer} holds no resources/packs/{pack}")
    position = 0
    while position < len(data):
        stream = zlib.decompressobj()
        try:
            chunk = stream.decompress(data[position:])
        except zlib.error:
            position += 1
            continue
        if not stream.eof:
            break
        position = len(data) - len(stream.unused_data)
        yield chunk


def archives(installer, pack):
    """Every zip archive among the zlib streams of the given pack, in the order the installer holds them"""
    for chunk in chunks(installer, pack):
        if chunk[:2] == b"PK":
            yield chunk


def application_jar(installer, target, version):
    for chunk in archives(installer, "pack-executables"):
        with open_zip(io.BytesIO(chunk), "a zip in pack-executables") as candidate:
            if APPLICATION_CLASS not in candidate.namelist():
                continue
            try:
                manifest = candidate.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
            except KeyError:
                sys.exit("the application jar in the installer holds no META-INF/MANIFEST.MF")
        declared = [line.split(":", 1)[1].strip() for line in manifest.splitlines()
                    if line.startswith("Implementation-Version:")]
        if declared != [version]:
            sys.exit(f"the application jar in the installer declares Implementation-Version {declared}, not {version}")
        with open(target, "wb") as out:
            out.write(chunk)
        print(f"==> extracted the application jar, {len(chunk)} bytes, Implementation-Version {version}")
        return
    sys.exit("no application jar (a zip holding StartMysticCryptApplication) in resources/packs/pack-executables")


def plugins(installer):
    found = []
    for chunk in archives(installer, "pack-plugins"):
        with open_zip(io.BytesIO(chunk), "a zip in pack-plugins") as candidate:
            if "plugin.properties" not in candidate.namelist():
                continue
            properties = candidate.read("plugin.properties").decode("utf-8", "replace")
        ids = [line.split("=", 1)[1].strip() for line in properties.splitlines() if line.startswith("plugin.id=")]
        if len(ids) != 1:
            sys.exit(f"a plugin zip in pack-plugins names {len(ids)} plugin.id")
        found.append(ids[0])
    if not found:
        sys.exit("no plugin zip (a zip holding plugin.properties) in resources/packs/pack-plugins")
    for plugin in found:
        print(plugin)


def plugin_zips_of(installer):
    """The content of every plugin zip the installer packs, by plugin.id"""
    found = {}
    for chunk in archives(installer, "pack-plugins"):
        with open_zip(io.BytesIO(chunk), "a zip in pack-plugins") as candidate:
            if "plugin.properties" not in candidate.namelist():
                continue
            properties = candidate.read("plugin.properties").decode("utf-8", "replace")
        ids = [line.split("=", 1)[1].strip() for line in properties.splitlines() if line.startswith("plugin.id=")]
        if len(ids) != 1:
            sys.exit(f"a plugin zip in pack-plugins names {len(ids)} plugin.id")
        if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", ids[0]):
            sys.exit(f"a plugin zip in pack-plugins names the plugin.id {ids[0]}, which is no file name")
        if ids[0] in found:
            sys.exit(f"two plugin zips in pack-plugins name the plugin.id {ids[0]}")
        found[ids[0]] = chunk
    if not found:
        sys.exit("no plugin zip (a zip holding plugin.properties) in resources/packs/pack-plugins")
    return found


def plugin_zips(installer, directory):
    found = plugin_zips_of(installer)
    os.makedirs(directory, exist_ok=True)
    for plugin, chunk in found.items():
        target = os.path.join(directory, plugin + ".zip")
        with open(target, "wb") as out:
            out.write(chunk)
        print(target)


def plugin_id_of(candidate):
    """The plugin.id of a plugin zip, or None when the zip holds no plugin.properties"""
    if "plugin.properties" not in candidate.namelist():
        return None
    properties = candidate.read("plugin.properties").decode("utf-8", "replace")
    ids = [line.split("=", 1)[1].strip() for line in properties.splitlines() if line.startswith("plugin.id=")]
    if len(ids) != 1:
        sys.exit(f"a plugin zip in pack-plugins names {len(ids)} plugin.id")
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", ids[0]):
        sys.exit(f"a plugin zip in pack-plugins names the plugin.id {ids[0]}, which is no file name")
    return ids[0]


def plugin_signatures(installer, directory):
    """Pairs every plugin zip with the signature stream that follows it, the way the installer lays them down"""
    pairs = {}
    last = None
    for chunk in chunks(installer, "pack-plugins"):
        if chunk[:2] == b"PK":
            with open_zip(io.BytesIO(chunk), "a zip in pack-plugins") as candidate:
                plugin = plugin_id_of(candidate)
            if plugin is None:
                last = None
                continue
            if plugin in pairs:
                sys.exit(f"two plugin zips in pack-plugins name the plugin.id {plugin}")
            pairs[plugin] = [chunk, None]
            last = plugin
        elif chunk.startswith(b"-----BEGIN PGP SIGNATURE-----"):
            if last is None:
                sys.exit("a signature in pack-plugins has no plugin zip before it")
            if pairs[last][1] is not None:
                sys.exit(f"the plugin zip {last} is followed by two signatures")
            pairs[last][1] = chunk
    if not pairs:
        sys.exit("no plugin zip (a zip holding plugin.properties) in resources/packs/pack-plugins")
    unsigned = [plugin for plugin, pair in pairs.items() if pair[1] is None]
    if unsigned:
        sys.exit(f"the plugin zip {', '.join(unsigned)} has no .asc signature after it in pack-plugins")
    os.makedirs(directory, exist_ok=True)
    for plugin, (zipped, signature) in pairs.items():
        target = os.path.join(directory, plugin + ".zip")
        with open(target, "wb") as out:
            out.write(zipped)
        with open(target + ".asc", "wb") as out:
            out.write(signature)
        print(target + ".asc")


DEVELOPMENT_CLASS_PREFIX = "io/github/astrapi69/mystic/crypt/plugin/development/"
DEVELOPMENT_SERVICE = "META-INF/services/io.github.astrapi69.mystic.crypt.plugin.PluginTrustContribution"


def development_code(jar):
    """Fails when the application jar holds the development source set or its trust contribution"""
    with open_zip(jar, jar) as candidate:
        names = [name for name in candidate.namelist()
                 if name.startswith(DEVELOPMENT_CLASS_PREFIX) or name == DEVELOPMENT_SERVICE]
    if names:
        sys.exit("the application jar holds development code: " + ", ".join(names))
    print("no development code in the application jar")


def main(arguments):
    if len(arguments) == 4 and arguments[0] == "application-jar":
        application_jar(*arguments[1:])
    elif len(arguments) == 2 and arguments[0] == "plugins":
        plugins(arguments[1])
    elif len(arguments) == 3 and arguments[0] == "plugin-zips":
        plugin_zips(arguments[1], arguments[2])
    elif len(arguments) == 3 and arguments[0] == "plugin-signatures":
        plugin_signatures(arguments[1], arguments[2])
    elif len(arguments) == 2 and arguments[0] == "development-code":
        development_code(arguments[1])
    else:
        sys.exit("usage: installer-pack.py application-jar <installer> <target> <version> | plugins <installer> "
                 "| plugin-zips <installer> <directory> | plugin-signatures <installer> <directory> "
                 "| development-code <jar>")


if __name__ == "__main__":
    main(sys.argv[1:])
