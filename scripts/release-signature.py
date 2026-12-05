"""Checks the OpenPGP signature of a release file against the release key (#1108).

  release-signature.py verify <file> <signature> <primary fingerprint> [--key-file <file>]

The signature passes when gpg finds it good and it was made by the key with the given primary fingerprint or by one of
that key's subkeys. The key is read from --key-file, or else fetched from keys.openpgp.org by its fingerprint, the way
a user who follows SECURITY.md gets it. Either way it goes into a temporary GnuPG home, so neither the caller's key
ring nor its trust settings take part. The fingerprint may be written as the documents show it, in groups of four and
in either case.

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
USAGE = "usage: release-signature.py verify <file> <signature> <primary fingerprint> [--key-file <file>]"


def parse(arguments):
    """The file, the signature, the fingerprint and the key file of the call, or the exit with code 2"""
    if len(arguments) not in (4, 6) or arguments[0] != "verify" or (len(arguments) == 6 and arguments[4] != "--key-file"):
        print(USAGE, file=sys.stderr)
        sys.exit(2)
    fingerprint = re.sub(r"\s+", "", arguments[3]).upper()
    if not re.fullmatch("[0-9A-F]{40}", fingerprint):
        print(f"release-signature: '{arguments[3]}' is not a fingerprint of 40 hex digits", file=sys.stderr)
        sys.exit(2)
    return arguments[1], arguments[2], fingerprint, arguments[5] if len(arguments) == 6 else None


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


def verdict(returncode, status, fingerprint):
    """The line to print for a good signature by the release key, or the exit with the reason"""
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
    key, date = valid[0][1], valid[0][2]
    return f"signed on {date} by {key}, a key of the release key {fingerprint}"


def main(arguments):
    release, signature, fingerprint, key_file = parse(arguments)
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
        print(verdict(*status_of(home, release, signature), fingerprint))
    finally:
        subprocess.run(["gpgconf", "--homedir", home, "--kill", "all"], capture_output=True)
        shutil.rmtree(home, ignore_errors=True)


if __name__ == "__main__":
    main(sys.argv[1:])
