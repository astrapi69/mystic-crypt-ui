#!/usr/bin/env python3
"""The software bill of materials of a release: one CycloneDX document of what the installer ships (#1110).

  sbom.py join --host <host SBOM> --out <file> --plugin <zip>[=<SBOM>] ... [--timestamp <UTC time>]
  sbom.py check <SBOM> --version <release version> --application-jar <file> [--plugin <zip> ...]

join takes the SBOM of the host (the CycloneDX Gradle plugin over runtimeClasspath), the zip of every plugin the
installer ships and, for a zip that carries jars under lib/, the SBOM of its plugin build (the same plugin over the
configuration `bundled`). That configuration resolves transitively and so names more than the zip carries, and some of it in
versions the installer does not ship; so from a plugin's SBOM only the components whose jar the zip really carries stay.
From the host's SBOM a platform is left out, a POM that only names versions (jackson-bom, which jackson-databind depends
on): the build resolves it and there is no jar of it to ship. What is left out is named on standard output.
A jar is the one of a component when its file name is <name>-<version>.jar, or <name>-<version>-<classifier>.jar, and
the component names a SHA-256 and the jar's bytes have it (a component without one cannot vouch for a jar). Each shipped plugin is added as a component of its own,
with the shipped modules among its dependencies, and the host depends on every plugin. The result is written only when
every input is accounted for.

check reads the application jar's list of the modules it is packed from (META-INF/mystic-crypt-ui/runtime-versions.txt,
which the build writes into it) and the jars of the plugin zips, and fails unless the SBOM names exactly those modules
and those plugins: none missing, none more.

Both refuse with the reason on standard error and exit 1 (2 when the call is wrong). Run it with python3 -I.
"""
import argparse
import datetime
import hashlib
import json
import sys
import uuid
import zipfile

SPEC_VERSIONS = ("1.6", "1.7")
RUNTIME_VERSIONS = "META-INF/mystic-crypt-ui/runtime-versions.txt"
PLUGIN_REF_PREFIX = "plugin:"
APPLICATION = "mystic-crypt-ui"


class Refusal(Exception):
    """An input the script cannot account for; its text names the file"""


def load_sbom(path, what):
    """The CycloneDX document in the given file, or the refusal naming the file"""
    try:
        with open(path, encoding="utf-8") as source:
            document = json.load(source)
    except OSError as error:
        raise Refusal(f"{path}: the {what} cannot be read: {error.strerror or error}")
    except ValueError as error:
        raise Refusal(f"{path}: the {what} is not JSON: {error}")
    if not isinstance(document, dict) or document.get("bomFormat") != "CycloneDX":
        raise Refusal(f"{path}: the {what} is no CycloneDX document (bomFormat is not CycloneDX)")
    if document.get("specVersion") not in SPEC_VERSIONS:
        raise Refusal(f"{path}: the {what} has the CycloneDX specVersion {document.get('specVersion')!r}, "
                      f"this script knows {', '.join(SPEC_VERSIONS)}")
    return document


def open_zip(path, what):
    try:
        return zipfile.ZipFile(path)
    except (OSError, zipfile.BadZipFile) as error:
        raise Refusal(f"{path}: the {what} cannot be read as a zip archive: {getattr(error, 'strerror', None) or error}")


def plugin_of(archive, path):
    """The plugin.id and plugin.version of the zip, which names exactly one of each"""
    try:
        properties = archive.read("plugin.properties").decode("utf-8", "replace")
    except KeyError:
        raise Refusal(f"{path}: the plugin zip holds no plugin.properties")
    values = {}
    for line in properties.splitlines():
        key, separator, value = line.partition("=")
        if separator and key.strip() in ("plugin.id", "plugin.version", "plugin.description"):
            values.setdefault(key.strip(), []).append(value.strip())
    for key in ("plugin.id", "plugin.version"):
        if len(values.get(key, [])) != 1:
            raise Refusal(f"{path}: plugin.properties names {len(values.get(key, []))} {key}, not one")
    description = values.get("plugin.description", [None])[0]
    return values["plugin.id"][0], values["plugin.version"][0], description


