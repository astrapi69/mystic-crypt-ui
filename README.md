[![Java CI with Gradle](https://github.com/astrapi69/mystic-crypt-ui/workflows/Java%20CI%20with%20Gradle/badge.svg)](https://github.com/astrapi69/mystic-crypt-ui/actions/workflows/gradle.yml)

# mystic-crypt-ui

A Swing-based desktop password manager: store credentials with file attachments in a searchable
tree, generate and manage key pairs, verify file checksums, obfuscate text, and now import or
export data to and from real KeePass `.kdbx` databases — extensible through a plugin system.

## Table of Contents

- [Features](#features)
- [Requirements](#requirements)
- [Install](#install)
- [Build from source](#build-from-source)
- [Plugins](#plugins)
- [KeePass import/export](#keepass-importexport)
- [Installer tool](#installer-tool)
- [How it compares](#how-it-compares)
- [User documentation](#user-documentation)
- [How this project is made](#how-this-project-is-made)
- [License](#license)
- [Want to help and improve it?](#want-to-help-and-improve-it)
- [Contacting the developer](#contacting-the-developer)
- [Donate](#donate)

## Features

- Save passwords with file attachments in a tree manner
- Check the checksum of downloaded files with the most common algorithms
- Creation of private and public keys with 1024, 2048 and 4096 bit length
- Save the created private and public keys
- Obfuscate text with a specified map that can be exported and imported
- Entries in the existing obfuscation map can be edited, deleted, and new entries can be added
- Import an existing KeePass `.kdbx` database (password, key file, or both) into your own
  encrypted database
- Export your database to a `.kdbx` file usable by real KeePass
- Extend the application with plugins — third-party `.zip` plugins are picked up automatically,
  no installation step required beyond dropping the file in

## Requirements

**Java 25 or later.** The application is compiled for JDK 25, so an older runtime cannot start it,
and the installer refuses to run with the message *"The application that you are trying to install
requires a 25 version or later of the Java platform"*. Check with `java -version`; if it is older,
install a JDK 25, for example `sdk install java 25-tem` with SDKMAN or your distribution's
`openjdk-25-jdk` package.

**Java 25.0.5.1 or later is recommended.** The Base64 decoder of Java 25 before 25.0.5.1 has the security hole
CVE-2026-114938 (JDK-8393212). The application's starters (the desktop entry, `start.bat` and the `mystic-crypt`
command) turn off the affected part of the decoder with `-XX:-UseBASE64Intrinsics` and warn when they find such a
Java 25; a start with `java -jar` by hand gets neither, so add the flag there yourself or update Java.

## Install

The [latest release](https://github.com/astrapi69/mystic-crypt-ui/releases/latest) ships an izpack
installer for Windows, Linux and Mac. Run it with a Java 25 runtime:

```bash
java -jar mystic-crypt-ui-<version>-installer.jar
```

If Java 25 is installed but is not your default, point at it explicitly, for example
`~/.sdkman/candidates/java/25-tem/bin/java -jar ...`.

Check the download first. From 8.18 on, the installer comes with a detached OpenPGP signature
(`.asc`) made with the release key `5B2F A6B1 1E29 8BC0 9287 F423 D8C4 0351 8C49 CA75`:

```bash
gpg --keyserver hkps://keys.openpgp.org --recv-keys 5B2FA6B11E298BC09287F423D8C403518C49CA75
gpg --verify mystic-crypt-ui-<version>-installer.jar.asc mystic-crypt-ui-<version>-installer.jar
```

From 8.19 on, an installed release checks the next one without `gpg` as well:
**Plugins > Checksum > Verify OpenPGP Signature**
([wiki page](docs/wiki/Plugin-Verify-OpenPGP-Signature.md)).

The application jar it installs is signed with the certificate whose SHA-256 fingerprint is
`8C:9D:0E:6F:A0:AE:82:DD:B0:3C:37:3E:CD:28:43:7D:D7:40:C0:F8:39:86:78:6D:A3:02:3F:64:40:AA:61:A3`
(`keytool -printcert -jarfile <installation directory>/mystic-crypt-ui.jar`).
[SECURITY.md](SECURITY.md#the-installer-is-published-with-checksums-and-a-signature) says what
each check shows.

The installer offers three packs: the application itself, an optional command-line interface, and
the internal plugins (preselected). It also registers a desktop entry, so the application shows up
in your desktop environment's menu.

Older versions are also on
[SourceForge](https://sourceforge.net/projects/mysticcrypt/files/latest/download).

> Unix users: don't forget to set the execute bit before running the jar file.

[![Download mystic-crypt](https://a.fsdn.com/con/app/sf-download-button)](https://sourceforge.net/projects/mysticcrypt/files/latest/download)
[![Download mystic-crypt](https://img.shields.io/sourceforge/dm/mysticcrypt.svg)](https://sourceforge.net/projects/mysticcrypt/files/latest/download)

## Build from source

Clone the repository. You need the JDK that `.sdkmanrc` names (Java 25); the bundled Gradle wrapper
takes care of the rest, and a test run needs `Xvfb`, `fluxbox`, `wmctrl`, `xdpyinfo` and `xprop`.

```bash
make run      # build the plugin zips (without their tests) and the jar, then start the application
make start    # start the last build again, without building anything
make test     # the unit tests
make          # every target, with what it does
```

The development build starts in a profile of its own, `~/mystic-crypt-ui-dev`, never in the one of an
installed release. [docs/development.md](docs/development.md) says which target to run for what, with
or without tests, and how the plugins, the Lethenon plugin among them, are built and tested.

The runnable jar (with all dependencies bundled) is generated at
`build/libs/mystic-crypt-ui-<version>-all.jar`.

## Plugins

The application loads plugins via [pf4j](https://github.com/pf4j/pf4j). The ones it ships come with
the installation. A plugin of your own is a `.zip` file dropped into the app's `plugins` directory
(created automatically on first launch, under the application's own configuration directory) — no
separate install step, it's picked up on next launch.

A plugin author implements the `PluginMenuContribution` extension point to add items to the
app's "Plugins" menu:

```java
@Extension
public class HelloMenuContribution implements PluginMenuContribution
{
    @Override
    public List<JMenuItem> getMenuItems()
    {
        JMenuItem item = new JMenuItem("Hello from Plugin");
        item.addActionListener(e -> JOptionPane.showMessageDialog(null, "Hello!"));
        return List.of(item);
    }
}
```

A menu item's action can do anything a normal Swing action can — including opening a full
internal frame panel, the same way every built-in feature of the app does.

For a complete, buildable template, copy an internal plugin: [`plugins/checksum-plugin`](plugins/checksum-plugin)
carries the `plugin.properties` descriptor and the Gradle task that packages the plugin `.zip` in
the exact layout the app expects, and it is built and tested with every change.

## KeePass import/export

**File → Import from KeePass...** reads an existing `.kdbx` file (password, key file, or both)
and adds its entries into your currently open database, under a new group named after the
imported file — your existing entries are left untouched.

**File → Export to KeePass...** writes your currently open database out to a `.kdbx` file that
can be opened in any standard KeePass client.

Both dialogs remember the last file and key file used, across restarts.

## Installer tool

Here is the installer tool used to package the final application:

- [izpack](http://izpack.org/) — a widely used tool for packaging applications on the Java™
  platform.

For more information on creating the izpack installer, see the
[wiki izpack section](https://github.com/astrapi69/mystic-crypt-ui/wiki/How-to-create-izpack-installer-with-gradle).

## How it compares

[docs/comparison.md](docs/comparison.md) sets mystic-crypt-ui beside KeePassXC, KeePass, Bitwarden
and 1Password: what it has, with the evidence for each point, the state of the lethenon wallet,
a table of the five tools with a source for every statement about another tool, and a section on
where mystic-crypt-ui is weaker. It is dated, and refers to a named version.

## User documentation

The user documentation is the [project wiki](https://github.com/astrapi69/mystic-crypt-ui/wiki). Its
pages are written in this repository, in [docs/wiki/](docs/wiki/), and the workflow
`.github/workflows/wiki-mirror.yml` mirrors them into the wiki when `master` moves; a page is
changed with a pull request against `develop`, and an edit made in the wiki itself is overwritten
by the next mirror. A test (`WikiLinksTest`) fails when the application links to a wiki page that
`docs/wiki/` does not have.

## How this project is made

Most of mystic-crypt-ui was written by its maintainer over many years, before there were AI tools;
since 2026 AI agents are used as a tool to modernize, maintain and secure it, and to build new
parts such as the wallet. What was added that way, and what the maintainer decides:
[How my projects are made](https://github.com/astrapi69/astrapi69/blob/main/AI_USAGE.md).

## License

The source code comes under the liberal MIT License.

## Want to help and improve it?

The source code for mystic-crypt-ui is on GitHub. Please feel free to fork and send pull
requests!

Create your own fork of [astrapi69/mystic-crypt-ui/fork](https://github.com/astrapi69/mystic-crypt-ui/fork).

To share your changes, [submit a pull request](https://github.com/astrapi69/mystic-crypt-ui/pull/new/develop).

Don't forget to add new unit tests for your changes.

How issues are prioritised and how work is ordered here is written down in
[docs/issue-workflow.md](docs/issue-workflow.md).

## Contacting the developer

Do not hesitate to contact the mystic-crypt-ui developers with your questions, concerns,
comments, bug reports, or feature requests.

- Feature requests, questions and bug reports can be reported on the
  [issues page](https://github.com/astrapi69/mystic-crypt-ui/issues).

> No animals were harmed in the making of this application.

## Donate

If you like this application, please consider supporting it through one of these channels:

- [GitHub Sponsors](https://github.com/sponsors/astrapi69)
- [Liberapay](https://liberapay.com/astrapi69)
- [Ko-fi](https://ko-fi.com/astrapi69)
- [PayPal](https://www.paypal.com/donate/?cmd=_s-xclick&hosted_button_id=MJ7V43GU2H386)
