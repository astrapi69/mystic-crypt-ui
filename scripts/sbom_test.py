#!/usr/bin/env python3
"""Tests for sbom.py, which joins the CycloneDX documents of the host and of the plugins into the one SBOM of a release
and checks that SBOM against what an installer carries (#1110).

Every input here is built in a temporary directory: the SBOMs as the CycloneDX Gradle plugin writes them (the parts the
script reads), the plugin zips with a plugin.properties and jars under lib/, the application jar with the
META-INF/mystic-crypt-ui/runtime-versions.txt the build writes into it. The script is run as the Makefile runs it, in a
subprocess with python3 -I, and its exit code and standard error are read.

Run: python3 scripts/sbom_test.py
"""

import hashlib
import io
import json
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "sbom.py"
TIMESTAMP = "2026-12-15T10:00:00Z"
RUNTIME_VERSIONS = "META-INF/mystic-crypt-ui/runtime-versions.txt"


def component(group, name, version, content=None, licence="MIT"):
    """A library component as the CycloneDX Gradle plugin writes it; content, when given, is the jar its SHA-256 names"""
    purl = f"pkg:maven/{group}/{name}@{version}?type=jar"
    entry = {"type": "library", "bom-ref": purl, "group": group, "name": name, "version": version, "purl": purl,
             "licenses": [{"license": {"id": licence}}]}
    if content is not None:
        entry["hashes"] = [{"alg": "SHA-256", "content": hashlib.sha256(content).hexdigest()}]
    return entry


def platform(group, name, version, licence="Apache-2.0"):
    """A platform as the CycloneDX Gradle plugin writes it: a POM that only names versions, so no jar and no hash"""
    purl = f"pkg:maven/{group}/{name}@{version}?type=pom"
    return {"type": "library", "bom-ref": purl, "group": group, "name": name, "version": version, "purl": purl,
            "licenses": [{"license": {"id": licence}}]}


def sbom(root_name, components, dependencies=(), spec="1.6"):
    """A CycloneDX document whose main component is root_name, with the given components and (ref, depends on) pairs"""
    return {"bomFormat": "CycloneDX", "specVersion": spec, "serialNumber": "urn:uuid:3e671687-395b-41f5-a30f-a58921a69b79",
            "version": 1,
            "metadata": {"timestamp": "2026-12-01T00:00:00Z",
                         "component": {"type": "application", "bom-ref": f"root:{root_name}", "name": root_name,
                                       "version": "9.9"}},
            "components": list(components),
            "dependencies": [{"ref": ref, "dependsOn": list(depends)} for ref, depends in dependencies]}


def zip_bytes(entries):
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w") as archive:
        for name, content in entries.items():
            archive.writestr(name, content)
    return buffer.getvalue()


class SbomCase(unittest.TestCase):
    """A temporary directory per test, with the means to write the inputs and to run the script"""

    def setUp(self):
        self._directory = tempfile.TemporaryDirectory()
        self.addCleanup(self._directory.cleanup)
        self.directory = Path(self._directory.name)

    def write_json(self, name, document):
        path = self.directory / name
        path.write_text(json.dumps(document), encoding="utf-8")
        return path

    def plugin_zip(self, name, plugin_id, jars=None, properties=None):
        """A plugin zip; jars maps the file name under lib/ to its bytes"""
        entries = {"plugin.properties": properties if properties is not None
                   else f"plugin.id={plugin_id}\nplugin.version=1.0.0\nplugin.description=the {plugin_id}\n",
                   "classes/Main.class": "class"}
        for jar, content in (jars or {}).items():
            entries[f"lib/{jar}"] = content
        path = self.directory / name
        path.write_bytes(zip_bytes(entries))
        return path

    def application_jar(self, modules, name="app.jar"):
        """An application jar whose runtime-versions.txt lists the given group:artifact=version lines"""
        entries = {"io/github/astrapi69/mystic/crypt/StartMysticCryptApplication.class": "class"}
        if modules is not None:
            entries[RUNTIME_VERSIONS] = "".join(f"{line}\n" for line in modules)
        path = self.directory / name
        path.write_bytes(zip_bytes(entries))
        return path

    def run_script(self, *arguments):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *arguments], capture_output=True, text=True, timeout=60)

    def join(self, host, plugins, out=None, extra=()):
        """Runs join with the host SBOM and the plugins, each a zip path or a (zip, SBOM) pair; returns the run and the file"""
        out = out or self.directory / "joined.cdx.json"
        arguments = ["join", "--host", str(host), "--out", str(out), "--timestamp", TIMESTAMP, *extra]
        for plugin in plugins:
            arguments += ["--plugin", "=".join(str(part) for part in plugin) if isinstance(plugin, tuple) else str(plugin)]
        return self.run_script(*arguments), out

    def joined(self, host, plugins):
        run, out = self.join(host, plugins)
        self.assertEqual(0, run.returncode, run.stderr)
        return json.loads(out.read_text(encoding="utf-8"))