def jars_of(archive):
    """The entries of the zip that are jars, wherever they lie: a jar outside lib/ is one nobody accounted for"""
    return sorted(name for name in archive.namelist() if name.lower().endswith(".jar") and not name.endswith("/"))


def key_of(entry):
    return entry.get("group") or "", entry["name"], entry.get("version") or ""


def name_of(key):
    return ":".join(part for part in key if part)


def ref_of(entry):
    return entry.get("bom-ref") or entry.get("purl") or "pkg:generic/" + name_of(key_of(entry))


def is_plugin(entry):
    return str(entry.get("bom-ref", "")).startswith(PLUGIN_REF_PREFIX)


def is_platform(entry):
    """Whether the component is a POM without a file, by its purl and because it names no hash"""
    qualifiers = str(entry.get("purl", "")).partition("?")[2].partition("#")[0].split("&")
    return "type=pom" in qualifiers and not entry.get("hashes")


def sha256_of(entry):
    for digest in entry.get("hashes", []):
        if digest.get("alg") == "SHA-256":
            return digest.get("content", "").lower()
    return None


def jar_matches(jar_name, entry):
    stem = f"{entry['name']}-{entry.get('version')}"
    return jar_name == stem + ".jar" or (jar_name.startswith(stem + "-") and jar_name.endswith(".jar"))


def component_of_jar(archive, entry_name, candidates, zip_path, sbom_path):
    """The component whose jar this is, or the refusal; the component must name the SHA-256 of the jar"""
    jar_name = entry_name.rsplit("/", 1)[-1]
    matching = [entry for entry in candidates if entry.get("version") and jar_matches(jar_name, entry)]
    if not matching:
        raise Refusal(f"{zip_path}: {entry_name} has no component in {sbom_path}")
    if len(matching) > 1:
        raise Refusal(f"{zip_path}: {entry_name} fits {len(matching)} components of {sbom_path}: "
                      + ", ".join(name_of(key_of(entry)) for entry in matching))
    entry = matching[0]
    expected = sha256_of(entry)
    if expected is None:
        raise Refusal(f"{zip_path}: {entry_name} is the jar of {name_of(key_of(entry))} in {sbom_path}, which names no "
                      f"SHA-256, so the jar cannot be told from another of that name")
    if hashlib.sha256(archive.read(entry_name)).hexdigest() != expected:
        raise Refusal(f"{zip_path}: {entry_name} is not the jar {name_of(key_of(entry))} of {sbom_path}: its SHA-256 differs")
    return entry


def read_plugin(zip_path, sbom_path, spec):
    """What a plugin zip ships: (id, version, description, the components of its jars, the SBOM document or None)"""
    with open_zip(zip_path, "plugin zip") as archive:
        plugin_id, version, description = plugin_of(archive, zip_path)
        jars = jars_of(archive)
        if jars and not sbom_path:
            raise Refusal(f"{zip_path}: carries {len(jars)} jar(s), {', '.join(jars)}, and no SBOM was given for it")
        if sbom_path and not jars:
            raise Refusal(f"{zip_path}: carries no jar, so the SBOM {sbom_path} given for it belongs to nothing")
        document = None
        shipped = []
        if sbom_path:
            document = load_sbom(sbom_path, "plugin SBOM")
            if document["specVersion"] != spec:
                raise Refusal(f"{sbom_path}: the plugin SBOM has the specVersion {document['specVersion']}, "
                              f"the host's has {spec}")
            candidates = document.get("components", [])
            refuse_twice_with_other_hashes(candidates, sbom_path)
            shipped = [component_of_jar(archive, jar, candidates, zip_path, sbom_path) for jar in jars]
    return plugin_id, version, description, shipped, document


def refuse_twice_with_other_hashes(components, path):
    """A module the document names more than once must name the same SHA-256 each time, or it collapses into one"""
    hashes = {}
    for entry in components:
        hashes.setdefault(key_of(entry), set()).add(sha256_of(entry))
    for key, found in sorted(hashes.items()):
        if len(found) > 1:
            raise Refusal(f"{path}: {name_of(key)} is named more than once with other hashes")


