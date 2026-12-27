"""Compares what the installer of a release packs with a rebuild of its tag (#920).

  compare-release.py <installer> <tree>
      <installer> is the published mystic-crypt-ui-<version>-installer.jar, <tree> a checkout of its tag in which the
      application jar and the plugin zips were built; docs/build-and-release.md, "Comparing a release with a rebuild",
      says how.

It exits with 0 only when
  - every plugin zip in the installer is byte for byte the one of the tree,
  - the application jar holds the entries of the one in the tree and nothing else, with the same content, except for
    what jarsigner adds: the signature files and the digests in the manifest,
  - every other packed file is a file of the tree, and the packs hold nothing besides packed files.

It does not compare what IzPack writes itself: its classes, and the records under resources/, which name the build
directory and the time of the build. Whose the signatures are is not its business either; verify-installer.sh and
SECURITY.md say how to check that.

Run it with python3 -I.
"""
import collections
import hashlib
import importlib.util
import io
import re
import sys
import zlib
from pathlib import Path

_spec = importlib.util.spec_from_file_location("installer_pack", Path(__file__).resolve().parent / "installer-pack.py")
installer_pack = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(installer_pack)

PACKS = "resources/packs/pack-"
MANIFEST = "META-INF/MANIFEST.MF"
SIGNATURE_FILE = re.compile(r"META-INF/[^/]+\.(SF|RSA|DSA|EC)")
DIGEST_SECTION = re.compile(r"Name: [^\n]+(\n[A-Za-z0-9-]+-Digest: [A-Za-z0-9+/=]+)+")
OPENPGP_SIGNATURE = b"-----BEGIN PGP SIGNATURE-----"
NAMED_AT_MOST = 5


def packed_files(installer):
    """Name of the pack and content of every packed file; exits when a pack holds bytes that belong to none"""
    with installer_pack.open_zip(installer, installer) as archive:
        packs = {name.removeprefix("resources/packs/"): archive.read(name)
                 for name in archive.namelist() if name.startswith(PACKS)}
    if not packs:
        sys.exit(f"{installer} holds no {PACKS}*, it is no installer of this application")
    for pack, content in packs.items():
        position = 0
        while position < len(content):
            stream = zlib.decompressobj()
            try:
                packed = stream.decompress(content[position:])
            except zlib.error:
                packed = None
            if packed is None or not stream.eof:
                sys.exit(f"{pack} holds {len(content) - position} bytes from {position} on that are no packed file")
            position = len(content) - len(stream.unused_data)
            yield pack, packed


def sections(manifest):
    """The main section of a manifest and the others, with lines unfolded"""
    text = manifest.decode("utf-8").replace("\r\n", "\n").replace("\n ", "")
    main, *others = [section for section in text.split("\n\n") if section.strip()]
    return main.strip("\n"), [section.strip("\n") for section in others]


def manifest_differs(released, rebuilt):
    main, others = sections(released)
    rebuilt_main, rebuilt_others = sections(rebuilt)
    added = [section for section in others if section not in rebuilt_others]
    missing = [section for section in rebuilt_others if section not in others]
    return main != rebuilt_main or missing or not all(DIGEST_SECTION.fullmatch(section) for section in added)


def differences(released, rebuilt):
    """What the released application jar holds that signing the rebuilt one does not explain, one line each"""
    names = [name for name in released.namelist() if not SIGNATURE_FILE.fullmatch(name)]
    rebuilt_names = rebuilt.namelist()
    found = [f"{name} is there {count} times" for name, count in collections.Counter(names).items() if count > 1]
    found += [f"{name} is only in the release" for name in sorted(set(names) - set(rebuilt_names))]
    found += [f"{name} is only in the rebuild" for name in sorted(set(rebuilt_names) - set(names))]
    for name in sorted(set(names) & set(rebuilt_names)):
        content, rebuilt_content = released.read(name), rebuilt.read(name)
        if manifest_differs(content, rebuilt_content) if name == MANIFEST else content != rebuilt_content:
            found.append(f"{name} has another content")
    return found


def named(findings):
    more = len(findings) - NAMED_AT_MOST
    return "; ".join(findings[:NAMED_AT_MOST]) + (f"; and {more} more" if more > 0 else "")


def implementation_version(jar):
    for line in sections(jar.read(MANIFEST))[0].splitlines():
        if line.startswith("Implementation-Version: "):
            return line.split(": ", 1)[1]
    sys.exit(f"the application jar in the installer names no Implementation-Version in {MANIFEST}")


