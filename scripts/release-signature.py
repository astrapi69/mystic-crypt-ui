"""Checks the OpenPGP signature of a release file against the release key (#1108).

  release-signature.py verify <file> <signature> <primary fingerprint> [--key-file <file>] [--subkey <fingerprint>]

The signature passes when gpg finds it good and it was made by the key with the given primary fingerprint or by one of
that key's subkeys; with --subkey, only when it was made by exactly that subkey, so that a signature by another subkey
of the same key (the plugin signing subkey, #1093) or by the primary key itself fails. The key is read from
--key-file, or else fetched from keys.openpgp.org by its fingerprint, the way a user who follows SECURITY.md gets it.
Either way it goes into a temporary GnuPG home, so neither the caller's key ring nor its trust settings take part. A
fingerprint may be written as the documents show it, in groups of four and in either case.

On success it prints which key signed, and when. Otherwise it exits 1 with the reason on standard error, or 2 when the
call itself is wrong. Run it with python3 -I.
"""
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.request

KEY_SERVER = "https://keys.openpgp.org/vks/v1/by-fingerprint/"
USAGE = ("usage: release-signature.py verify <file> <signature> <primary fingerprint> [--key-file <file>]"
         " [--subkey <fingerprint>]")


def wrong_call(message=USAGE):
    """Prints the message and exits with code 2"""
    print(message, file=sys.stderr)
    sys.exit(2)


def fingerprint_of(written):
    """The fingerprint as gpg prints it, from the form the documents show, or the exit with code 2"""
    fingerprint = re.sub(r"\s+", "", written).upper()
    if not re.fullmatch("[0-9A-F]{40}", fingerprint):
        wrong_call(f"release-signature: '{written}' is not a fingerprint of 40 hex digits")
    return fingerprint


def options_of(arguments):
    """The options after the three positional arguments, each at most once and with its value, or the exit with code 2"""
    if len(arguments) % 2:
        wrong_call()
    options = {}
    for name, value in zip(arguments[::2], arguments[1::2]):
        if name not in ("--key-file", "--subkey") or name in options:
            wrong_call()
        options[name] = value
    return options


def parse(arguments):
    """The file, the signature, the fingerprint, the key file and the signing subkey of the call, or the exit with
    code 2"""
    if len(arguments) < 4 or arguments[0] != "verify":
        wrong_call()
    options = options_of(arguments[4:])
    subkey = options.get("--subkey")
    return (arguments[1], arguments[2], fingerprint_of(arguments[3]), options.get("--key-file"),
            fingerprint_of(subkey) if subkey is not None else None)


def gpg(home, *arguments, stdin=None):
    """Runs gpg in the temporary home, without a terminal"""
    return subprocess.run(["gpg", "--homedir", home, "--batch", "--no-tty", *arguments], input=stdin,
                          capture_output=True)


def public_key(fingerprint, key_file):
    """The armored public key, from the key file or from the key server"""
    if key_file:
        with open(key_file, "rb") as source:
            return source.read()
    try:
        with urllib.request.urlopen(KEY_SERVER + fingerprint, timeout=30) as answer:
            return answer.read()
    except OSError as error:
        sys.exit(f"release-signature: the key {fingerprint} cannot be fetched from keys.openpgp.org: {error}")


def has_key(home, fingerprint):
    """Whether the temporary home holds a key with the given primary fingerprint"""
    listing = gpg(home, "--with-colons", "--fingerprint", "--list-keys", fingerprint).stdout.decode()
    lines = listing.splitlines()
    return any(line.startswith("pub:") and index + 1 < len(lines) and lines[index + 1].split(":")[9] == fingerprint
               for index, line in enumerate(lines))


def status_of(home, release, signature):
    """The [GNUPG:] status lines of gpg --verify, each as its list of fields"""
    answer = gpg(home, "--status-fd", "1", "--verify", signature, release)
    return answer.returncode, [line.split()[1:] for line in answer.stdout.decode(errors="replace").splitlines()
                               if line.startswith("[GNUPG:] ")]


def verdict(returncode, status, fingerprint, subkey=None):
    """The line to print for a good signature by the release key, and by the named subkey when one is named, or the
    exit with the reason"""
    bad = [fields for fields in status if fields[0] in ("BADSIG", "ERRSIG", "EXPKEYSIG", "REVKEYSIG", "EXPSIG")]
    if bad:
        sys.exit(f"release-signature: bad signature: {' '.join(bad[0])}")
    # VALIDSIG <key> <date> <timestamp> <expires> <version> <reserved> <key algorithm> <hash algorithm> <class> <primary>
    valid = [fields for fields in status if fields[0] == "VALIDSIG" and len(fields) >= 11]
    if returncode != 0 or not valid:
        sys.exit(f"release-signature: no good signature (gpg exit {returncode})")
    foreign = [fields[10] for fields in valid if fields[10] != fingerprint]
    if foreign:
        sys.exit(f"release-signature: signed by the key {foreign[0]}, not by the release key {fingerprint}")
    other = [fields[1] for fields in valid if subkey is not None and fields[1] != subkey]
    if other:
        sys.exit(f"release-signature: signed by the key {other[0]} of the release key {fingerprint}, not by its "
                 f"signing subkey {subkey}")
    key, date = valid[0][1], valid[0][2]
    return f"signed on {date} by {key}, a key of the release key {fingerprint}"


def main(arguments):
    release, signature, fingerprint, key_file, subkey = parse(arguments)
    for path, what in ((release, "file"), (signature, "signature")):
        if not os.path.isfile(path):
            sys.exit(f"release-signature: no {what} at {path}")
    home = tempfile.mkdtemp(prefix="release-signature-")
    try:
        os.chmod(home, 0o700)
        gpg(home, "--import", stdin=public_key(fingerprint, key_file))
        if not has_key(home, fingerprint):
            source = key_file or "keys.openpgp.org"
            sys.exit(f"release-signature: what {source} gave holds no key with the fingerprint {fingerprint}")
        print(verdict(*status_of(home, release, signature), fingerprint, subkey))
    finally:
        subprocess.run(["gpgconf", "--homedir", home, "--kill", "all"], capture_output=True)
        shutil.rmtree(home, ignore_errors=True)


if __name__ == "__main__":
    main(sys.argv[1:])