JACKSON = ("com.fasterxml.jackson.core", "jackson-core", "2.23.0")
JACKSON_BOM = ("com.fasterxml.jackson", "jackson-bom", "2.23.0")
BC_HOST = ("org.bouncycastle", "bcprov-jdk18on", "1.87")
BC_PLUGIN = ("org.bouncycastle", "bcprov-jdk18on", "1.86")
SQLITE = ("org.xerial", "sqlite-jdbc", "3.53.0.0")
QR = ("io.nayuki", "qrcodegen", "1.8.0")
LETHENON = ("io.github.astrapi69", "lethenon", "0.9.0")

SQLITE_JAR = b"sqlite jar bytes"
QR_JAR = b"qrcodegen jar bytes"
LETHENON_JAR = b"lethenon jar bytes"


def names(document):
    return sorted(entry["name"] for entry in document["components"])


class JoinCase(SbomCase):

    def setUp(self):
        super().setUp()
        self.host = self.write_json("host.json", sbom("mystic-crypt-ui", [component(*JACKSON), component(*BC_HOST)]))
        # the plugin's `bundled` configuration resolves transitively: lethenon brings bouncy castle 1.86 and jackson
        # along, which its zip does not carry
        self.lethenon_sbom = self.write_json(
            "lethenon-sbom.json",
            sbom("lethenon-plugin",
                 [component(*LETHENON, content=LETHENON_JAR), component(*SQLITE, content=SQLITE_JAR),
                  component(*QR, content=QR_JAR), component(*BC_PLUGIN), component(*JACKSON)],
                 [(component(*LETHENON)["bom-ref"], [component(*SQLITE)["bom-ref"], component(*BC_PLUGIN)["bom-ref"],
                                                     component(*JACKSON)["bom-ref"]]),
                  (component(*SQLITE)["bom-ref"], []), (component(*QR)["bom-ref"], [])]))
        self.lethenon_zip = self.plugin_zip(
            "lethenon-plugin-1.0.0.zip", "lethenon-plugin",
            {"lethenon-0.9.0.jar": LETHENON_JAR, "sqlite-jdbc-3.53.0.0.jar": SQLITE_JAR, "qrcodegen-1.8.0.jar": QR_JAR})
        self.checksum_zip = self.plugin_zip("checksum-plugin-1.0.0.zip", "checksum-plugin")