def compare_application(packed, tree):
    with installer_pack.open_zip(io.BytesIO(packed), "the application jar in the installer") as released:
        version = implementation_version(released)
        built = tree / f"build/libs/mystic-crypt-ui-{version}-all.jar"
        if not built.is_file():
            sys.exit(f"the installer packs version {version}, and there is no {built}")
        with installer_pack.open_zip(built, built) as rebuilt:
            findings = differences(released, rebuilt)
            compared = len(rebuilt.namelist())
    if findings:
        return version, f"FAILED application jar {version}: {named(findings)}"
    return version, f"ok application jar {version}: {compared} entries, the signature aside"


def plugin_id(archive_bytes):
    """The plugin.id of a packed file that is a plugin zip, else None"""
    if archive_bytes[:2] != b"PK":
        return None
    with installer_pack.open_zip(io.BytesIO(archive_bytes), "a packed zip") as candidate:
        return installer_pack.plugin_id_of(candidate)


def is_application(archive_bytes):
    if archive_bytes[:2] != b"PK":
        return False
    with installer_pack.open_zip(io.BytesIO(archive_bytes), "a packed zip") as candidate:
        return installer_pack.APPLICATION_CLASS in candidate.namelist()


def rebuilt_plugins(tree):
    """The plugin zips the tree built, by plugin.id"""
    rebuilt = {}
    for path in sorted(tree.glob("plugins/*/build/plugin-dist/*.zip")):
        content = path.read_bytes()
        plugin = plugin_id(content)
        if plugin in rebuilt:
            sys.exit(f"the tree holds two plugin zips of the plugin.id {plugin}, the second is {path}")
        rebuilt[plugin] = content
    return rebuilt


def compare_plugin(plugin, packed, rebuilt):
    if plugin not in rebuilt:
        return f"FAILED plugin zip {plugin}: not in the tree"
    checksum, rebuilt_checksum = (hashlib.sha256(content).hexdigest() for content in (packed, rebuilt[plugin]))
    if checksum != rebuilt_checksum:
        return f"FAILED plugin zip {plugin}: sha256 {checksum} in the release, {rebuilt_checksum} in the tree"
    return f"ok plugin zip {plugin}: byte for byte, sha256 {checksum}"


def compare_others(others, tree):
    """Whether each of the other packed files is a file of the tree, wherever it lies there"""
    sizes = {len(content) for _, content in others}
    there = {hashlib.sha256(path.read_bytes()).digest() for path in tree.rglob("*")
             if path.is_file() and path.stat().st_size in sizes}
    unknown = [f"{len(content)} bytes in {pack}" for pack, content in others
               if hashlib.sha256(content).digest() not in there]
    if unknown:
        return f"FAILED other packed files: {len(unknown)} of {len(others)} not in the tree: {named(unknown)}"
    return f"ok other packed files: {len(others)} of {len(others)} in the tree"


def compare(installer, tree):
    applications, plugins, signatures, others = [], {}, 0, []
    for pack, content in packed_files(installer):
        plugin = plugin_id(content)
        if plugin in plugins:
            sys.exit(f"the installer packs two plugin zips of the plugin.id {plugin}")
        if plugin is not None:
            plugins[plugin] = content
        elif is_application(content):
            applications.append(content)
        elif content.startswith(OPENPGP_SIGNATURE):
            signatures += 1
        else:
            others.append((pack, content))
    if len(applications) != 1:
        sys.exit(f"no application jar to compare: the installer packs {len(applications)}")
    if not plugins:
        sys.exit("no plugin zip to compare in the installer")
    rebuilt = rebuilt_plugins(tree)

    version, verdict = compare_application(applications[0], tree)
    verdicts = [verdict, *(compare_plugin(plugin, plugins[plugin], rebuilt) for plugin in sorted(plugins)),
                compare_others(others, tree)]
    print("\n".join(verdicts))
    not_shipped = sorted(set(rebuilt) - set(plugins))
    if not_shipped:
        print("built and not shipped: " + ", ".join(not_shipped))
    if signatures:
        print(f"not compared: {signatures} plugin signatures, which a rebuild cannot have")
    failed = [line for line in verdicts if line.startswith("FAILED")]
    if failed:
        sys.exit(f"the installer of {version} does not pack what the tree builds: {len(failed)} of {len(verdicts)} "
                 "comparisons failed")
    print(f"the installer of {version} packs what the tree builds: the application jar, {len(plugins)} plugin zips "
          f"and {len(others)} other file{'' if len(others) == 1 else 's'}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit("usage: compare-release.py <installer> <tree>")
    compare(Path(sys.argv[1]), Path(sys.argv[2]))
