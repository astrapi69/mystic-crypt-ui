#!/usr/bin/env python3
"""Tests for check-plugin-boundary.py, the check of what the plugins use of the host beside the plugin API (#1092).

A host, a library and the classes of some plugins are compiled once with javac, and each test packs from them the host
jar and the plugin zips it needs, laid out as the plugin builds leave them. The script is run as the Makefile runs it,
in a subprocess with python3 -I, and its exit code, standard output and standard error are read.

Run: python3 scripts/check_plugin_boundary_test.py
"""

import os
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "check-plugin-boundary.py"
BASE = "io.github.astrapi69.mystic.crypt"
HOST = {"plugin.api.Menu": "public interface Menu { String title(); }",
        "ui.form.ToolForm": "public class ToolForm { public static class Row { public int height; } }",
        "write.OwnersFile": "public class OwnersFile { public static void create() { } }"}
LIBRARY = {"key.Signer": "public class Signer { public static void sign() { } }"}
PLUGIN = {"plugin.a.OnlyTheApi": f"class OnlyTheApi implements {BASE}.plugin.api.Menu {{ public String title() {{ return "
                                 f"\"{BASE}.ui.form.ToolForm\"; }} }}",
          "plugin.a.WithAForm": f"class WithAForm {{ {BASE}.ui.form.ToolForm form; }}",
          "plugin.a.WithARow": f"class WithARow {{ int height({BASE}.ui.form.ToolForm.Row row) {{ return row.height; }} }}",
          "plugin.a.WithAFile": f"class WithAFile {{ void write() {{ {BASE}.write.OwnersFile.create(); }} }}",
          "plugin.a.WithTheLibrary": f"class WithTheLibrary {{ void sign() {{ {BASE}.key.Signer.sign(); }} }}"}


def tool(name):
    home = os.environ.get("JAVA_HOME")
    return str(Path(home) / "bin" / name) if home else name


def class_files(classes, names):
    """The compiled files of the named classes, their nested ones included, by the entry name they have in a jar"""
    entries = {}
    for name in names:
        path = classes / Path(*f"{BASE}.{name}".split("."))
        for file in [path.with_suffix(".class"), *path.parent.glob(path.name + "$*.class")]:
            entries[file.relative_to(classes).as_posix()] = file.read_bytes()
    return entries


def archive(path, entries):
    path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(path, "w") as target:
        for name, content in entries.items():
            target.writestr(name, content)
    return path


class CheckPluginBoundaryTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        directory = tempfile.TemporaryDirectory()
        cls.addClassCleanup(directory.cleanup)
        sources = Path(directory.name) / "sources"
        cls.classes = Path(directory.name) / "classes"
        files = []
        for name, body in {**HOST, **LIBRARY, **PLUGIN}.items():
            package, _, simple = f"{BASE}.{name}".rpartition(".")
            file = sources / Path(*package.split(".")) / f"{simple}.java"
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(f"package {package};\n{body}\n", encoding="utf-8")
            files.append(str(file))
        subprocess.run([tool("javac"), "-d", str(cls.classes), *files], check=True, capture_output=True)

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.directory = Path(directory.name)
        self.plugins = self.directory / "plugins"
        self.host = archive(self.directory / "host.jar", class_files(self.classes, HOST))

    def plugin(self, plugin, *names, libraries=None, zip_name=None):
        """A plugin's directory with the zip its build leaves there, holding the named classes and jars"""
        (self.plugins / plugin).mkdir(parents=True, exist_ok=True)
        (self.plugins / plugin / "build.gradle").write_text("")
        entries = {"plugin.properties": f"plugin.id={plugin}\nplugin.version=1.0.0\n"}
        entries.update({f"classes/{name}": content for name, content in class_files(self.classes, names).items()})
        for library, classes_of_library in (libraries or {}).items():
            jar = archive(self.directory / library, class_files(self.classes, classes_of_library))
            entries[f"lib/{library}"] = jar.read_bytes()
        archive(self.plugins / plugin / "build" / "plugin-dist" / (zip_name or f"{plugin}-1.0.0.zip"), entries)

    def check(self, *lines, host=None):
        (self.plugins / "host-classes.txt").write_text("".join(f"{line}\n" for line in lines), encoding="utf-8")
        return self.run_script(str(host or self.host), str(self.plugins))

    def run_script(self, *arguments):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *arguments], capture_output=True, text=True,
                              check=False)

    def assert_passes(self, answer, *lines):
        self.assertEqual(0, answer.returncode, answer.stdout + answer.stderr)
        self.assertEqual(list(lines), answer.stdout.splitlines())

    def assert_refuses(self, answer, *parts):
        self.assertEqual(1, answer.returncode, answer.stdout + answer.stderr)
        for part in parts:
            self.assertIn(part, answer.stdout + answer.stderr)

    def test_a_plugin_that_uses_the_api_and_libraries_passes(self):
        self.plugin("a-plugin", "plugin.a.OnlyTheApi", "plugin.a.WithTheLibrary")

        self.assert_passes(self.check(), "a-plugin: only the plugin API",
                           "1 plugins read, 0 uses of host classes outside the plugin API, all of them listed")

    def test_a_listed_use_passes_and_is_counted(self):
        self.plugin("a-plugin", "plugin.a.WithAForm", "plugin.a.WithAFile")
        self.plugin("b-plugin", "plugin.a.OnlyTheApi")

        self.assert_passes(self.check("# a comment", "", "a-plugin ui.form.ToolForm", "a-plugin write.OwnersFile"),
                           "a-plugin: 2 host classes outside the plugin API", "b-plugin: only the plugin API",
                           "2 plugins read, 2 uses of host classes outside the plugin API, all of them listed")

    def test_a_use_that_is_not_listed_is_refused_and_named(self):
        self.plugin("a-plugin", "plugin.a.WithAForm", "plugin.a.WithAFile")

        self.assert_refuses(self.check("a-plugin write.OwnersFile"), "a-plugin: uses ui.form.ToolForm of the host",
                            "outside the plugin API")

    def test_a_nested_class_counts_as_its_outer_class(self):
        self.plugin("a-plugin", "plugin.a.WithARow")

        self.assert_refuses(self.check(), "a-plugin: uses ui.form.ToolForm of the host")
        self.assert_passes(self.check("a-plugin ui.form.ToolForm"), "a-plugin: 1 host classes outside the plugin API",
                           "1 plugins read, 1 uses of host classes outside the plugin API, all of them listed")

    def test_a_use_by_another_plugin_does_not_cover_this_one(self):
        self.plugin("a-plugin", "plugin.a.WithAForm")
        self.plugin("b-plugin", "plugin.a.WithAForm")

        self.assert_refuses(self.check("a-plugin ui.form.ToolForm"), "b-plugin: uses ui.form.ToolForm of the host")

    def test_a_listed_use_that_is_gone_is_refused_so_the_list_only_gets_shorter(self):
        self.plugin("a-plugin", "plugin.a.OnlyTheApi")

        self.assert_refuses(self.check("a-plugin ui.form.ToolForm"),
                            "a-plugin: no longer uses ui.form.ToolForm, take the line out of")

    def test_a_line_of_a_plugin_that_does_not_exist_is_refused(self):
        self.plugin("a-plugin", "plugin.a.OnlyTheApi")

        self.assert_refuses(self.check("old-plugin ui.form.ToolForm"), "names old-plugin, which is no plugin here")

    def test_a_jar_inside_the_zip_is_read_as_well(self):
        self.plugin("a-plugin", "plugin.a.OnlyTheApi", libraries={"wizard.jar": ["plugin.a.WithAFile"]})

        self.assert_refuses(self.check(), "a-plugin: uses write.OwnersFile of the host")

    def test_a_copy_of_a_host_class_in_the_zip_is_refused(self):
        for name, contents in {"in its classes": {"names": ["write.OwnersFile"]},
                               "in a jar it brings": {"names": [], "libraries": {"old.jar": ["write.OwnersFile"]}}}.items():
            with self.subTest(name):
                self.plugin("a-plugin", "plugin.a.WithAFile", *contents["names"], libraries=contents.get("libraries"))

                self.assert_refuses(self.check("a-plugin write.OwnersFile"),
                                    "a-plugin: brings a copy of the host's write.OwnersFile")

    def test_an_exempt_plugin_passes_with_its_reason_and_only_with_one(self):
        self.plugin("a-plugin", "plugin.a.WithAForm")

        self.assert_passes(self.check("a-plugin * # edits the menus of the host"),
                           "a-plugin: exempt, uses 1 host classes outside the plugin API: edits the menus of the host",
                           "1 plugins read, 0 uses of host classes outside the plugin API, all of them listed")
        self.assert_refuses(self.check("a-plugin *"), "exempts a-plugin without a reason")

    def test_every_plugin_is_judged_before_the_check_fails(self):
        self.plugin("a-plugin", "plugin.a.WithAForm")
        self.plugin("b-plugin", "plugin.a.WithAFile")

        self.assert_refuses(self.check(), "a-plugin: uses ui.form.ToolForm", "b-plugin: uses write.OwnersFile")

    def test_a_plugin_without_exactly_one_zip_is_a_failure(self):
        self.plugin("a-plugin", "plugin.a.OnlyTheApi")
        (self.plugins / "b-plugin").mkdir()
        (self.plugins / "b-plugin" / "build.gradle").write_text("")
        self.assert_refuses(self.check(), "b-plugin has 0 zips in", "make plugins")

        self.plugin("b-plugin", "plugin.a.OnlyTheApi")
        self.plugin("b-plugin", "plugin.a.OnlyTheApi", zip_name="b-plugin-0.9.0.zip")
        self.assert_refuses(self.check(), "b-plugin has 2 zips in")

    def test_nothing_to_read_is_a_failure(self):
        self.plugins.mkdir()

        self.assert_refuses(self.check(), "no plugin in")

    def test_a_zip_without_classes_or_that_cannot_be_read_is_a_failure(self):
        self.plugin("a-plugin")
        self.assert_refuses(self.check(), "holds no class")

        (self.plugins / "a-plugin" / "build" / "plugin-dist" / "a-plugin-1.0.0.zip").write_bytes(b"no zip")
        self.assert_refuses(self.check(), "cannot be read as a zip archive")

    def test_a_host_jar_without_the_plugin_api_or_that_is_missing_is_a_failure(self):
        self.plugin("a-plugin", "plugin.a.WithAForm")
        other = archive(self.directory / "other.jar", class_files(self.classes, LIBRARY))

        self.assert_refuses(self.check(host=other), "holds no class of the plugin API")
        self.assert_refuses(self.check(host=self.directory / "missing.jar"), "missing.jar cannot be read")

    def test_a_line_in_another_form_or_twice_there_is_a_failure(self):
        self.plugin("a-plugin", "plugin.a.WithAForm")

        self.assert_refuses(self.check("a-plugin"), "line 1 of")
        self.assert_refuses(self.check("a-plugin ui.form.ToolForm", "a-plugin ui.form.ToolForm"), "line 2 of",
                            "a second time")

    def test_a_call_in_another_form_is_a_failure(self):
        for arguments in ((), ("host.jar",), ("host.jar", "plugins", "more")):
            with self.subTest(arguments):
                self.assertEqual(1, self.run_script(*arguments).returncode)


if __name__ == "__main__":
    unittest.main()