class TestJoinKeepsWhatTheZipsCarry(JoinCase):

    def test_join_keepsTheHostComponents_andTheComponentsOfTheJarsAZipCarries(self):
        document = self.joined(self.host, [(self.lethenon_zip, self.lethenon_sbom), self.checksum_zip])

        third_party = [entry["name"] for entry in document["components"] if entry["type"] == "library"]
        self.assertEqual(sorted(["jackson-core", "bcprov-jdk18on", "lethenon", "sqlite-jdbc", "qrcodegen"]),
                         sorted(third_party))

    def test_join_leavesOutAPlatformOfTheHost_andTheEdgesToIt(self):
        jackson, bom = component(*JACKSON), platform(*JACKSON_BOM)
        host = self.write_json("host-with-platform.json", sbom(
            "mystic-crypt-ui", [jackson, bom, component(*BC_HOST)],
            [(jackson["bom-ref"], [bom["bom-ref"]]), (bom["bom-ref"], [])]))

        run, out = self.join(host, [self.checksum_zip])

        self.assertEqual(0, run.returncode, run.stderr)
        document = json.loads(out.read_text(encoding="utf-8"))
        self.assertEqual(["bcprov-jdk18on", "checksum-plugin", "jackson-core"], names(document))
        self.assertNotIn("jackson-bom", json.dumps(document))
        self.assertIn("jackson-bom", run.stdout, "what is left out is named")

    def test_join_dropsTheComponentsOfAnotherVersionThanTheZipCarries(self):
        document = self.joined(self.host, [(self.lethenon_zip, self.lethenon_sbom)])

        versions = [entry["version"] for entry in document["components"] if entry["name"] == "bcprov-jdk18on"]
        self.assertEqual(["1.87"], versions, "bouncy castle 1.86 is what the plugin's SBOM names, not what ships")

    def test_join_namesAComponentOnce_whenTheHostAndAZipCarryIt(self):
        host = self.write_json("host-with-qr.json", sbom("mystic-crypt-ui", [component(*JACKSON), component(*QR)]))
        wifi_sbom = self.write_json("wifi-sbom.json", sbom("wifi-qr-plugin", [component(*QR, content=QR_JAR)]))
        wifi_zip = self.plugin_zip("wifi-qr-plugin-1.0.0.zip", "wifi-qr-plugin", {"qrcodegen-1.8.0.jar": QR_JAR})

        document = self.joined(host, [(self.lethenon_zip, self.lethenon_sbom), (wifi_zip, wifi_sbom)])

        self.assertEqual(1, names(document).count("qrcodegen"))

    def test_join_takesAJarWithAClassifier_forTheComponentOfItsNameAndVersion(self):
        native_sbom = self.write_json("native.json", sbom("native-plugin", [component("org.example", "native-lib", "1.0", content=b"n")]))
        native_zip = self.plugin_zip("native-plugin-1.0.0.zip", "native-plugin", {"native-lib-1.0-linux-x86_64.jar": b"n"})

        document = self.joined(self.host, [(native_zip, native_sbom)])

        self.assertIn("native-lib", names(document))

    def test_join_doesNotTakeAComponentWhoseNameOnlyStartsLikeTheJar(self):
        # sqlite 3.53.0.0 must not be read for the jar sqlite-jdbc-3.53.0.0.jar, whose component is missing
        only_sqlite = self.write_json("sqlite-only.json", sbom("p", [component("org.example", "sqlite", "3.53.0.0")]))
        zip_path = self.plugin_zip("p-1.0.0.zip", "p", {"sqlite-jdbc-3.53.0.0.jar": b"x"})

        run, out = self.join(self.host, [(zip_path, only_sqlite)])

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("sqlite-jdbc-3.53.0.0.jar", run.stderr)
        self.assertFalse(out.exists())


class TestJoinAccountsForEveryJarByItsBytes(JoinCase):
    """A jar is the one of a component only when the component names the jar's SHA-256, and a module is named once"""

    def refused(self, host, plugins, *reasons):
        run, out = self.join(host, plugins)
        self.assertEqual(1, run.returncode, run.stderr)
        for reason in reasons:
            self.assertIn(reason, run.stderr)
        self.assertFalse(out.exists())

    def test_join_refuses_aJarWhoseComponentNamesNoSha256(self):
        unhashed = self.write_json("unhashed.json", sbom("p", [component(*QR)]))
        zip_path = self.plugin_zip("p-1.0.0.zip", "p", {"qrcodegen-1.8.0.jar": QR_JAR})

        self.refused(self.host, [(zip_path, unhashed)], "p-1.0.0.zip", "qrcodegen-1.8.0.jar", "SHA-256")

    def test_join_refuses_aModuleTheHostAndAPluginDescribeWithOtherHashes(self):
        host = self.write_json("host-qr.json", sbom("mystic-crypt-ui", [component(*QR, content=b"the host's qrcodegen")]))
        wifi_sbom = self.write_json("wifi.json", sbom("wifi-qr-plugin", [component(*QR, content=QR_JAR)]))
        wifi_zip = self.plugin_zip("wifi-qr-plugin-1.0.0.zip", "wifi-qr-plugin", {"qrcodegen-1.8.0.jar": QR_JAR})

        self.refused(host, [(wifi_zip, wifi_sbom)], "qrcodegen", "other hashes")

    def test_join_refuses_aModuleTheHostSbomNamesTwiceWithOtherHashes(self):
        host = self.write_json("host-twice.json", sbom("mystic-crypt-ui", [component(*QR, content=b"one"),
                                                                           component(*QR, content=b"two")]))

        self.refused(host, [self.checksum_zip], "host-twice.json", "qrcodegen", "more than once")

    def test_join_refuses_aModuleAPluginSbomNamesTwiceWithOtherHashes(self):
        twice = self.write_json("twice.json", sbom("p", [component(*QR, content=QR_JAR), component(*QR, content=b"two")]))
        zip_path = self.plugin_zip("p-1.0.0.zip", "p", {"qrcodegen-1.8.0.jar": QR_JAR})

        self.refused(self.host, [(zip_path, twice)], "twice.json", "qrcodegen", "more than once")