def dependencies_of(document):
    """ref to the refs it depends on, in the given document"""
    found = {}
    for entry in document.get("dependencies", []):
        found.setdefault(entry["ref"], set()).update(entry.get("dependsOn", []))
    return found


def join(host_path, plugin_arguments, out_path, timestamp):
    host = load_sbom(host_path, "host SBOM")
    root = dict(host.get("metadata", {}).get("component") or {})
    if not root.get("name"):
        raise Refusal(f"{host_path}: the host SBOM has no main component in its metadata")
    root.setdefault("bom-ref", f"{root['name']}@{root.get('version', '')}")
    plugins = []
    for argument in plugin_arguments:
        zip_path, separator, sbom_path = argument.rpartition("=")
        if not separator:
            zip_path, sbom_path = argument, None
        plugins.append(read_plugin(zip_path, sbom_path, host["specVersion"]) + (zip_path,))
    ids = [plugin[0] for plugin in plugins]
    for plugin_id in sorted(set(ids)):
        if ids.count(plugin_id) > 1:
            raise Refusal(f"{plugin_id}: {ids.count(plugin_id)} plugin zips were given for this plugin")
    plugins.sort(key=lambda plugin: plugin[0])

    platforms = [entry for entry in host.get("components", []) if is_platform(entry)]
    components = [entry for entry in host.get("components", []) if not is_platform(entry)]
    refuse_twice_with_other_hashes(components, host_path)
    by_ref = {ref_of(entry): entry for entry in components}
    depends = dependencies_of(host)
    added = {}
    first_party = []
    for plugin_id, version, description, shipped, document, zip_path in plugins:
        plugin_ref = f"{PLUGIN_REF_PREFIX}{plugin_id}@{version}"
        shipped_refs = sorted({ref_of(entry) for entry in shipped})
        for entry in shipped:
            if ref_of(entry) not in by_ref:
                added[ref_of(entry)] = by_ref[ref_of(entry)] = entry
            elif sha256_of(by_ref[ref_of(entry)]) not in (None, sha256_of(entry)):
                raise Refusal(f"{zip_path}: {name_of(key_of(entry))} is described with other hashes by the host SBOM "
                              f"{host_path} and by the plugin SBOM")
        if document is not None:
            for ref, targets in dependencies_of(document).items():
                if ref in shipped_refs:
                    # only edges between what this zip carries: the plugin build resolved more, in other versions
                    depends.setdefault(ref, set()).update(targets & set(shipped_refs))
        plugin_component = {"type": "application", "bom-ref": plugin_ref, "name": plugin_id, "version": version}
        if description:
            plugin_component["description"] = description
        plugin_component["properties"] = [{"name": "mystic-crypt-ui:plugin-zip", "value": zip_path.rsplit("/", 1)[-1]}]
        first_party.append(plugin_component)
        depends[plugin_ref] = set(shipped_refs)
        depends.setdefault(root["bom-ref"], set()).add(plugin_ref)

    components += [added[ref] for ref in sorted(added)] + first_party
    refs = {ref_of(entry) for entry in components} | {root["bom-ref"]}
    dependencies = [{"ref": ref, "dependsOn": sorted(depends.get(ref, set()) & refs)} for ref in sorted(refs)]
    metadata = dict(host.get("metadata", {}))
    metadata["timestamp"] = timestamp
    metadata["component"] = root
    document = {"bomFormat": "CycloneDX", "specVersion": host["specVersion"], "serialNumber": f"urn:uuid:{uuid.uuid4()}",
                "version": 1, "metadata": metadata, "components": components, "dependencies": dependencies}
    try:
        with open(out_path, "w", encoding="utf-8") as target:
            json.dump(document, target, indent=2, ensure_ascii=False)
            target.write("\n")
    except OSError as error:
        raise Refusal(f"{out_path}: cannot be written: {error.strerror or error}")
    for entry in platforms:
        print(f"==> left out, a platform without a jar: {name_of(key_of(entry))}")
    libraries = [entry for entry in components if not is_plugin(entry)]
    licensed = sum(1 for entry in libraries if entry.get("licenses"))
    print(f"==> {out_path}: {len(libraries)} components, {licensed} with a licence, {len(plugins)} plugins")


