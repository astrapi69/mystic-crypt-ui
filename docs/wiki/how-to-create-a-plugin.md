# How to create a plugin

mystic-crypt-ui plugins are built on [pf4j](https://github.com/pf4j/pf4j). Every tool under the
**Plugins** menu is one: the internal plugins live under
[`plugins/`](https://github.com/astrapi69/mystic-crypt-ui/tree/develop/plugins) in the
repository, each a Gradle build of its own, compiled against the plugin API and packaged as
a zip that the application loads from its plugins directory. This page walks through what such a
plugin consists of, with
[`plugins/checksum-plugin`](https://github.com/astrapi69/mystic-crypt-ui/tree/develop/plugins/checksum-plugin)
as the model. Copy an internal plugin as a template rather than starting from scratch: it is
built and tested with every change, so its build files fit the current application.

# Overview

A plugin consists of:

1. A `plugin.properties` descriptor.
2. A main class extending `org.pf4j.Plugin`.
3. One or more classes annotated `@org.pf4j.Extension`, each implementing one of the application's
   extension points in the package `io.github.astrapi69.mystic.crypt.plugin.api`.
4. Its own text, in a messages bundle of its own.
5. Its own `build.gradle` and `settings.gradle`, with a `pluginZip` task that writes the zip in
   the layout pf4j expects.

The checksum plugin, shortened:

```
plugins/checksum-plugin/
├── build.gradle
├── settings.gradle
└── src/
    ├── main/java/io/github/astrapi69/mystic/crypt/plugin/checksum/
    │   ├── ChecksumPlugin.java                  the plugin class
    │   ├── ChecksumMenuContribution.java        @Extension: the submenu and its items
    │   ├── ChecksumSettingsContribution.java    @Extension: the plugin's settings
    │   ├── ChecksumMessages.java                the plugin's text lookup
    │   ├── ChecksumPanel.java, ...              the tool windows and their logic
    ├── main/resources/
    │   ├── plugin.properties
    │   ├── checksum/messages.properties
    │   └── io/github/astrapi69/mystic/crypt/plugin/checksum/
    │       └── icon-16.png, icon-32.png        the plugin's icon, next to its menu contribution
    └── test/java/...
```

# plugin.properties

At `src/main/resources/plugin.properties`; the zip carries it at its root:

```properties
plugin.id=checksum-plugin
plugin.class=io.github.astrapi69.mystic.crypt.plugin.checksum.ChecksumPlugin
plugin.version=1.0.0
plugin.requires=^1.0.0
plugin.provider=Asterios Raptis
plugin.description=Internal plugin providing the file and text checksum verifier
```

`plugin.id` is the plugin's identity everywhere else too: its settings file is named after it,
and a settings contribution returns the same id. `plugin.version` is the only place the version is
written: the build takes the name of the zip from it, and the installer too. `plugin.requires` says
which versions of the plugin API the plugin works with: `^1.0.0` is 1.0.0 and every later version
before 2.0.0. The application does not load a plugin made for another version of the API, and names
the range and its own version in **Settings...**, tab **Plugins**.

# The plugin class

```java
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.util.logging.Logger;

import org.pf4j.Plugin;
import org.pf4j.PluginWrapper;

public class ChecksumPlugin extends Plugin
{
	private static final Logger LOGGER = Logger.getLogger(ChecksumPlugin.class.getName());

	@SuppressWarnings("deprecation")
	public ChecksumPlugin(PluginWrapper wrapper)
	{
		super(wrapper);
	}

	@Override
	public void start()
	{
		LOGGER.info("Checksum plugin started");
	}

	@Override
	public void stop()
	{
		LOGGER.info("Checksum plugin stopped");
	}
}
```

Write the `(PluginWrapper wrapper)` constructor: it is the one every plugin of this application has,
and the one pf4j's `DefaultPluginFactory` looks for first. pf4j marks it deprecated in favor of a
`PluginContext` that an application brings itself; this application brings none, so the constructor
stays and `@SuppressWarnings("deprecation")` silences the warning.

# The extension points

All seven live in `io.github.astrapi69.mystic.crypt.plugin.api`. A plugin implements the ones it
needs, each in a class annotated `@Extension`.

| Extension point | What it contributes |
|---|---|
| `PluginMenuContribution` | Menu items under the **Plugins** menu: `getMenuItems()`, and with `getMenuName()` a submenu of that name to group them in (without one the items go into **Plugins** directly), which shows the icon `getMenuIcon()` returns. Submenus are sorted by name; `getAnchor()` (`FIRST`, `BEFORE`, `AFTER`, `LAST`) and `getRelativeToMenuId()` place one elsewhere. `isUsableWithoutAVault()` decides whether the items stay usable before sign-in and while the workspace is locked; it is `false` unless the plugin overrides it. |
| `PluginSettingsContribution` | Settings shown under **File** > **Settings...**, tab **Plugin settings**: `getPluginId()`, `getDefaults()` (a `LinkedHashMap` keeps their order), `getDisplayName()` and a tooltip per key from `getDescription(key)`. The values are stored in `~/.config/mystic-crypt-ui/plugin-settings/<plugin.id>.properties`; the plugin reads them with `PluginSettingsStore.load(PLUGIN_ID, defaults)`, which fills in every default the file lacks. |
| `PluginCommandContribution` | Commands for the command line: `getCommands()` returns picocli command objects, added next to the mystic-crypt library's commands when the application runs with `--cli`. The `mystic-crypt` launcher scripts run the library's entry point only, so they do not offer them. None of the internal plugins contributes one. |
| `VaultAccessContribution` | Entries of the plugin's own in the open database. The host hands the plugin a `VaultAccess` through `connect(...)`, which sees only the entries carrying the plugin's marker (`getEntryMarker()`), a name in the plugin's own namespace: its id without `-plugin`, then a dot, as in `lethenon.wallet`. A plugin with two kinds of entries brings two contributions, each with a marker and an access of its own. It hands them out as `PluginEntry`, a copy with the identifier, the title, the custom properties and the attachments, and `change(...)` takes over only what the plugin changed in it; the entry's password, user name, URL, notes and times are not in it. `vaultClosing()` is called before the database is locked or closed. The rules are in [`docs/decisions/plugin-vault-access-2026-10-31.md`](https://github.com/astrapi69/mystic-crypt-ui/blob/develop/docs/decisions/plugin-vault-access-2026-10-31.md); the Lethenon plugin is the one that uses it. |
| `VaultKeyCryptContribution` | Encryption with the key file of the signed-in database, for a file of the plugin's own that only that database may read again. The host hands the plugin a `VaultKeyCrypt` through `connect(...)`: `isAvailable()` (false for a database signed in with a master password alone), `encrypt(String)` and `decrypt(byte[])`; the plugin never sees the key ([#678](https://github.com/astrapi69/mystic-crypt-ui/issues/678)). The obfuscation plugin uses it for its rule tables. |
| `EntryActionContribution` | An action in the context menu of the entry table: `getActionName()`, `getIcon()` and `act(PickedEntry, Component)`. The `PickedEntry` is a copy of the entry the user picked, with its title, its password and its custom properties; the action overwrites it with `wipe()` as soon as it is done with it. The Wi-Fi plugin is the one that uses it. |
| `OpenPgpSignerContribution` | Signing a file with OpenPGP. The host hands the plugin an `OpenPgpSigner` through `connect(...)`; its `sign(...)` takes the file, the GnuPG home, the fingerprint of the key and the path for the signature, and the passphrase as a `char[]` that it overwrites. The signing runs in a process of its own that no other process can attach to. The release key plugin is the one that uses it. |
| `OpenPgpKeyMaintenanceContribution` | The work with OpenPGP keys. The host hands the plugin an `OpenPgpKeyMaintenance` through `connect(...)`; its `makeSigningSubkey(...)` takes the file with the secret part of the primary key, the fingerprint of that key, the algorithm, the day the subkey expires and the new file, and the passphrase as a `char[]` that it overwrites. `makeRevocationCertificate(...)` writes the revocation certificate of the primary key into a new file. `extendSubkey(...)` writes the public key in which a subkey expires on a later day into a new file, and `revokeSubkey(...)` writes the public key with the revocation of a subkey into a new file, for one of two reasons: another one has replaced it, or somebody else may have it. `copySecretKeys(...)` copies single keys of a secret key file into a new file under a passphrase of its own, with what a file with the public key says of them when one is named, a later expiry for one, and `tryToSign(...)` signs a probe with a key of such a file, to see that the passphrase opens it. The work is done in a process of its own that no other process can attach to, and a file that is there is never overwritten. The release key plugin is the one that uses it. |

A menu contribution that opens a tool window the way every internal plugin does:

```java
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.awt.image.BaseMultiResolutionImage;
import java.util.List;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

@Extension
public class ChecksumMenuContribution implements PluginMenuContribution
{
	private final Icon icon = new ImageIcon(new BaseMultiResolutionImage(
		new ImageIcon(getClass().getResource("icon-16.png")).getImage(),
		new ImageIcon(getClass().getResource("icon-32.png")).getImage()));

	private HostWindow hostWindow;

	@Override
	public void connect(HostWindow hostWindow)
	{
		this.hostWindow = hostWindow;
	}

	@Override
	public List<JMenuItem> getMenuItems()
	{
		JMenuItem checksumAndMac = new JMenuItem("Checksum and MAC");
		checksumAndMac.addActionListener(
			event -> hostWindow.openTool("Checksum and MAC", new ChecksumAndMacPanel()));
		return List.of(checksumAndMac);
	}

	@Override
	public Icon getMenuIcon()
	{
		return icon;
	}

	@Override
	public String getMenuName()
	{
		return "Checksum";
	}
}
```

The host hands the plugin its window, a `HostWindow`, before it asks for the menu items: `openTool`
opens a panel in a window of its own, `open` a window the plugin built itself, and `getDialogOwner`
is the owner of a plugin's dialogs.

The tool windows share one layout, `ToolForm` of the same package:
a short intro row, label and field pairs, a row of buttons and a result line underneath. Their
fields are the model-backed components of swing-model-components (`JMTextField`,
`JMPasswordField`, `JMCheckBox`, `JMComboBox`, ...), each bound to one model object per panel
with `LambdaModel.of(getter, setter)`, so the panel's state can be read at any moment. The work
itself belongs in a class without Swing in it, such as `ChecksumSupport`, where it can be tested
without a display. Cryptography always comes from the libraries the application ships with
(mystic-crypt, crypt-data, crypt-api, Bouncy Castle), never from code of the plugin's own.

# The plugin's icon

Every plugin shows an icon of its own on its menu, the submenu it has under **Plugins**. The items
in that submenu carry no plugin icon: the submenu says once whose they are, and an icon on an item
is free to say what the item does. The plugin carries the icon in its own
jar, as two PNG files next to its menu contribution class, in the resource directory of the same
package: `icon-16.png`, 16 x 16 px, and `icon-32.png`, the same drawing at 32 x 32 px, both
square and with an alpha channel. 16 px is the size of the application's own menu icons; a scaled
screen draws 32 px in the same place.

The contribution builds one icon of both images, with `java.awt.image.BaseMultiResolutionImage`
from the JDK, and returns it from `getMenuIcon()`, as in the example above; the host sets it on
the plugin's submenu. The 16 px
image comes first and decides the icon's size; Swing picks the 32 px variant itself when the screen
is scaled, so the icon stays sharp there. `getClass().getResource(...)` looks the files up next
to the class, through the plugin's own class loader, so two plugins never see each other's
`icon-16.png`.

`getMenuIcon()` is a default method that returns no icon. A plugin that does not override it, or
that was built before the method existed, keeps working and has a submenu without an icon; the host
changes nothing on the items a plugin hands it, so an icon such a plugin set on its items stays
there. A plugin that returns no name from `getMenuName()` has no submenu, and so no place for the
icon.

The internal plugins' icons are drawn in the style of the application icon: the same dark tile
with its light edge, the same teal (`#35d0bd`), a 16 unit grid with the picture on columns and
rows 3 to 12. Their SVG sources, and how the PNG files are made from them, are in
[`design/plugin-icons/`](https://github.com/astrapi69/mystic-crypt-ui/tree/develop/design/plugin-icons).
A new internal plugin gets its icon the same way. Two tests notice one that does not:
`EveryPluginCarriesItsIconTest` checks in the everyday build that every plugin under `plugins/` has
both images, its SVG source and the two `getResource` calls, and that a plugin with a menu returns
the icon from `getMenuIcon()` and sets it on no item; the end-to-end test
`EveryPluginShowsAnIconOfItsOwnUiTest` installs every plugin's zip and fails for a plugin menu
without an icon, without the 32 px variant or with a picture another plugin already shows, and for
an item that shows its plugin's picture again.

A plugin that brings no menu and only an action on an entry (`EntryActionContribution`) builds the
icon the same way, next to that class, and returns it from `getIcon()`; the host sets it on the
action's item in the entry's context menu.

# The plugin's own text

A plugin does not use the application's text bundle; it brings its own. The text lives in
`src/main/resources/<name>/messages.properties`, for the checksum plugin
`src/main/resources/checksum/messages.properties`, with keys named after where the text sits:

```properties
checksum.tooltip.compare.button=compares the generated checksum with the owner's checksum
```

A small class looks it up, always with a default, so that a missing key shows the default text
instead of failing the panel:

```java
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.util.ResourceBundle;

import io.github.astrapi69.resourcebundle.locale.ResourceBundleExtensions;

public final class ChecksumMessages
{
	private static final String BUNDLE_NAME = "checksum.messages";

	private static final ResourceBundle RESOURCE_BUNDLE = ResourceBundle.getBundle(BUNDLE_NAME);

	private ChecksumMessages()
	{
	}

	public static String getString(final String key, final String defaultValue)
	{
		return ResourceBundleExtensions.getStringQuietly(RESOURCE_BUNDLE, key, defaultValue);
	}
}
```

Text shown on a component goes through it, with the default as the second argument, as the
checksum plugin does for its tooltips and dialog texts:
`ChecksumMessages.getString("checksum.tooltip.compare.button", "compares the generated checksum with the owner's checksum")`.
`ResourceBundleExtensions` comes from `io.github.astrapi69:resourcebundle-core`, which the
application provides at runtime: declare it `compileOnly` and `testImplementation`.

# The build

Each internal plugin is an independent Gradle build: the repository's own `settings.gradle` does
not include it. Its `settings.gradle` names the project and borrows the application's version
catalog, so the plugin compiles against the same library versions the application ships with:

```groovy
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = 'checksum-plugin'

dependencyResolutionManagement {
    versionCatalogs {
        libs {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}
```

The essential parts of its `build.gradle`:

```groovy
plugins {
    id 'java'
    // the tests run on a display of the build's own, and a test class that leaves no result fails the build
    alias(libs.plugins.own.display)
    alias(libs.plugins.test.results.complete)
}

group = 'io.github.astrapi69'
// plugin.version of plugin.properties, the one place the version stands
apply from: '../../gradle/plugin-version.gradle'
version = pluginVersionOf(projectDir)

java {
    toolchain {
        // must match the plugin API: its classes are compiled for JDK 25
        languageVersion = JavaLanguageVersion.of(25)
    }
}

apply from: '../../gradle/plugin-repositories.gradle'

// pluginApiVersion, from the root gradle.properties
apply from: '../../gradle/plugin-versions.gradle'

dependencies {
    compileOnly "io.github.astrapi69:mystic-crypt-ui-plugin-api:$pluginApiVersion"
    compileOnly libs.resourcebundle.core
    compileOnly libs.swing.base.components
    compileOnly libs.swing.model.components
    compileOnly libs.miglayout.swing
    // ... every other library the plugin's classes use directly, compileOnly as well

    compileOnly libs.pf4j
    // required so the @Extension annotation processor runs and writes META-INF/extensions.idx
    annotationProcessor libs.pf4j

    testImplementation libs.junit.jupiter
    testImplementation "io.github.astrapi69:mystic-crypt-ui-plugin-api:$pluginApiVersion"
    testImplementation libs.pf4j
    testImplementation libs.resourcebundle.core
    testRuntimeOnly libs.junit.platform.launcher
}

test {
    useJUnitPlatform()
}

apply from: '../../gradle/test-jvms.gradle'

// packages the plugin the way the host's DefaultPluginManager expects: plugin.properties at the
// root, compiled classes and the other resources under classes/
tasks.register('pluginZip', Zip) {
    archiveFileName = "checksum-plugin-${version}.zip"
    destinationDirectory = layout.buildDirectory.dir("plugin-dist")
    from("src/main/resources") {
        include "plugin.properties"
    }
    into("classes") {
        from sourceSets.main.output.classesDirs
        from("src/main/resources") {
            exclude "plugin.properties"
        }
    }
    dependsOn classes
}
```

Everything is `compileOnly`: the application, the libraries and pf4j are all present at runtime,
and the plugin's class loader finds what the plugin does not carry itself in the application. A
library the application does not ship would have to travel inside the zip.

The plugin API, `mystic-crypt-ui-plugin-api`, holds everything a plugin may use of the application: the
extension points and a few shared helpers. It is a small jar of its own, so the compiler refuses a plugin
that names any other class of the application. A few of the plugins in the repository still compile
against the whole application, because they use classes outside the API; a new plugin does not.

`gradle/plugin-repositories.gradle` takes the plugin API from the local Maven repository and
everything else from Maven Central. The API is not published to a remote repository, so
it has to be published locally first. From the repository root:

```bash
make plugin-checksum
```

runs `make publish-local` (`./gradlew publishToMavenLocal -x test`) and then
`./gradlew -p plugins/checksum-plugin test pluginZip`. The zip lands in
`plugins/checksum-plugin/build/plugin-dist/checksum-plugin-<version>.zip`:

```
checksum-plugin-<version>.zip
├── plugin.properties
└── classes/
    ├── META-INF/extensions.idx
    ├── checksum/messages.properties
    └── io/github/astrapi69/mystic/crypt/plugin/checksum/
        ├── *.class
        └── icon-16.png, icon-32.png
```

`META-INF/extensions.idx` is the index the pf4j annotation processor writes; without it the
application finds no `@Extension` in the plugin. `make plugins` builds every internal plugin the
same way.

# Where the application looks for it

The application loads every plugin in its plugins directory, `~/.config/mystic-crypt-ui/plugins`,
when it starts, beside the ones that come with it, which lie in its installation. Give your plugin an
id of its own: a zip whose `plugin.id` is that of a plugin the application ships gives way to the
shipped one. pf4j unpacks each zip into a directory of the same name beside it and loads that
directory, and an unpacked directory is used in preference to the zip: replace a plugin by
removing both. To install one:

- copy the zip into the directory and restart, or
- use **File** > **Settings...**, tab **Plugins**, **Install from Zip...**, which installs and
  starts it at once (the tab is available once you have signed in), see [Install a plugin](install-a-plugin).

`make plugins-install` builds every internal plugin, copies the zips but the Menu Designer's into
that directory and removes unpacked directories left from an earlier install; `make run` starts the development
build in a profile of its own (`~/mystic-crypt-ui-dev`) with the freshly built plugins, without
touching the installed one. The command line (`mystic-crypt`) reads the same plugins directory, or the
one the system property `mystic.crypt.ui.plugins.dir=/path/to/plugins` names, which is given
through `JDK_JAVA_OPTIONS='-Dmystic.crypt.ui.plugins.dir=/path/to/plugins' mystic-crypt ...` (the
Windows spelling and the line the Java launcher then writes to standard error are in
[[The-Command-Line]]).

# An internal plugin in this repository

A new plugin under `plugins/` is wired in the same change that adds it:

- the `Makefile`: a `PLUGIN_<NAME>_DIR` variable, a `plugin-<name>` target, the `plugins:` list
  and a copy line in `plugins-install`; the `plugins:` list is the inventory of internal plugins;
- `src/main/izpack/install.xml`: a `singlefile` line in the `plugins` pack, and the plugin's name
  in that pack's description, which `InstallerPackDescriptionTest` counts against the pack;
- tests, with at least one end-to-end test of what the user sees;
- an icon of its own, see "The plugin's icon" above; its SVG source goes into
  `design/plugin-icons/`;
- a plugin whose `isUsableWithoutAVault()` returns `true` is added, with its reason, to
  `PublicPluginGrantTest`, which fails on every other plugin that declares it.

The Menu Designer is the one internal plugin that is built and tested but not packed by the
installer, see [[Plugin-Menu-Designer]].

# Security

Plugins run with the full privileges of the host application: there is no sandboxing. The plugins of
the installer are signed; a zip without that signature is loaded only after the user accepted it
(see "Plugins run with the application's own rights" in the repository's `SECURITY.md`). A plugin
uses the application through the interfaces of `io.github.astrapi69.mystic.crypt.plugin.api`, each
of which hands it only what it needs: the window through `HostWindow`, entries through
`VaultAccess`, the database's key file through `VaultKeyCryptContribution`. That keeps a plugin
small and working with the next version; it does not hold back a plugin that means harm, since every
class of the application is within its reach. Install only plugins from sources you trust, and
document this clearly for your own plugin's users too.
