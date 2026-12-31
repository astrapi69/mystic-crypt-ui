# Security Policy

`mystic-crypt-ui` is a desktop password manager. It holds a vault of credentials
behind a master password, puts secrets on the system clipboard, and loads
plugins from a directory on the user's machine. A defect here can expose data
its owner believes is locked away, so the reporting path below is deliberately
not the public issue tracker.

## Supported Versions

Only the current minor line receives security fixes. This is a single-maintainer
project, and supporting several lines at once is a promise it could not keep.

The table names **lines, not releases**. A fix always lands in a new release of
the supported line, so a patch release does not change what is supported here -
`8.2` and `8.3` are the same row. The table is revised when a line ends, not
when a version number moves.

| Version | Supported          | Required JDK                             |
|---------|--------------------|------------------------------------------|
| 8.x     | :white_check_mark: | 25 and above (8.0 was still built for 17) |
| 7.x     | :x:                | 17 and above                             |
| 6.1.x   | :x:                | 11 and above                             |
| <= 5.4  | :x:                | 8 and above                              |

If you are on an older line, the fix for a reported vulnerability will be an
upgrade to the current one rather than a backport.

## Reporting a Vulnerability

**Do not open a public issue.** Use GitHub's private vulnerability reporting,
which is enabled on this repository:

[Report a vulnerability](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/new)

That keeps the report between you and the maintainer until a fix exists, and it
creates the draft advisory a CVE can later be issued from.

Please include, as far as you can:

- the version you found it in, and whether the current release is affected
- whether it is reachable through the graphical application, the `--cli` mode, or
  an installed plugin
- what an attacker gains - reading a vault without the master password, keeping
  access after the workspace is locked, recovering a secret from the clipboard or
  from a file the application wrote, and so on
- a way to reproduce it: a failing test is ideal, since this project fixes bugs
  test-first and yours would become the regression guard

Never attach a real vault, a real keystore, or a real password to a report. If a
sample is needed, create one with throwaway data.

### What happens next

This is a spare-time project, so no response time is promised that could not be
met. What is promised instead:

- a reply acknowledging the report, and whether it is reproducible
- if it is: a fix on the current line, a release, and an advisory crediting you
  unless you prefer otherwise
- if it is not, or it turns out to be intended behaviour: an explanation of why,
  rather than silence

### Defects found by the maintainer

A security defect that is found from the inside - during development, a review,
or an audit of this project's own code - is tracked in a public issue like any
other bug, because that is where its fix, its regression test and its discussion
already live. What the private path exists for is a report from outside, which
must not be public before a fix exists.

One internal finding takes the private path as well: one whose details would
describe a path that is still open in every published release. A public issue
would hand that path to anyone before a single user could update. Such a finding
is tracked in a draft advisory, fixed in the advisory's private fork, and becomes
public with the release that carries the fix.

Both paths end in the same place: once the fixed release is out, the defect gets
a published advisory naming the affected versions and the fixed one. The
advisory follows the release, never precedes it.