def runtime_modules(application_jar):
    """The group:artifact:version of every module the application jar is packed from, by its own list"""
    with open_zip(application_jar, "application jar") as archive:
        try:
            listing = archive.read(RUNTIME_VERSIONS).decode("utf-8")
        except KeyError:
            raise Refusal(f"{application_jar}: holds no {RUNTIME_VERSIONS}, so what it carries cannot be read")
    modules = set()
    for line in listing.splitlines():
        coordinates, separator, version = line.partition("=")
        if separator:
            group, _, artifact = coordinates.partition(":")
            modules.add((group, artifact, version.strip()))
    if not modules:
        raise Refusal(f"{application_jar}: {RUNTIME_VERSIONS} names no module")
    return modules


def check(sbom_path, version, application_jar, zip_paths):
    document = load_sbom(sbom_path, "SBOM")
    root = document.get("metadata", {}).get("component") or {}
    if root.get("name") != APPLICATION or root.get("version") != version:
        raise Refusal(f"{sbom_path}: the SBOM describes {root.get('name')} {root.get('version')}, "
                      f"the release checked is {APPLICATION} {version}")
    components = document.get("components", [])
    libraries = [entry for entry in components if not is_plugin(entry)]
    refuse_twice_with_other_hashes(libraries, sbom_path)
    named = {key_of(entry) for entry in libraries}
    named_plugins = {(entry["name"], entry.get("version", "")) for entry in components if is_plugin(entry)}
    host_modules = runtime_modules(application_jar)
    carried, carried_plugins, problems = set(host_modules), set(), []
    for zip_path in zip_paths:
        with open_zip(zip_path, "plugin zip") as archive:
            plugin_id, plugin_version, _ = plugin_of(archive, zip_path)
            carried_plugins.add((plugin_id, plugin_version))
            for jar in jars_of(archive):
                try:
                    carried.add(key_of(component_of_jar(archive, jar, libraries, zip_path, sbom_path)))
                except Refusal as refusal:
                    problems.append(str(refusal))
    problems += [f"{sbom_path}: {name_of(key)} is carried by the installer and not named" for key in sorted(carried - named)]
    problems += [f"{sbom_path}: {name_of(key)} is named and not carried by the installer" for key in sorted(named - carried)]
    problems += [f"{sbom_path}: the plugin {name}:{plugin_version} is carried by the installer and not named"
                 for name, plugin_version in sorted(carried_plugins - named_plugins)]
    problems += [f"{sbom_path}: the plugin {name}:{plugin_version} is named and not carried by the installer"
                 for name, plugin_version in sorted(named_plugins - carried_plugins)]
    if problems:
        raise Refusal("\n".join(problems))
    print(f"ok {sbom_path}: {len(named)} components ({len(host_modules)} in the application jar, "
          f"{len(named - host_modules)} only in plugin jars), {len(named_plugins)} plugins")


def parser():
    root = argparse.ArgumentParser(prog="sbom.py", description="the SBOM of a release (#1110)")
    commands = root.add_subparsers(dest="command", required=True)
    joining = commands.add_parser("join")
    joining.add_argument("--host", required=True)
    joining.add_argument("--out", required=True)
    joining.add_argument("--plugin", action="append", required=True, help="<zip> or <zip>=<SBOM>")
    joining.add_argument("--timestamp")
    checking = commands.add_parser("check")
    checking.add_argument("sbom")
    checking.add_argument("--version", required=True)
    checking.add_argument("--application-jar", required=True)
    checking.add_argument("--plugin", action="append", default=[])
    return root


def main(arguments):
    options = parser().parse_args(arguments)
    try:
        if options.command == "join":
            timestamp = options.timestamp or datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
            join(options.host, options.plugin, options.out, timestamp)
        else:
            check(options.sbom, options.version, options.application_jar, options.plugin)
    except Refusal as refusal:
        print(f"sbom.py: {refusal}", file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