class TestJoinWritesOneDocument(JoinCase):

    def test_join_writesTheHostsMainComponent_theGivenTimestamp_andANewSerialNumber(self):
        document = self.joined(self.host, [self.checksum_zip])

        self.assertEqual("CycloneDX", document["bomFormat"])
        self.assertEqual("1.6", document["specVersion"])
        self.assertEqual(1, document["version"])
        self.assertEqual(TIMESTAMP, document["metadata"]["timestamp"])
        self.assertEqual("mystic-crypt-ui", document["metadata"]["component"]["name"])
        self.assertRegex(document["serialNumber"], r"^urn:uuid:[0-9a-f-]{36}$")
        self.assertNotEqual("urn:uuid:3e671687-395b-41f5-a30f-a58921a69b79", document["serialNumber"])

    def test_join_namesEveryShippedPluginAsAFirstPartyComponent_withItsIdAndVersion(self):
        document = self.joined(self.host, [(self.lethenon_zip, self.lethenon_sbom), self.checksum_zip])

        plugins = {entry["name"]: entry for entry in document["components"] if entry["type"] == "application"}
        self.assertEqual({"lethenon-plugin", "checksum-plugin"}, set(plugins))
        self.assertEqual("1.0.0", plugins["checksum-plugin"]["version"])
        self.assertTrue(plugins["checksum-plugin"]["bom-ref"].startswith("plugin:"))

    def test_join_listsTheShippedModulesAmongThePluginsDependencies_andLeavesTheDroppedOnesOut(self):
        document = self.joined(self.host, [(self.lethenon_zip, self.lethenon_sbom)])

        refs = {entry["bom-ref"] for entry in document["components"]}
        dependencies = {entry["ref"]: entry.get("dependsOn", []) for entry in document["dependencies"]}
        plugin_ref = next(entry["bom-ref"] for entry in document["components"] if entry["name"] == "lethenon-plugin")
        lethenon_ref = component(*LETHENON)["bom-ref"]
        self.assertEqual({lethenon_ref, component(*SQLITE)["bom-ref"], component(*QR)["bom-ref"]}, set(dependencies[plugin_ref]))
        # lethenon asked for bouncy castle 1.86 and jackson, which the zip does not carry: only what ships stays
        self.assertEqual([component(*SQLITE)["bom-ref"]], dependencies[lethenon_ref])
        for ref, depends_on in dependencies.items():
            self.assertLessEqual(set(depends_on), refs, f"{ref} depends on a component the document does not hold")

    def test_join_makesTheHostDependOnItsPlugins(self):
        document = self.joined(self.host, [self.checksum_zip])

        dependencies = {entry["ref"]: entry.get("dependsOn", []) for entry in document["dependencies"]}
        plugin_ref = next(entry["bom-ref"] for entry in document["components"] if entry["name"] == "checksum-plugin")
        self.assertIn(plugin_ref, dependencies["root:mystic-crypt-ui"])

    def test_join_keepsTheLicencesOfTheHostComponents(self):
        document = self.joined(self.host, [self.checksum_zip])

        self.assertTrue(all(entry.get("licenses") for entry in document["components"] if entry["type"] == "library"))

    def test_join_writesTheSameComponentsInTheSameOrder_inTwoRuns(self):
        first = self.joined(self.host, [(self.lethenon_zip, self.lethenon_sbom), self.checksum_zip])
        second = self.joined(self.host, [self.checksum_zip, (self.lethenon_zip, self.lethenon_sbom)])

        self.assertEqual(first["components"], second["components"])
        self.assertEqual(first["dependencies"], second["dependencies"])