The first defect handled this way is
[#237](https://github.com/astrapi69/mystic-crypt-ui/issues/237) (locking the
workspace left the decrypted vault on screen), found internally on 2026-09-07.
The second is [#617](https://github.com/astrapi69/mystic-crypt-ui/issues/617):
every installer from 7 to 8.10 carried commons-beanutils 1.9.4 (CVE-2025-48734),
fixed in 8.11, advisory
[GHSA-9m97-3xjj-4gwm](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-9m97-3xjj-4gwm).
The first internal finding kept private is
[GHSA-w87j-p568-fr6v](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-w87j-p568-fr6v):
up to 8.11, opening a vault and importing an obfuscation rule table built every
type of this project's libraries that the file named. It was found on
2026-10-22 while #617 was examined, and fixed in 8.12.
The second is
[GHSA-xp4c-rpcx-hw5c](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-xp4c-rpcx-hw5c):
up to 8.12, opening a vault with a key file read the vault file with Java
serialization, without a filter, in the library mystic-crypt
([GHSA-87j9-xjf5-f387](https://github.com/astrapi69/mystic-crypt/security/advisories/GHSA-87j9-xjf5-f387)).
Both drafts were opened on 2026-10-29, and the fix shipped the same day in
mystic-crypt 13.8 and in 8.13.
The third is
[GHSA-qxx5-r8qx-vj98](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-qxx5-r8qx-vj98):
before 8.11, "Generate password" drew its characters from randomizer, whose default
generator was seeded with the current time in milliseconds before randomizer 10.5
([GHSA-395w-fmf5-xfj3](https://github.com/astrapi69/randomizer/security/advisories/GHSA-395w-fmf5-xfj3);
in the library, [GHSA-rmpr-hqmh-r8gp](https://github.com/astrapi69/mystic-crypt/security/advisories/GHSA-rmpr-hqmh-r8gp)).
It was found on 2026-10-30, after 8.11 had already shipped randomizer 10.6, so the
advisory was published the same day; it says which passwords to replace.
The fourth to the sixth were kept private until 8.15 shipped, and published with it on
2026-11-18:
[GHSA-7qfp-94gw-vp62](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-7qfp-94gw-vp62):
from 8.1.1 to 8.14, the "Properties" tab showed protected values, such as stored wallet
words, in clear (drafted on 2026-11-07);
[GHSA-px49-m539-22h8](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-px49-m539-22h8):
from 8.1.1 to 8.14, unlocking asked only for the master password, also for a database
opened with a master password and a key file (drafted on 2026-11-12);
[GHSA-f4g8-6wjr-5hch](https://github.com/astrapi69/mystic-crypt-ui/security/advisories/GHSA-f4g8-6wjr-5hch):
from 8.12 to 8.14, the database and rule table readers admitted more types than those
files hold (drafted on 2026-11-14).

## Two things specific to this application

### Plugins run with the application's own rights

Features ship as internal plugins, and the application loads them from its
installation directory; plugins the user installs are loaded from a plugin
directory in the user's configuration directory. A plugin runs in the same process as the vault:
there is no sandbox between them.

**Plugin zips are checked for their origin, from 8.19 on.** The application
loads a plugin zip only when a detached signature `<zip>.asc` beside it was made
by the plugin signing subkey of the release key (below), or when the user
accepted exactly that zip, by its SHA-256, in the dialog of the plugin settings.
Any other zip is neither unpacked nor loaded, and the plugin settings say why;
this holds for a zip installed from the plugin settings, for one that lies in
the plugin directory when the application starts, and for the zips the
installer lays down, which are signed. For those only the signature counts, not
an acceptance, and a zip in the plugin directory never takes the place of a
plugin the application ships. The certificate is embedded in the
application, so the check does not depend on a key server.

**Known limits, tracked in public**
([#1093](https://github.com/astrapi69/mystic-crypt-ui/issues/1093)). A process
that can already write to the user's configuration directory runs as the user:
it can record an acceptance as well as copy a zip, so the check keeps a zip the
maintainer did not make from running by accident, it does not stop such a
process. An older signed zip copied into the plugin directory loads as it is;
only Install from Zip asks before replacing a loaded plugin with an older
version. A revocation of the plugin signing subkey reaches an installation only
with a new release, since the certificate is embedded. Its expiry, and a
revocation as superseded or retired, count from their date on: whoever still
held the subkey could date a signature before it, and it would count; only a
revocation as compromised, or one without a reason, refuses every signature of
the subkey. A report that shows only one of these describes that issue; a
comment there helps more than a private report.

**Still a private report.** A way for an attacker to get a file into the plugin
directory without the user's doing - through a file the application itself
writes, a zip entry that lands outside its target while a plugin is unpacked,
permissions that let another account write to the directory, or anything else -
is as serious as a defect in the application itself. Report it through the
private path above, not on #1093.

### The installer is published with checksums and a signature

Each release publishes `mystic-crypt-ui-<version>-installer.jar` together with a
`.sha256` and a `.sha512` file and, from 8.18 on, an `.asc` file. Verify the
download before running it; a mismatch is worth a report on its own.

A checksum shows that the download is complete. It does not show who made it:
whoever can replace the installer on the release page can replace its checksums
too. The `.asc` is a detached OpenPGP signature of the installer, made with the
release key:

| | |
|---|---|
| release key | `5B2F A6B1 1E29 8BC0 9287 F423 D8C4 0351 8C49 CA75` |
| on | keys.openpgp.org and keyserver.ubuntu.com |

```bash
gpg --keyserver hkps://keys.openpgp.org --recv-keys 5B2FA6B11E298BC09287F423D8C403518C49CA75
gpg --verify mystic-crypt-ui-<version>-installer.jar.asc mystic-crypt-ui-<version>-installer.jar
```

`gpg` reports a good signature and prints the primary key fingerprint; compare it
with the one above. The key that made the signature may be a subkey of it.

The release key has two signing subkeys, each for its own purpose: one signs the
installer, its SBOM and, from 8.21 on, the tag of the release, the other signs the
plugin zips. The application trusts
a plugin zip only when the second one signed it:

| | |
|---|---|
| release signing subkey | `6D67 F844 2A6F CC96 BD7C 1B5E 9FCF 7C97 10E2 BD8D`, valid until 2028-10-09 |
| plugin signing subkey | `1FE4 73B1 B777 570A 73CA 8C37 22E9 BA0C D1F3 5C4D`, valid until 2028-12-22 |

A copy of the release key fetched before 2026-12-23 does not hold the plugin subkey;
fetch it again with the `--recv-keys` line above first. Then

```bash
gpg --status-fd 1 --verify <plugin>.zip.asc <plugin>.zip | grep VALIDSIG
```

prints one line for a good signature. Its first fingerprint is the key that
made the signature and its last is that key's primary key (the status `VALIDSIG`
in GnuPG's `doc/DETAILS`): for a plugin zip, the plugin signing subkey and the
release key above, written without spaces.

From 8.19 on, an installed release can make the same check on the next one without
`gpg`: **Plugins > Checksum > Verify OpenPGP Signature** takes the installer, its
`.asc`, the release key as a file and the fingerprint above, and says whether the
signature is valid and made by that key
([the wiki page](docs/wiki/Plugin-Verify-OpenPGP-Signature.md)).

From 8.21 on, the tag of a release is signed as well, with the release signing
subkey. In a clone of this repository, with the release key fetched as above,

```bash
git verify-tag --verbose --raw RELEASE-<version>
```

prints the content of the tag and the status of its signature. Trust the tag only
when both are right:

- the line `tag RELEASE-<version>` names the version you asked for. A signed tag
  can be offered under the name of another version, and its signature stays valid
- the `VALIDSIG` line begins with the release signing subkey and ends with the
  release key, both written without spaces. No such line means no good signature

The application jar inside the installer is signed as well, with a self-signed
certificate. Once installed, compare its fingerprint with the one published
here:

| | |
|---|---|
| jar certificate | `CN=Asterios Raptis, O=mystic-crypt-ui`, valid until 2036-08-21 |
| SHA-256 | `8C:9D:0E:6F:A0:AE:82:DD:B0:3C:37:3E:CD:28:43:7D:D7:40:C0:F8:39:86:78:6D:A3:02:3F:64:40:AA:61:A3` |

```bash
keytool -printcert -jarfile <installation directory>/mystic-crypt-ui.jar
```

## What belongs elsewhere

This application implements no cryptographic primitives. Ciphers, hashes, key
derivation, signing and random generation all come from the JDK, from Bouncy
Castle, or from the libraries underneath - `mystic-crypt`, `crypt-data` and
`crypt-api`, each with its own reporting path in its own repository. A flaw in a
primitive belongs to whoever implements it.

The characters of a generated password and the serial number of a new certificate are
drawn by `SecretRandom` of `mystic-crypt`, from `java.security.SecureRandom`. Up to 8.13
both came from randomizer, a library for test data (GHSA-qxx5-r8qx-vj98 above); from 8.14
to 8.20 a class of the application drew them from `SecureRandom` (#658). Keys never came
from randomizer: key pairs and symmetric keys come from the JDK's `SecureRandom`.

A flaw in *how this application uses* one of them - a vault written with weaker
parameters than configured, a secret left readable after locking, a password
reaching a log file or an error dialog - is squarely in scope here.

So is a library the installer ships in a version with a published vulnerability,
even one this application never declares itself: which version ends up in the
installer is this project's choice, and a user can only update the application.

## What this project already does

So that a report can start from what is known rather than from zero:

- **CodeQL** runs on every push and pull request to `master` and `develop`, and to the
  hotfix branches (`hotfix/**`) of the releases after 8.18, plus weekly
  ([`codeql.yml`](.github/workflows/codeql.yml)).
- **Mutation testing** runs weekly over the headless logic, and on the pull
  requests that touch it ([`mutation.yml`](.github/workflows/mutation.yml)), so a
  test that passes without actually catching the bug is visible rather than
  assumed.
- Vault changes are accepted only with a real round trip through the running
  application, not with unit tests alone (`.claude/rules/quality-checks.md`).
- Test key material and test vaults are generated at test runtime and never
  committed, so nothing in this repository is a real secret.
- Libraries that arrive only through others, which Dependabot does not see, are
  held to a floor by `RuntimeDependenciesTest` (commons-beanutils 1.11.0, jackson
  2.22.4), and every release runs it against the application jar taken from the
  published installer itself (#617).
