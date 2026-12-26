#!/usr/bin/env python3
"""Signs the shipped plugin zips with the plugin signing subkey, and checks that each carries its signature (#1093).

  plugin-zip-signatures.py pins [--pins <file>]
      fails while the plugin signing subkey is not set
  plugin-zip-signatures.py sign --java <java> --application <jar> [--pins <file>] <zip>...
      writes <zip>.asc for each zip with the application's own `sign-openpgp`, started once for all of them, so the
      passphrase is asked for once (#1447). It signs with exactly the plugin signing subkey and no other key of the
      release key, read from the GnuPG home gpg uses (GNUPGHOME, or ~/.gnupg) without gpg. The process that holds the
      passphrase and the key is started as the application starts its own signing process: without an attach mechanism,
      without a core dump, without a plugin, and it refuses to read the passphrase when a protection is missing. The
      passphrase is typed in the terminal; without one it is the first line of standard input. Only the maintainer runs
      it (make sign-plugin-zips), on the machine that holds the subkey
  plugin-zip-signatures.py check [--pins <file>] [--key-file <file>] <zip>...
      fails unless every zip has a .asc that is a good signature by exactly that subkey of the release key, checked
      with release-signature.py (beside this script); names every zip that fails, not only the first. The public key comes from
      the key file, or else from keys.openpgp.org

The two fingerprints are read from verify-installer.sh (beside this script) (release_key and plugin_subkey), the one place the
release steps pin them (the application pins the plugin subkey in PluginTrust), or from the file --pins names, which the
tests use with throwaway keys. While plugin_subkey is the all-zero
placeholder, everything but a call without zips refuses (fail closed).

Run it with python3 -I.
"""
import os
import re
import subprocess
import sys
import tempfile

SCRIPTS = os.path.dirname(os.path.abspath(__file__))
PINS = os.path.join(SCRIPTS, "verify-installer.sh")
PLACEHOLDER = "0" * 40
INSTALL_XML = os.path.join(os.path.dirname(SCRIPTS), "src", "main", "izpack", "install.xml")
ZIP_ENTRY = re.compile(r'\ssrc="[^"]*\.zip"')
MAIN_CLASS = "io.github.astrapi69.mystic.crypt.StartMysticCryptApplication"
# what HardenedChildCommand.java gives the process the application signs a file in, kept equal by
# plugin_zip_signatures_test.py: the JVM options, and the variables that would bring foreign code into the process
PROTECTIONS = ["-XX:+DisableAttachMechanism", "-XX:-CreateCoredumpOnCrash", "--enable-native-access=ALL-UNNAMED",
               "-Dmystic.crypt.ui.cli.hardened=true"]
CODE_LOADING_VARIABLES = {"JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH", "LD_PRELOAD",
                          "LD_AUDIT", "DYLD_INSERT_LIBRARIES"}
USAGE = ("usage: plugin-zip-signatures.py pins [--pins <file>] | sign --java <java> --application <jar> [--pins <file>] "
         "[--install-xml <file>] <zip>... "
         "| check [--pins <file>] [--key-file <file>] [--install-xml <file>] <zip>...")


ALLOWED_OPTIONS = {"pins": ("--pins", "--install-xml"),
                   "sign": ("--java", "--application", "--pins", "--install-xml"),
                   "check": ("--pins", "--key-file", "--install-xml")}


def pinned(text, name):
    """The 40 hex digits the script pins under the name"""
    found = re.findall(rf'^{name}="([0-9A-Fa-f]{{40}})"', text, re.MULTILINE)
    if len(found) != 1:
        sys.exit(f"plugin-zip-signatures: {name} is not pinned exactly once in the pins file")
    return found[0].upper()


def pins_of(path):
    """The release key and the plugin signing subkey, or the exit while the subkey is the placeholder"""
    try:
        with open(path, encoding="utf-8") as source:
            text = source.read()
    except OSError as error:
        sys.exit(f"plugin-zip-signatures: the pins file cannot be read: {error}")
    release, subkey = pinned(text, "release_key"), pinned(text, "plugin_subkey")
    if subkey == PLACEHOLDER:
        sys.exit(f"plugin-zip-signatures: the plugin signing subkey is not set in {path}: make it, publish it and "
                 "write its fingerprint there first")
    return release, subkey


