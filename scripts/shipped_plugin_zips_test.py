#!/usr/bin/env python3
"""Tests for shipped-plugin-zips.py, which names the plugin zips the installer ships (#1614).

The refusals run on a small repository built in a temporary directory, an install.xml and the plugin.properties of the
plugins it names; two tests run on this repository itself, so that the list `make` signs, checks and describes is the
one install.xml and the descriptors give. The script is run as the Makefile runs it, in a subprocess with python3 -I,
and its exit code, standard output and standard error are read.

Run: python3 scripts/shipped_plugin_zips_test.py
"""

import os
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = ROOT / "scripts" / "shipped-plugin-zips.py"
# make is started by make in CI: nothing of the outer run may reach the inner one
OUTER_RUN = ("GRADLE_SLOT", "GRADLE_SLOT_RUNNER", "MAKEFLAGS", "MFLAGS", "MAKELEVEL", "MAKEOVERRIDES", "MAKEFILES",
             "TARGET")


def placeholder(plugin):
    return "@{" + plugin + ".version}"


def source(plugin, version=None):
    """The path install.xml names the zip of the plugin by: with the placeholder, or with the version written out"""
    return f"../plugins/{plugin}/build/plugin-dist/{plugin}-{version or placeholder(plugin)}.zip"


def entries(*sources):
    """The elements of install.xml that pack the zips, each with its signature beside it"""
    return "".join(f'<singlefile src="{path}" target="x"/>\n<singlefile src="{path}.asc" target="x.asc"/>\n'
                   for path in sources)


class ShippedPluginZipsTest(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.repository = Path(directory.name)
        self.installer(entries(source("alpha-plugin"), source("beta-plugin")))
        self.descriptor("alpha-plugin", "plugin.id=alpha-plugin\nplugin.version=1.2.0\n")
        self.descriptor("beta-plugin", "plugin.id=beta-plugin\nplugin.version=10.0.13\n")

    def installer(self, elements):
        path = self.repository / "src" / "main" / "izpack" / "install.xml"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(f"<pack>\n{elements}</pack>\n", encoding="utf-8")

    def descriptor(self, plugin, text):
        path = self.repository / "plugins" / plugin / "src" / "main" / "resources" / "plugin.properties"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def run_script(self, *arguments, directory=None):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *arguments], cwd=directory or self.repository,
                              capture_output=True, text=True, check=False)

    def refused(self, reason):
        answer = self.run_script()

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertEqual("", answer.stdout)
        self.assertIn(reason, answer.stderr)

    def test_everyZipIsNamedWithTheVersionOfItsOwnDescriptor(self):
        expected = ("plugins/alpha-plugin/build/plugin-dist/alpha-plugin-1.2.0.zip\n"
                    "plugins/beta-plugin/build/plugin-dist/beta-plugin-10.0.13.zip\n")

        for answer in (self.run_script(), self.run_script(str(self.repository), directory=ROOT)):
            self.assertEqual((0, expected, ""), (answer.returncode, answer.stdout, answer.stderr))

    def test_aZipNamedInAnyOtherForm_isRefused(self):
        for other in (source("beta-plugin", "10.0.13"), source("beta-plugin", placeholder("alpha-plugin")),
                      source("beta-plugin", placeholder("app")), "../elsewhere/beta-plugin-@{beta-plugin.version}.zip",
                      source("beta-plugin").replace("plugin-dist/beta", "plugin-dist/gamma")):
            with self.subTest(other=other):
                self.installer(entries(source("alpha-plugin"), other))

                self.refused(f"names the zip {other}, not ")

    def test_aZipInAnotherElementThanSinglefile_isReadToo(self):
        self.installer(entries(source("alpha-plugin")) + f'<file src="{source("beta-plugin", "1.0.0")}"/>\n')

        self.refused("beta-plugin-1.0.0.zip")

    def test_theSameZipTwice_isRefused(self):
        self.installer(entries(source("alpha-plugin"), source("alpha-plugin")))

        self.refused("names the zip of alpha-plugin twice")

    def test_anInstallerWithoutAPluginZip_isRefused(self):
        self.installer("")

        self.refused("names no plugin zip")

    def test_aRepositoryWithoutAnInstallerDefinition_isRefused(self):
        (self.repository / "src" / "main" / "izpack" / "install.xml").unlink()

        self.refused("install.xml cannot be read")

    def test_aPluginWithoutADescriptor_isRefused(self):
        self.installer(entries(source("alpha-plugin"), source("gamma-plugin")))

        self.refused("plugin.properties cannot be read")

    def test_aDescriptorThatDeclaresNoSingleSemanticVersion_isRefused(self):
        for declared in ("", "plugin.version=\n", "plugin.version=1.0\n", "plugin.version=1.0.0-SNAPSHOT\n",
                         "plugin.version=01.0.0\n", "plugin.version=1.0.0.0\n", "plugin.version=\u0661.0.0\n",
                         "plugin.version=1.0.0\nplugin.version=1.0.1\n", "#plugin.version=1.0.0\n"):
            with self.subTest(declared=declared):
                self.descriptor("beta-plugin", "plugin.id=beta-plugin\n" + declared)

                self.refused("not one version MAJOR.MINOR.PATCH")

    def test_thisRepository_namesOneZipForEachPluginTheMakefileBuilds_exceptTheMenuDesigner(self):
        built = re.search(r"^plugins: ((?:plugin-[a-z0-9-]+ ?)+)", (ROOT / "Makefile").read_text(encoding="utf-8"),
                          re.M).group(1).split()

        answer = self.run_script(directory=ROOT)

        self.assertEqual(0, answer.returncode, answer.stderr)
        self.assertEqual(sorted(f"{target.removeprefix('plugin-')}-plugin" for target in built
                                if target != "plugin-menu-designer"),
                         sorted(line.split("/")[1] for line in answer.stdout.splitlines()))

    def test_make_takesItsListFromTheScript(self):
        environment = {name: value for name, value in os.environ.items() if name not in OUTER_RUN}
        environment["LC_ALL"] = "C"

        database = subprocess.run(["make", "-pRrq"], cwd=ROOT, env=environment, capture_output=True, text=True,
                                  check=False).stdout

        listed = re.search(r"^SHIPPED_PLUGIN_ZIPS := (.*)$", database, re.M)
        self.assertIsNotNone(listed, "the Makefile sets SHIPPED_PLUGIN_ZIPS")
        self.assertEqual(self.run_script(directory=ROOT).stdout.split(), listed.group(1).split())


if __name__ == "__main__":
    unittest.main(verbosity=2)