class TestJoinRefuses(JoinCase):

    def refused(self, host, plugins, *reasons):
        run, out = self.join(host, plugins)
        self.assertEqual(1, run.returncode, run.stderr)
        for reason in reasons:
            self.assertIn(reason, run.stderr)
        self.assertFalse(out.exists(), "a refused join leaves no document behind")

    def test_join_refuses_aJarOfAZipThatNoComponentOfItsSbomNames(self):
        zip_path = self.plugin_zip("lethenon-plugin-1.0.0.zip", "lethenon-plugin",
                                   {"lethenon-0.9.0.jar": LETHENON_JAR, "unknown-4.2.jar": b"u"})

        self.refused(self.host, [(zip_path, self.lethenon_sbom)], "lethenon-plugin-1.0.0.zip", "lib/unknown-4.2.jar")

    def test_join_refuses_aZipWithJarsAndNoSbom(self):
        self.refused(self.host, [self.lethenon_zip], "lethenon-plugin-1.0.0.zip", "no SBOM")

    def test_join_refuses_anSbomForAZipThatCarriesNoJar(self):
        self.refused(self.host, [(self.checksum_zip, self.lethenon_sbom)], "checksum-plugin-1.0.0.zip", "carries no jar")

    def test_join_refuses_aJarWhoseBytesAreNotTheOnesTheComponentHashes(self):
        zip_path = self.plugin_zip("lethenon-plugin-1.0.0.zip", "lethenon-plugin",
                                   {"lethenon-0.9.0.jar": b"another build", "sqlite-jdbc-3.53.0.0.jar": SQLITE_JAR,
                                    "qrcodegen-1.8.0.jar": QR_JAR})

        self.refused(self.host, [(zip_path, self.lethenon_sbom)], "lethenon-0.9.0.jar", "SHA-256")

    def test_join_refuses_aMissingHostSbom_andNamesIt(self):
        self.refused(self.directory / "no-host.json", [self.checksum_zip], "no-host.json")

    def test_join_refuses_aMissingPluginSbom_andNamesIt(self):
        self.refused(self.host, [(self.lethenon_zip, self.directory / "no-plugin-sbom.json")], "no-plugin-sbom.json")

    def test_join_refuses_aMissingZip_andNamesIt(self):
        self.refused(self.host, [self.directory / "no-such-plugin-1.0.0.zip"], "no-such-plugin-1.0.0.zip")

    def test_join_refuses_aZipWithoutPluginProperties(self):
        path = self.directory / "broken-1.0.0.zip"
        path.write_bytes(zip_bytes({"classes/Main.class": "class"}))

        self.refused(self.host, [path], "broken-1.0.0.zip", "plugin.properties")

    def test_join_refuses_aZipThatIsNoZipArchive(self):
        path = self.directory / "not-a-zip-1.0.0.zip"
        path.write_bytes(b"not a zip")

        self.refused(self.host, [path], "not-a-zip-1.0.0.zip")

    def test_join_refuses_aZipWhosePluginPropertiesNameNoIdOrNoVersion(self):
        path = self.plugin_zip("noid-1.0.0.zip", "x", properties="plugin.version=1.0.0\n")

        self.refused(self.host, [path], "noid-1.0.0.zip", "plugin.id")

    def test_join_refuses_twoZipsOfOnePlugin(self):
        other = self.plugin_zip("checksum-plugin-1.0.1.zip", "checksum-plugin")

        self.refused(self.host, [self.checksum_zip, other], "checksum-plugin")

    def test_join_refuses_aDocumentThatIsNotJson(self):
        path = self.directory / "garbage.json"
        path.write_text("not json", encoding="utf-8")

        self.refused(path, [self.checksum_zip], "garbage.json")

    def test_join_refuses_aDocumentThatIsNotCycloneDx(self):
        path = self.write_json("other.json", {"spdxVersion": "SPDX-2.3"})

        self.refused(path, [self.checksum_zip], "other.json", "CycloneDX")

    def test_join_refuses_aSpecVersionItDoesNotKnow(self):
        path = self.write_json("old.json", sbom("mystic-crypt-ui", [component(*JACKSON)], spec="1.3"))

        self.refused(path, [self.checksum_zip], "old.json", "1.3")

    def test_join_refuses_aPluginSbomOfAnotherSpecVersionThanTheHost(self):
        newer = self.write_json("newer.json", sbom("lethenon-plugin", [component(*LETHENON, content=LETHENON_JAR)], spec="1.7"))
        zip_path = self.plugin_zip("lethenon-plugin-1.0.0.zip", "lethenon-plugin", {"lethenon-0.9.0.jar": LETHENON_JAR})

        self.refused(self.host, [(zip_path, newer)], "newer.json", "1.7", "1.6")

    def test_join_refuses_aHostSbomWithoutAMainComponent(self):
        document = sbom("mystic-crypt-ui", [component(*JACKSON)])
        del document["metadata"]["component"]
        path = self.write_json("nomain.json", document)

        self.refused(path, [self.checksum_zip], "nomain.json", "main component")

    def test_join_refuses_aCall_withoutPlugins(self):
        run = self.run_script("join", "--host", str(self.host), "--out", str(self.directory / "x.json"))

        self.assertEqual(2, run.returncode, run.stderr)
        self.assertIn("usage", run.stderr)