def every_zip_is_listed(install_xml, zips):
    """Exits unless the installer definition names exactly as many plugin zips as the call lists. The list comes from a
    pattern over the zip names, so an entry of another name shape would otherwise be neither signed nor checked"""
    try:
        with open(install_xml, encoding="utf-8") as source:
            named = len(ZIP_ENTRY.findall(source.read()))
    except OSError as error:
        sys.exit(f"plugin-zip-signatures: the installer definition cannot be read: {error}")
    if named != len(zips):
        sys.exit(f"plugin-zip-signatures: install.xml names {named} plugin zips, but {len(zips)} were listed to "
                 "sign or check: an entry whose name the list's pattern does not match would ship unchecked")


def options_of(arguments, allowed):
    """The options in front of the zips, each at most once with its value, and the zips after them"""
    options = {}
    while arguments and arguments[0].startswith("--"):
        if arguments[0] not in allowed or arguments[0] in options or len(arguments) < 2:
            sys.exit(USAGE)
        options[arguments[0]] = arguments[1]
        arguments = arguments[2:]
    return options, arguments


def gnupg_home():
    """The GnuPG home gpg uses"""
    return os.environ.get("GNUPGHOME") or os.path.join(os.path.expanduser("~"), ".gnupg")


def signing_command(java, application, subkey, zips, crash_directory):
    """The application's own command line, protected as the process it signs a file in itself"""
    command = [java, *PROTECTIONS, "-XX:ErrorFile=" + os.path.join(crash_directory, "hs_err_pid%p.log"), "-cp",
               application, MAIN_CLASS, "--cli", "sign-openpgp"]
    for zipped in zips:
        command += ["--in", zipped]
    command += ["--gnupg-home", gnupg_home(), "--key", subkey]
    return command if sys.stdin.isatty() else command + ["--passphrase-stdin"]


def sign(java, application, subkey, zips):
    if not java or not application:
        sys.exit("plugin-zip-signatures: sign needs --java <java> and --application <the application's runnable jar>")
    # a class path of several entries, as the unit suite gives it, may name directories that do not exist
    if os.pathsep not in application and not os.path.isfile(application):
        sys.exit(f"plugin-zip-signatures: no application at {application}: make all-dependencies-jar builds it")
    for zipped in zips:
        if not os.path.isfile(zipped):
            sys.exit(f"plugin-zip-signatures: no plugin zip at {zipped}")
    environment = {name: value for name, value in os.environ.items() if name.upper() not in CODE_LOADING_VARIABLES}
    with tempfile.TemporaryDirectory() as crash_directory:
        run = subprocess.run(signing_command(java, application, subkey, zips, crash_directory), env=environment)
    if run.returncode != 0:
        sys.exit(f"plugin-zip-signatures: not every plugin zip was signed: the application ended with exit code "
                 f"{run.returncode}, its reason is above")
    print(f"{len(zips)} plugin zips signed with the plugin signing subkey {subkey}")


def check(release, subkey, key_file, zips):
    failures = []
    for zipped in zips:
        signature = zipped + ".asc"
        if not os.path.isfile(zipped):
            failures.append(f"{zipped}: no plugin zip")
        elif not os.path.isfile(signature):
            failures.append(f"{zipped}: no signature file {os.path.basename(signature)} beside the zip")
        else:
            command = ["python3", "-I", os.path.join(SCRIPTS, "release-signature.py"), "verify", zipped, signature,
                       release, "--subkey", subkey]
            if key_file:
                command += ["--key-file", key_file]
            run = subprocess.run(command, capture_output=True, text=True)
            if run.returncode != 0:
                reason = (run.stderr.strip().splitlines() or ["no good signature"])[-1]
                failures.append(f"{zipped}: {reason}")
    if failures:
        sys.exit("plugin-zip-signatures: " + str(len(failures)) + " of " + str(len(zips))
                 + " plugin zips without a good signature by the plugin signing subkey:\n  " + "\n  ".join(failures))
    print(f"{len(zips)} plugin zips, each with a good signature by the plugin signing subkey {subkey}")


def main(arguments):
    if not arguments or arguments[0] not in ALLOWED_OPTIONS:
        sys.exit(USAGE)
    command = arguments[0]
    options, zips = options_of(arguments[1:], ALLOWED_OPTIONS[command])
    release, subkey = pins_of(options.get("--pins", PINS))
    if command == "pins":
        if zips:
            sys.exit(USAGE)
        print(f"the plugin signing subkey is {subkey}")
        return
    if not zips:
        sys.exit("plugin-zip-signatures: no plugin zip given, so there is nothing to " + command)
    every_zip_is_listed(options.get("--install-xml", INSTALL_XML), zips)
    if command == "sign":
        sign(options.get("--java"), options.get("--application"), subkey, zips)
    else:
        check(release, subkey, options.get("--key-file"), zips)


if __name__ == "__main__":
    main(sys.argv[1:])