class CheckCase(JoinCase):
    """An installer's contents: the application jar, the plugin zips, and the SBOM joined from the inputs of JoinCase"""

    def setUp(self):
        super().setUp()
        self.app = self.application_jar([f"{g}:{n}={v}" for g, n, v in (JACKSON, BC_HOST)])
        self.sbom_file = self.directory / "mystic-crypt-ui-9.9-sbom.cdx.json"
        run, _ = self.join(self.host, [(self.lethenon_zip, self.lethenon_sbom), self.checksum_zip], out=self.sbom_file)
        self.assertEqual(0, run.returncode, run.stderr)

    def check(self, sbom_file=None, app=None, zips=None, version="9.9"):
        zips = zips if zips is not None else [self.lethenon_zip, self.checksum_zip]
        return self.run_script("check", str(sbom_file or self.sbom_file), "--version", version,
                               "--application-jar", str(app or self.app),
                               *[argument for path in zips for argument in ("--plugin", str(path))])


class TestCheck(CheckCase):

    def test_check_passes_whenTheSbomNamesExactlyWhatTheInstallerCarries(self):
        run = self.check()

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertIn("5 components", run.stdout)
        self.assertIn("2 plugins", run.stdout)

    def test_check_passes_whenTheHostResolvesAPlatform_whichNoJarCarries(self):
        host = self.write_json("host-with-platform.json", sbom(
            "mystic-crypt-ui", [component(*JACKSON), platform(*JACKSON_BOM), component(*BC_HOST)]))
        run, _ = self.join(host, [(self.lethenon_zip, self.lethenon_sbom), self.checksum_zip], out=self.sbom_file)
        self.assertEqual(0, run.returncode, run.stderr)

        run = self.check()

        self.assertEqual(0, run.returncode, run.stderr)

    def test_check_fails_whenTheApplicationJarCarriesAModuleTheSbomLacks(self):
        app = self.application_jar([f"{g}:{n}={v}" for g, n, v in (JACKSON, BC_HOST)] + ["org.example:extra=1.0"])

        run = self.check(app=app)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("org.example:extra:1.0", run.stderr)

    def test_check_fails_whenTheSbomNamesAModuleTheApplicationJarDoesNotCarry(self):
        app = self.application_jar([f"{g}:{n}={v}" for g, n, v in (JACKSON,)])

        run = self.check(app=app)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("org.bouncycastle:bcprov-jdk18on:1.87", run.stderr)

    def test_check_fails_whenTheSbomNamesAnotherVersionThanTheApplicationJarCarries(self):
        app = self.application_jar([f"{JACKSON[0]}:{JACKSON[1]}=2.22.4", f"{BC_HOST[0]}:{BC_HOST[1]}={BC_HOST[2]}"])

        run = self.check(app=app)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("jackson-core", run.stderr)

    def test_check_fails_whenAPluginZipCarriesAJarTheSbomDoesNotName(self):
        zip_path = self.plugin_zip("lethenon-plugin-1.0.0.zip", "lethenon-plugin",
                                   {"lethenon-0.9.0.jar": LETHENON_JAR, "sqlite-jdbc-3.53.0.0.jar": SQLITE_JAR,
                                    "qrcodegen-1.8.0.jar": QR_JAR, "extra-2.0.jar": b"e"})

        run = self.check(zips=[zip_path, self.checksum_zip])

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("extra-2.0.jar", run.stderr)

    def test_check_fails_whenTheSbomNamesAModuleNoZipCarriesAnymore(self):
        zip_path = self.plugin_zip("lethenon-plugin-1.0.0.zip", "lethenon-plugin",
                                   {"lethenon-0.9.0.jar": LETHENON_JAR, "sqlite-jdbc-3.53.0.0.jar": SQLITE_JAR})

        run = self.check(zips=[zip_path, self.checksum_zip])

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("qrcodegen", run.stderr)

    def test_check_fails_whenTheInstallerCarriesAPluginTheSbomDoesNotName(self):
        extra = self.plugin_zip("keygen-plugin-1.0.0.zip", "keygen-plugin")

        run = self.check(zips=[self.lethenon_zip, self.checksum_zip, extra])

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("keygen-plugin", run.stderr)

    def test_check_fails_whenTheSbomNamesAPluginTheInstallerDoesNotCarry(self):
        run = self.check(zips=[self.lethenon_zip])

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("checksum-plugin", run.stderr)

    def test_check_fails_whenTheApplicationJarListsNoModules(self):
        run = self.check(app=self.application_jar(None))

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn(RUNTIME_VERSIONS, run.stderr)

    def test_check_fails_whenTheSbomIsOfAnotherVersionThanTheOneChecked(self):
        document = json.loads(self.sbom_file.read_text(encoding="utf-8"))
        document["metadata"]["component"]["version"] = "0.0"
        path = self.write_json("renamed.cdx.json", document)

        run = self.check(sbom_file=path)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("0.0", run.stderr)
        self.assertIn("9.9", run.stderr)

    def test_check_fails_whenTheVersionAskedForIsNotTheSbomsOwn(self):
        run = self.check(version="9.8")

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("9.8", run.stderr)

    def test_check_fails_whenTheSbomDescribesAnotherApplication(self):
        document = json.loads(self.sbom_file.read_text(encoding="utf-8"))
        document["metadata"]["component"]["name"] = "other-application"
        path = self.write_json("other.cdx.json", document)

        run = self.check(sbom_file=path)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("other-application", run.stderr)

    def test_check_fails_whenTheComponentOfAPluginJarNamesNoSha256(self):
        document = json.loads(self.sbom_file.read_text(encoding="utf-8"))
        for entry in document["components"]:
            if entry["name"] == "sqlite-jdbc":
                del entry["hashes"]
        path = self.write_json("unhashed.cdx.json", document)

        run = self.check(sbom_file=path)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("sqlite-jdbc-3.53.0.0.jar", run.stderr)
        self.assertIn("SHA-256", run.stderr)

    def test_check_fails_whenAModuleIsNamedTwiceWithOtherHashes(self):
        document = json.loads(self.sbom_file.read_text(encoding="utf-8"))
        document["components"].append(component(*QR, content=b"another qrcodegen"))
        path = self.write_json("twice.cdx.json", document)

        run = self.check(sbom_file=path)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("qrcodegen", run.stderr)
        self.assertIn("more than once", run.stderr)

    def test_check_fails_whenTheSbomIsMissing(self):
        run = self.check(sbom_file=self.directory / "gone.cdx.json")

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("gone.cdx.json", run.stderr)

    def test_check_fails_whenTheSbomHasASpecVersionItDoesNotKnow(self):
        document = json.loads(self.sbom_file.read_text(encoding="utf-8"))
        document["specVersion"] = "2.0"
        path = self.write_json("future.cdx.json", document)

        run = self.check(sbom_file=path)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("2.0", run.stderr)


if __name__ == "__main__":
    unittest.main()
