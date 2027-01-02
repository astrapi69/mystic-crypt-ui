# Building an internal plugin

Every feature of this application that is not the core (vault open/save/format, sign-in, the main
frame and menu shell, the settings infrastructure) lives in an internal plugin under `plugins/`.
A plugin is a standalone Gradle build that produces one zip; the running application discovers the
zip through [pf4j](https://pf4j.org) and asks it for three kinds of contribution: menu items,
settings, and command line commands.

This page walks through building one from an empty directory to a merged change, in the order you
would actually do it. The running example is `plugins/secret-sharing-plugin`, with
`plugins/file-crypt-plugin` used wherever it shows something the sharing plugin does not have
(a panel test, a mixin-based command). The code blocks on this page come from those files; where
a block is shortened for reading, the comment above it says so, and the file itself is the
authority.

Related rules: `.claude/rules/architecture.md` (plugin-first, layers, settings visibility, model
backed panels), `.claude/rules/quality-checks.md` (test pyramid), `.claude/rules/tdd.md`.

---

## 1. Plugin or core?

New features ALWAYS belong in a plugin, unless they touch the vault format, sign-in, the main frame
and menu shell, or the settings infrastructure. If you are unsure, look at what the change imports:
if it needs `PasswordVaultFormat` or the application model, it is core; if it only needs the crypto
libraries and a window of its own, it is a plugin.

The canonical inventory of plugins is the `plugins:` target in the `Makefile`. Nothing else counts
as the list, and a new plugin is not finished until it appears there.

---

## 2. Directory layout and naming

```
plugins/{name}-plugin/                       kebab-case folder, always suffixed "-plugin"
├── settings.gradle                          rootProject.name = '{name}-plugin'
├── build.gradle                             java plugin, JDK 25 toolchain, compileOnly deps, pluginZip
└── src
    ├── main
    │   ├── java/io/github/astrapi69/mystic/crypt/plugin/{package}/
    │   │   ├── {Name}Plugin.java             the pf4j Plugin class named in plugin.properties
    │   │   ├── {Name}MenuContribution.java   @Extension, contributes menu items
    │   │   ├── {Name}SettingsContribution.java  @Extension, contributes settings
    │   │   ├── {Name}CommandContribution.java   @Extension, contributes CLI commands (optional)
    │   │   ├── {Name}Command.java            the picocli command itself (optional)
    │   │   ├── {Name}Panel.java              the Swing tool window
    │   │   ├── {Name}PanelModel.java         the panel's state
    │   │   └── {Name}Support.java            the logic, no Swing types in its signatures
    │   └── resources/plugin.properties       the pf4j descriptor
    └── test/java/io/github/astrapi69/mystic/crypt/plugin/{package}/
        ├── {Name}SupportTest.java
        ├── {Name}CommandTest.java
        └── {Name}SettingsContributionTest.java
```

Naming rules that matter beyond taste:

- The folder is `plugins/{name}-plugin/` and the Makefile target is `plugin-{name}`.
- The Java package is `io.github.astrapi69.mystic.crypt.plugin.{package}`, where `{package}` is a
  single lowercase word (`sharing`, `filecrypt`, `keystore`, `kem`). It does not have to repeat the
  plugin id.
- `plugin.id` in `plugin.properties`, the `PLUGIN_ID` constant in the settings contribution, and the
  zip file name all carry the same `{name}-plugin` string.

The license header of every Java file is the MIT header used across the repository. The plugin build
checks it and the formatting with the host's Spotless rules (section 16), and `spotlessApply` in the
plugin build writes both.

---

## 3. settings.gradle and build.gradle

`settings.gradle` is one line, and it is what makes the plugin a build of its own rather than a
subproject of the host:

```groovy
rootProject.name = 'secret-sharing-plugin'
```

The `build.gradle` of every plugin has the same shape. Below is
`plugins/secret-sharing-plugin/build.gradle` with its comments trimmed, so read the file itself
for the full text; the parts that matter are explained underneath:

```groovy
plugins {
    id 'java'
}

group = 'io.github.astrapi69'
// plugin.version of its plugin.properties, the one place the version stands (#1614)
apply from: '../../gradle/plugin-version.gradle'
version = pluginVersionOf(projectDir)

java {
    toolchain {
        // must match the plugin API and the host: their classes are compiled for JDK 25 (class file major 69),
        // which a lower toolchain's javac cannot read from the compile classpath
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// Maven Central, and from the local repository the plugin API and the host - or, with -PuseMavenLocal,
// a family library candidate too (#475, #508). Shared by every plugin build; PluginBuildsTakeALibraryCandidate-
// FromMavenLocalTest fails for a plugin that declares its own
apply from: '../../gradle/plugin-repositories.gradle'
// pluginApiVersion, from the root gradle.properties
apply from: '../../gradle/plugin-versions.gradle'

dependencies {
    compileOnly "io.github.astrapi69:mystic-crypt-ui-plugin-api:$pluginApiVersion"
    compileOnly "io.github.astrapi69:mystic-crypt:11.2"
    compileOnly "io.github.astrapi69:swing-base-components:5.1"
    // the tool window binds every component to its panel model, the host carries both at runtime
    compileOnly "io.github.astrapi69:swing-model-components:1.2"
    compileOnly "io.github.astrapi69:model-data:3.2.1"
    // ShamirSecretSharingFactory lives in crypt-data, FeldmanVSS in the mystic-crypt library
    compileOnly "io.github.astrapi69:crypt-data:11.2"
    compileOnly "org.bouncycastle:bcprov-jdk18on:1.85.2"

    // the command line side: the host puts picocli on the classpath, so like everything else it
    // is only needed to compile against here
    compileOnly "info.picocli:picocli:4.7.6"

    compileOnly "org.pf4j:pf4j:3.15.0"
    // required so the @Extension annotation processor runs and writes META-INF/extensions.idx
    annotationProcessor "org.pf4j:pf4j:3.15.0"

    testImplementation "org.junit.jupiter:junit-jupiter:5.11.4"
    testImplementation "info.picocli:picocli:4.7.6"
    // the contribution class implements an extension point of the plugin API, so the API has to be on
    // the test classpath to load it - for the main sources it stays compileOnly like everything else
    testImplementation "io.github.astrapi69:mystic-crypt-ui-plugin-api:$pluginApiVersion"
    // the tests build the panels, whose fields come from swing-model-components; no test names them
    testRuntimeOnly "io.github.astrapi69:swing-model-components:1.2"
    testImplementation "org.pf4j:pf4j:3.15.0"
    testImplementation "io.github.astrapi69:crypt-data:11.2"
    testImplementation "org.bouncycastle:bcprov-jdk18on:1.85.2"
    testRuntimeOnly "org.junit.platform:junit-platform-launcher"
}

test {
    useJUnitPlatform()
}
```

### The JDK 25 toolchain

The host and the plugin API are built with the Java toolchain from `projectSourceCompatibility` in
`gradle.properties` (25), so the jar the plugin compiles against contains JDK 25 class files.
A lower toolchain's `javac` cannot read them off the compile classpath, and the plugin build fails
before it reaches your code. Every plugin therefore pins:

```groovy
languageVersion = JavaLanguageVersion.of(25)
```

The Makefile passes the same JDK explicitly, the one `.sdkmanrc` names (`PINNED_JAVA_HOME` at the top
of the file), so `make plugin-{name}` works even when the shell's `JAVA_HOME` points somewhere else.

### Why every dependency is compileOnly

At runtime a plugin never brings its own copies of these libraries. The host jar
(`build/libs/mystic-crypt-ui-*-all.jar`) already carries mystic-crypt, crypt-data, crypt-api,
BouncyCastle, the swing component libraries, pf4j and picocli, and pf4j's `PluginClassLoader` has
the host's class loader as its parent (see section 16). So the plugin sees all of them at runtime
without shipping anything.

That is why no plugin `build.gradle` in this repository has a single `implementation`, `api` or
`runtimeOnly` dependency for its main sources: only `compileOnly`, `annotationProcessor` and the
`test*` configurations. Shipping a second copy of a library inside the plugin zip would give you two
versions of the same class in two class loaders and the mismatch shows up as a `ClassCastException`
or a `NoSuchMethodError` at runtime, not at build time.

The tests of a plugin get only what its build names. The plugin API brings no library of the host with
it but the few it uses itself, so a library the tests need at run time is declared, as
swing-model-components above.

`mavenLocal()` is in the repository list because the plugin API and the host are on no remote
repository: `make publish-local` puts both into the local Maven cache. A plugin build writes neither
version out: `gradle/plugin-versions.gradle` reads `pluginApiVersion` and `projectVersion` from the root
`gradle.properties`.

It is **scoped to those two modules**, and that is not decoration: an unscoped `mavenLocal()` lets
any locally published artifact win over Maven Central. Measured on 2026-10-03 with a deliberately
broken `lethenon:0.1.0-SNAPSHOT` in `~/.m2`: unscoped, the plugin build failed with
`zip END header not found`; scoped, it compiled against the artifact from Central and never looked
at the local one (#475).

### The annotationProcessor line and what breaks silently without it

```groovy
compileOnly "org.pf4j:pf4j:3.15.0"
// required so the @Extension annotation processor runs and writes META-INF/extensions.idx
annotationProcessor "org.pf4j:pf4j:3.15.0"
```

The pf4j jar contains `org.pf4j.processor.ExtensionAnnotationProcessor` and registers it through
`META-INF/services/javax.annotation.processing.Processor`. It runs at compile time, collects every
class annotated with `@Extension`, and writes their names into `META-INF/extensions.idx` next to the
compiled classes:

```
# Generated by PF4J
io.github.astrapi69.mystic.crypt.plugin.sharing.SecretSharingSettingsContribution
io.github.astrapi69.mystic.crypt.plugin.sharing.SecretSharingCommandContribution
io.github.astrapi69.mystic.crypt.plugin.sharing.SecretSharingMenuContribution
```

At runtime, pf4j's `DefaultExtensionFinder` uses only the `IndexedExtensionFinder`, which reads that
index file from the plugin's class loader. No index file, no extensions.

Without the `annotationProcessor` line the build is green, the zip is produced, the plugin is
discovered, loaded and started, and its `start()` log line appears. But `getExtensions(...)` returns
an empty list, so:

- the "Plugins" menu has no entry for your plugin,
- its settings do not appear in Settings > "Plugin settings",
- `--cli` does not know its commands.

pf4j logs the missing index at DEBUG level only (`Cannot find 'META-INF/extensions.idx'`), and the
application turns pf4j's logging down to warnings, and the plugins' own java.util.logging records
too, for CLI runs by default (`MysticCryptUiCli.configureCliLogging`; with
`-Dmystic.crypt.ui.cli.verbose=true` the debug lines and the plugins' info records come).
Nothing fails, nothing is printed, the feature is simply absent. If a freshly built plugin loads but
contributes nothing, check `META-INF/extensions.idx` inside the zip first:

```bash
unzip -p plugins/secret-sharing-plugin/build/plugin-dist/secret-sharing-plugin-*.zip \
  classes/META-INF/extensions.idx
```

### Test dependencies

Test dependencies are real (`testImplementation`), because the plugin's own test JVM has no host to
inherit from. Add exactly what the tests touch:

- `junit-jupiter` and `junit-platform-launcher` always,
- `mystic-crypt-ui-plugin-api` when a test constructs a contribution class (it implements an interface
  of the API) or uses `PluginSettingsStore`,
- `pf4j` for the `@Extension` annotation on those classes,
- `picocli` when there is a command test,
- `bcprov-jdk18on` because the host registers BouncyCastle at startup and the test JVM does not, so
  tests register it themselves,
- `swing-model-components` and `model-data` when a test constructs the panel (see
  `plugins/file-crypt-plugin/build.gradle`, which has them for exactly that reason).

---

## 4. plugin.properties

`src/main/resources/plugin.properties` is the pf4j descriptor. The whole file:

```properties
plugin.id=secret-sharing-plugin
plugin.class=io.github.astrapi69.mystic.crypt.plugin.sharing.SecretSharingPlugin
plugin.version=1.0.0
plugin.requires=^1.0.0
plugin.provider=Asterios Raptis
plugin.description=Internal plugin for splitting a secret into shares and putting it back together
```

Read by `org.pf4j.PropertiesPluginDescriptorFinder`, which also understands `plugin.dependencies` and
`plugin.license`; no plugin here uses those.

- `plugin.id` is the identity of the plugin everywhere: it names the settings file
  (`plugin-settings/{plugin.id}.properties`), it is what the settings contribution returns from
  `getPluginId()`, and it is what the Plugins settings tab shows and enables/disables.
- `plugin.class` must be the fully qualified name of your `Plugin` subclass. A typo here produces a
  plugin that fails to start rather than one that starts without extensions.
- `plugin.version` is the version of the plugin, `MAJOR.MINOR.PATCH`, and this is the only place it is
  written: `build.gradle`, the name of the zip and the installer take it from here
  ([section 16](#the-version-of-a-plugin)).
- `plugin.requires` says which versions of the plugin API the plugin works with (#1092). `^1.0.0` is 1.0.0
  and every later version before 2.0.0, the first one that may take something away. A plugin that uses
  what came with 1.2.0 states `^1.2.0`. The application does not load a plugin whose range does not hold
  the version of its API, and names both in Settings > Plugins; a plugin that states nothing is loaded and
  may then miss something. `PluginApiIsAnArtifactOfItsOwnTest` fails for a plugin of this repository
  without a range of this form, or with one the API of the build is not in.

---

## 5. The plugin class

Minimal (`plugins/secret-sharing-plugin/src/main/java/.../SecretSharingPlugin.java`):

```java
/**
 * Main class of the internal secret sharing plugin.
 */
public class SecretSharingPlugin extends Plugin
{

	private static final Logger LOGGER = Logger.getLogger(SecretSharingPlugin.class.getName());

	/**
	 * Instantiates the plugin with the wrapper pf4j hands over. pf4j marks
	 * {@code Plugin(PluginWrapper)} as deprecated in favor of a {@code PluginContext} that an
	 * application brings itself; this one brings none, so the documented constructor stays and its
	 * warning is silenced here (#1244, section 5 of docs/plugin-development.md)
	 *
	 * @param wrapper
	 *            the plugin's wrapper, handed over by pf4j
	 */
	@SuppressWarnings("deprecation")
	public SecretSharingPlugin(PluginWrapper wrapper)
	{
		super(wrapper);
	}

	@Override
	public void start()
	{
		LOGGER.info("Secret sharing plugin started");
	}

	@Override
	public void stop()
	{
		LOGGER.info("Secret sharing plugin stopped");
	}

}
```

Write the constructor that takes a `PluginWrapper`: it is the one every plugin of this application
has, and the one pf4j's `DefaultPluginFactory` looks for first. A constructor without arguments is
taken only where that one is missing (`DefaultPluginFactory.createInstance`, read in the sources of
pf4j 3.16.1 on 2026-12-10). pf4j marks `Plugin(PluginWrapper)` as deprecated in favor of a
`PluginContext` that an application brings itself. This application brings none, so the constructor
stays, and `@SuppressWarnings("deprecation")` on it keeps a warning nobody can act on out of the
plugin's build (#1244).

Do not put feature logic in `start()`. The extensions are constructed by pf4j when the host asks for
them, and each one wires itself.

---

## 6. The support class: the logic layer

Before any Swing or picocli code, write the class that does the work. It takes and returns plain
types, holds no Swing types in its signatures, and calls the libraries for every crypto primitive.
`SecretSharingSupport` is the pattern:

```java
public static List<String> split(final byte[] secret, final int threshold, final int totalShares)
{
	requireUsable(secret, threshold, totalShares);
	List<String> lines = new ArrayList<>();
	for (ShamirSecretSharingFactory.Share share : ShamirSecretSharingFactory.split(secret,
		threshold, totalShares, new SecureRandom()))
	{
		lines.add(encode(threshold, totalShares, share.getIndex(), share.getValue()));
	}
	return lines;
}
```

The splitting itself comes from `io.github.astrapi69.crypt.data.factory.ShamirSecretSharingFactory`.
Nothing cryptographic is hand-rolled here; the support class only validates inputs, encodes the
result, and produces messages a user can act on.

Both the panel and the command call this class and nothing else. That is what keeps the window and
the command line from drifting apart, and it is what makes the plugin testable without a display.

---

## 7. Extension point: the menu

`io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution`:

```java
public interface PluginMenuContribution extends ExtensionPoint
{
	List<JMenuItem> getMenuItems();

	default void connect(HostWindow hostWindow)
	{
	}

	default String getMenuName()
	{
		return null;
	}
}
```

`getMenuName()` decides the grouping: a non-blank name puts the plugin's items into a submenu of the
"Plugins" menu with that name, `null` or blank adds them directly to the "Plugins" menu
(`DesktopMenu.addPluginsMenu`). The host inserts the "Plugins" menu just before "Help", and only when
at least one item was contributed; a contribution that throws is logged as a warning and skipped, so
one broken plugin does not cost the others their menu.

A complete, working contribution
(`plugins/secret-sharing-plugin/src/main/java/.../SecretSharingMenuContribution.java`):

```java
@Extension
public class SecretSharingMenuContribution implements PluginMenuContribution
{

	private HostWindow hostWindow;

	@Override
	public void connect(HostWindow hostWindow)
	{
		this.hostWindow = hostWindow;
	}

	@Override
	public List<JMenuItem> getMenuItems()
	{
		JMenuItem splitAndCombine = new JMenuItem("Split and Combine");
		splitAndCombine.addActionListener(
			event -> hostWindow.openTool("Split and Combine", new SecretSharingPanel()));
		return List.of(splitAndCombine);
	}

	@Override
	public String getMenuName()
	{
		return "Secret Sharing";
	}
}
```

`HostWindow` is the application's window as a plugin sees it. The host hands it to `connect` before it
calls `getMenuItems()`, on the same object, each time it builds the "Plugins" menu. It has three
methods: `openTool` shows a panel in a new window on the application's desktop, sized to the panel;
`open` shows a `JInternalFrame` the plugin built and sized itself, as the console does; and
`getDialogOwner` is the owner of a plugin's dialog, as the certificate wizard uses it. The first two
switch the main window to its desktop if it shows the vault. A plugin does not reach for
`MysticCryptApplicationFrame`: `make check-plugin-boundary` refuses it (section 16,
"What a plugin may use of the host"). The `@Extension`
annotation is what puts the class into `extensions.idx`.

---

## 8. Extension point: the settings

`io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsContribution`:

```java
public interface PluginSettingsContribution extends ExtensionPoint
{
	String getPluginId();

	Map<String, String> getDefaults();

	default String getDisplayName()
	{
		return getPluginId();
	}

	default String getDescription(String key)
	{
		return null;
	}
}
```

What the plugin declares here becomes an editable list of keys and values in the settings dialog's
"Plugin settings" tab, stored in its own properties file. The declared defaults are the contract: an
undeclared key is not offered for editing, and a declared key always has a value, even in a fresh
installation. `getDescription` becomes the tool tip.

The full contribution, plus the accessors the rest of the plugin uses
(`plugins/secret-sharing-plugin/src/main/java/.../SecretSharingSettingsContribution.java`):

```java
@Extension
public class SecretSharingSettingsContribution implements PluginSettingsContribution
{

	/** The plugin id, the same one {@code plugin.properties} declares */
	public static final String PLUGIN_ID = "secret-sharing-plugin";

	/** How many shares are needed to rebuild the secret */
	public static final String KEY_THRESHOLD = "default.threshold";

	/** How many shares are produced */
	public static final String KEY_TOTAL_SHARES = "default.total.shares";

	@Override
	public String getPluginId()
	{
		return PLUGIN_ID;
	}

	@Override
	public String getDisplayName()
	{
		return "Secret Sharing";
	}

	@Override
	public Map<String, String> getDefaults()
	{
		Map<String, String> defaults = new LinkedHashMap<>();
		defaults.put(KEY_THRESHOLD, "3");
		defaults.put(KEY_TOTAL_SHARES, "5");
		return defaults;
	}

	@Override
	public String getDescription(String key)
	{
		return switch (key)
		{
			case KEY_THRESHOLD -> "how many shares are needed to rebuild the secret, at least two";
			case KEY_TOTAL_SHARES -> "how many shares are produced, at least as many as are needed";
			default -> null;
		};
	}

	/** The settings as stored, with the declared defaults filled in */
	public static Map<String, String> current()
	{
		return PluginSettingsStore.load(PLUGIN_ID, new SecretSharingSettingsContribution().getDefaults());
	}

	/**
	 * How many shares are needed to rebuild the secret, at least two
	 *
	 * @return the threshold
	 */
	public static int threshold()
	{
		return Math.max(2, PluginSettingsStore.asInt(current(), KEY_THRESHOLD, 3));
	}

	/**
	 * How many shares are produced, never fewer than are needed to rebuild the secret
	 *
	 * @return the number of shares
	 */
	public static int totalShares()
	{
		return Math.max(threshold(), PluginSettingsStore.asInt(current(), KEY_TOTAL_SHARES, 5));
	}
}
```

Points worth copying exactly:

- Use a `LinkedHashMap`: it decides the order the keys are shown in.
- Read the values through `io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore`. The
  `load(pluginId, defaults)` overload resolves the configuration directory itself, which is what a
  plugin needs: it runs in its own class loader and has no access to the application frame.
  `PluginSettingsStore.asInt(values, key, fallback)` handles a value that is not a number.
- Clamp on read (`Math.max(2, ...)`), because a user can type anything into the settings table.
- Static accessors on the contribution class keep the key strings in one place; the panel calls
  `SecretSharingSettingsContribution.threshold()` in its constructor to start with what the user
  configured.

Two rules from `architecture.md` apply here and are checked in review: every setting must either be
editable in this list or be marked INTERNAL, and a setting the code never reads is forbidden. When
you remove a feature, remove its settings with it.

---

## 9. Extension point: the commands

`io.github.astrapi69.mystic.crypt.plugin.api.PluginCommandContribution`:

```java
public interface PluginCommandContribution extends ExtensionPoint
{
	List<Object> getCommands();
}
```

The commands are declared as `Object` on purpose, so this interface carries no compile time
dependency on picocli and a plugin that only contributes menu items never has to know the command
line exists. The returned objects are picocli commands: classes annotated with `@Command` that
implement `Runnable` or `Callable<Integer>`.

The contribution itself is four lines
(`plugins/secret-sharing-plugin/src/main/java/.../SecretSharingCommandContribution.java`):

```java
@Extension
public class SecretSharingCommandContribution implements PluginCommandContribution
{

	@Override
	public List<Object> getCommands()
	{
		return List.of(new SecretSharingCommand());
	}
}
```

The command is a normal picocli command with subcommands
(`plugins/secret-sharing-plugin/src/main/java/.../SecretSharingCommand.java`, shortened to the
skeleton):

```java
@Command(name = "share", mixinStandardHelpOptions = true, description = "Split a secret into shares and put it back together", subcommands = {
		SecretSharingCommand.SplitCommand.class, SecretSharingCommand.CombineCommand.class })
public class SecretSharingCommand implements Runnable
{

	@Spec
	CommandSpec spec;

	@Override
	public void run()
	{
		// without a subcommand the usage is the most useful answer
		spec.commandLine().usage(spec.commandLine().getOut());
	}

	@Command(name = "split", mixinStandardHelpOptions = true, description = "Split a secret into shares")
	public static class SplitCommand implements Callable<Integer>
	{
		@Option(names = { "-s", "--secret" }, arity = "0..1", interactive = true,
			description = "the secret; asked for when the value is left out")
		String secret;

		@Option(names = { "-t",
				"--threshold" }, required = true, description = "how many shares are needed to rebuild the secret")
		int threshold;

		@Spec
		CommandSpec spec;

		@Override
		public Integer call() throws Exception
		{
			// ... validate, then call the same support class the panel calls
			List<String> shares = SecretSharingSupport.splitText(secret, threshold, totalShares);
			shares.forEach(spec.commandLine().getOut()::println);
			return 0;
		}
	}
}
```

Conventions that are load bearing:

- Write output through `spec.commandLine().getOut()`, never `System.out`. That is what makes the
  command testable (the test injects a `StringWriter`) and what keeps piping usable.
- A secret is an `interactive = true` option with `arity = "0..1"`, so the value can be left out and
  is then asked for instead of appearing in the shell history.
- Never overwrite an existing output file; refuse instead. `SplitCommand` throws
  `IllegalArgumentException("'" + out + "' already exists")`, which picocli turns into a non-zero
  exit code.
- Call the same support class the panel calls.

How the host assembles the command line (`MysticCryptUiCli.newCommandLine`): it starts from the
mystic-crypt library's own root command and adds every contributed command as a subcommand.

```java
CommandLine commandLine = new CommandLine(
	io.github.astrapi69.mystic.crypt.cli.MysticCryptCli.class);
for (Object command : commands(contributions))
{
	commandLine.addSubcommand(command);
}
```

New general purpose CLI capability belongs in the mystic-crypt library, not in a plugin. A plugin
command is for what the library does not cover.

### Saying something without being asked

`io.github.astrapi69.mystic.crypt.plugin.api.PluginNoticeContribution`:

```java
public interface PluginNoticeContribution extends ExtensionPoint
{
	List<PluginNotice> noticesFor(HostWindow hostWindow);
}
```

A plugin that has something to say that cannot wait until its window is opened declares this one. The
host asks after a database was opened and after the workspace was unlocked, on a thread of its own, and
shows each `PluginNotice` in a strip at the lower edge of the main window: the sentence, the one button
the plugin names, and **Dismiss**. The strip takes neither the focus nor a click before the user can go
on, and it goes when the workspace is locked or the database is closed. A dismissed notice stays away
while the application runs, unless its text changes; a plugin that throws is left out, with a line in the
log. Say only what the user asked to be told about, by a setting for example: the release key plugin
reads no GnuPG home before a release key is named in its settings.

---

## 10. The panel and its model

The menu item opens a `JPanel`. Two rules from `architecture.md` apply:

1. No business or crypto logic in the panel. It reads its model, calls the support class, and shows
   the result or the failure message.
2. The panel holds its state in one model object, and every component is bound to it with the
   model-backed components from swing-model-components (`JMTextField`, `JMPasswordField`,
   `JMCheckBox`, `JMComboBox`, `JMSpinner`, `JMTextArea`). A combo box over an enum uses
   `EnumComboBoxModel` (see `plugins/checksum-plugin/.../ChecksumPanel.java`) rather than a
   hand built array.

The binding, from `SecretSharingPanel`:

```java
private void bindToModel()
{
	pwdSecret.setPropertyModel(LambdaModel.of(modelObject::getSecret, modelObject::setSecret));
	txtSecretFile.setPropertyModel(
		LambdaModel.of(modelObject::getSecretFile, modelObject::setSecretFile));
	chkUseFile
		.setPropertyModel(LambdaModel.of(modelObject::isUseFile, modelObject::setUseFile));
	spnThreshold
		.setPropertyModel(LambdaModel.of(modelObject::getThreshold, modelObject::setThreshold));
	spnTotalShares.setPropertyModel(
		LambdaModel.of(modelObject::getTotalShares, modelObject::setTotalShares));
	txtShares.setPropertyModel(LambdaModel.of(modelObject::getShares, modelObject::setShares));
}
```

Give every component a `setName(...)`: the names (`pwdSecret`, `spnThreshold`, `btnSplit`,
`txtShares`, `lblResult`) are how both the plugin's own panel test and the host's end-to-end tests
find the widgets. Start the panel from the configured defaults:

```java
// the tool starts with what the user configured in the settings dialog
modelObject.setThreshold(SecretSharingSettingsContribution.threshold());
modelObject.setTotalShares(SecretSharingSettingsContribution.totalShares());
```

Keep a typed password as `char[]` in the model, and clear the byte array after use:

```java
byte[] secret = secret();
try
{
	List<String> shares = SecretSharingSupport.split(secret, threshold, totalShares);
	...
}
finally
{
	Arrays.fill(secret, (byte)0);
}
```

---

## 11. The pluginZip task and the zip layout the host expects

The task is the same in every plugin, with only the archive name changed:

```groovy
// packages the plugin the way the host's DefaultPluginManager expects: plugin.properties at the
// root, compiled classes under classes/
tasks.register('pluginZip', Zip) {
    archiveFileName = "secret-sharing-plugin-${version}.zip"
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

The layout it produces, which is exactly what pf4j's `DefaultPluginClasspath` reads
(`CLASSES_DIR = "classes"`, `LIB_DIR = "lib"`):

```
secret-sharing-plugin-<version>.zip
├── plugin.properties                       at the ROOT of the zip, not under classes/
└── classes/
    ├── META-INF/extensions.idx             written by the pf4j annotation processor
    └── io/github/astrapi69/mystic/crypt/plugin/sharing/*.class
```

Three things to get right:

- `plugin.properties` sits at the zip root. Under `classes/` the descriptor is not found and the
  plugin is not loaded at all.
- Everything else from `src/main/resources` goes under `classes/`, so it stays reachable as a
  classpath resource; only `plugin.properties` is excluded there.
- The archive name is `{plugin-id}-{version}.zip`. That exact name is repeated in the izpack
  configuration and in the test wiring, so pick it once.

The jars under a `lib/` directory of the zip are read by pf4j as well. A plugin brings a library this way only when the
application does not have it, everything else comes from the host (see section 3): the configuration `bundled` of its
build names it and `pluginZip` copies it, as in `plugins/lethenon-plugin/build.gradle`, and the build is added to
`SBOM_PLUGINS` in the `Makefile` and to `sbom_tasks` in `verification-metadata.yml`. A foreign library is a new
dependency, which needs to be asked for first. The certificate wizard is a library of this repository
(`certificate-wizard/`): two plugins show it, so it is in the zips of both and in neither plugin's sources (#1092).

---

## 12. Where installed plugins live on disk

The application creates its plugin manager over a `plugins` directory inside its configuration
directory (`MysticCryptApplicationFrame.onBeforeInitialize`):

```java
File pluginsDirectory = DirectoryFactory.newDirectory(getConfigurationDirectory(), "plugins");
pluginManager = VerifiedPluginManager.ofThisApplication(pluginsDirectory.toPath());
```

Resolved, that is:

```
~/.config/mystic-crypt-ui/
├── plugins/
│   ├── secret-sharing-plugin-<version>.zip    the installed zip
│   └── secret-sharing-plugin-<version>/       pf4j expands the zip next to it
│       ├── plugin.properties
│       └── classes/...
└── plugin-settings/
    └── secret-sharing-plugin.properties       one file per plugin, written by PluginSettingsStore
```

That is the directory of the plugins a user installs. The ones the application ships lie in the
folder `plugins` beside its jar, where the izpack installer puts them
(`target="${INSTALL_PATH}/plugins/..."`), and are unpacked into `~/.cache/mystic-crypt-ui/plugins`
(`ShippedPlugins`, #1612). A zip in the user's directory whose `plugin.id` is that of a shipped plugin
gives way to it, whatever its version is.

The user's directory is used by:

- `make plugins-install` (`PLUGIN_INSTALL_DIR := $(HOME)/.config/mystic-crypt-ui/plugins`),
- the settings dialog's "Install from Zip..." button, which copies the chosen zip into
  `pluginManager.getPluginsRoot()` and loads it immediately,
- the command line, which reads the same directory unless
  `-Dmystic.crypt.ui.plugins.dir=/somewhere/else` says otherwise
  (`MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY`).

pf4j itself persists the enabled/disabled state as a `disabled.txt` in the user's plugins directory, for the
shipped plugins too, so the Plugins settings tab's Enable/Disable survives a restart.

A new version of a plugin has a zip of another name, so after an update both versions lie in the directory. Of the zips
that pass the check of their signature and name the same `plugin.id`, only the one with the highest `plugin.version` is
loaded, compared by SemVer (`1.10.0` is higher than `1.9.0`); a version that is none by SemVer gives way to one that is.
"Install from Zip..." compares in the same way: a newer version of a loaded plugin is put beside its zip and runs from the
next start, any other version under a name of its own is refused (`PluginZipInstallation`).

For settings, `PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY` (`mystic.crypt.ui.config.dir`)
redirects the configuration directory, which is what the settings tests use to keep out of the real
one.

---

## 13. Wiring it into the repository, in the same change

A plugin that exists only under `plugins/` is not done. The Makefile target, the `plugins` aggregate,
the installer configuration and the test wiring are part of the same commit.

### Makefile

Four edits, following the existing entries:

```make
PLUGIN_SECRET_SHARING_DIR := plugins/secret-sharing-plugin
```

```make
.PHONY: ... plugin-keystore plugin-file-crypt plugin-secret-sharing plugins plugins-install
```

```make
# build the internal secret sharing plugin zip (needs the host published locally first)
plugin-secret-sharing: publish-local
	JAVA_HOME=$(JAVA_HOME) ./gradlew -p $(PLUGIN_SECRET_SHARING_DIR) test pluginZip
	@echo "==> plugin zip: $$(find $(PLUGIN_SECRET_SHARING_DIR)/build/plugin-dist -name '*.zip')"
```

```make
plugins: plugin-obfuscation ... plugin-file-crypt plugin-secret-sharing
```

and one line in `plugins-install`:

```make
	cp $(PLUGIN_SECRET_SHARING_DIR)/build/plugin-dist/*.zip "$(PLUGIN_INSTALL_DIR)/"
```

Note what `plugin-{name}` runs: `test pluginZip`. The plugin's own unit tests run there, and only
there; the root `make test` does not reach into `plugins/` because the plugin builds are not
subprojects of the host build.

`publish-local` is a prerequisite of every plugin target because the plugin compiles against the
current plugin API, and where it still needs it against the current host, from the local Maven cache:

```make
publish-local:
	JAVA_HOME=$(JAVA_HOME) ./gradlew publishToMavenLocal -x test
```

### The izpack installer

`src/main/izpack/install.xml` ships the plugin zips in the `plugins` pack. Add one `singlefile`
entry for the zip and one for its signature, the two names in the pack's `updatecheck`, and extend the pack
description:

```xml
<singlefile src="../plugins/secret-sharing-plugin/build/plugin-dist/secret-sharing-plugin-@{secret-sharing-plugin.version}.zip"
            target="${INSTALL_PATH}/plugins/secret-sharing-plugin-@{secret-sharing-plugin.version}.zip" />
<singlefile src="../plugins/secret-sharing-plugin/build/plugin-dist/secret-sharing-plugin-@{secret-sharing-plugin.version}.zip.asc"
            target="${INSTALL_PATH}/plugins/secret-sharing-plugin-@{secret-sharing-plugin.version}.zip.asc" />

<include name="plugins/secret-sharing-plugin-*.zip" />
<include name="plugins/secret-sharing-plugin-*.zip.asc" />
```

With the names in `updatecheck` an update removes the zip of the version before, which has another name.

`@{<plugin>.version}` is the version the plugin's `plugin.properties` declares: `gradle/izpack.gradle` hands
it to IzPack for every plugin build under `plugins/`, so nothing is added there.

The `../` in `src` is relative to the izpack base directory, which is the build directory
(`baseDir = file("$buildDirectory")` in `gradle/izpack.gradle`), so it points back at the repository
root. The zips must exist, signed, before izpack runs: `make plugins` builds them and
`make sign-plugin-zips` signs them, and `make izpack-installer` checks the signatures and builds
no zip. A missing zip or `.asc` makes `check-plugin-zip-signatures` refuse before Gradle runs; a
missing `.asc` entry in `install.xml` is caught only by `verify-installer`.

The release checklist requires that the plugin set in `install.xml` matches the Makefile `plugins:`
list, so these two are edited together.

### Test wiring in the host

`src/e2eSupport/java/io/github/astrapi69/mystic/crypt/ui/AbstractUiTest.java` holds one constant per plugin
zip, used by the end-to-end tests:

```java
protected static final Path SECRET_SHARING_ZIP = BuiltPluginZip.of("secret-sharing-plugin");
```

Add yours there, then write at least one `*UiTest` that uses it (section 15).

---

## 14. Build, install, run

```bash
make plugin-secret-sharing     # publish-local, then the plugin's tests and its zip
make plugins                   # every plugin
make plugins-install           # every plugin but the menu designer, copied into ~/.config/mystic-crypt-ui/plugins
make build && make run         # build the app jar and start it
make all                       # build + plugins-install + run
```

For the command line, with the plugin installed:

```bash
java -jar build/libs/mystic-crypt-ui-*-all.jar --cli share split -t 3 -n 5
java -jar build/libs/mystic-crypt-ui-*-all.jar --cli --help
```

`--cli --help` lists the library commands plus every contributed one; it is the fastest check that
a command contribution actually arrived.

---

## 15. How to test a plugin

The pyramid from `.claude/rules/quality-checks.md` applies: plugin logic is a HIGH coverage target
(>= 80 percent, mutation hardened), Swing panels are covered through flows rather than line count,
and data-critical round trips are must-have.

Where the tests live:

| What | Where | Run by |
|---|---|---|
| Support/logic, commands, settings, panel construction | `plugins/{name}-plugin/src/test/java` | `make plugin-{name}` |
| End-to-end through the real UI | `src/e2e*/java/io/github/astrapi69/mystic/crypt/ui/*UiTest.java` | `make test-e2e` |

### Support tests: the round trip and the refusals

`SecretSharingSupportTest` is the model: parameterized happy paths, then every way it must refuse.

```java
@ParameterizedTest
@CsvSource({ "2,3", "3,5", "2,2", "5,7", "3,10" })
void anyThresholdManySharesRebuildTheSecret(int threshold, int totalShares)
{
	List<String> shares = SecretSharingSupport.splitText(SECRET, threshold, totalShares);

	assertEquals(totalShares, shares.size());
	for (int first = 0; first + threshold <= totalShares; first++)
	{
		List<String> some = shares.subList(first, first + threshold);
		assertEquals(SECRET, SecretSharingSupport.combineText(some),
			"shares " + first + " to " + (first + threshold - 1) + " have to be enough");
	}
}
```

Register BouncyCastle yourself; in the application the host does it at startup, in the test JVM
nobody does:

```java
@BeforeAll
static void registerBouncyCastle()
{
	if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
	{
		Security.addProvider(new BouncyCastleProvider());
	}
}
```

Assert on real properties, not on implementation details: that arbitrary bytes survive the round trip
byte for byte, that a share carries no part of the secret in plain sight, that a mistyped share is
refused instead of silently rebuilding the wrong secret, and that the error message says what the
user has to do about it.

### Panel tests: a panel can be constructed headless

A panel does not need a display to be built and exercised. `FileCryptPanelTest` sets headless mode in
a static initializer and then drives the panel through its component names:

```java
class FileCryptPanelTest
{

	static
	{
		System.setProperty("java.awt.headless", "true");
	}

	@Test
	void onEncryptText_bringsTheTextBack_whenItIsDecryptedAgain()
	{
		FileCryptPanel panel = new FileCryptPanel();
		String secret = "a text that must survive the round trip - äöüß";
		type(panel, "txtPlainText", secret);
		type(panel, "pwdText", PASSPHRASE);
		type(panel, "pwdTextRepeated", PASSPHRASE);

		click(panel, "btnEncryptText");

		String encrypted = textOf(panel, "txtEncryptedText");
		assertFalse(encrypted.isEmpty(), "the encrypted text is shown");
		assertFalse(encrypted.contains("survive"),
			"the encrypted text does not hold the plain one");
		...
	}
```

with three small helpers plus a recursive finder:

```java
	private void type(Container panel, String name, String text)
	{
		Component component = find(panel, name);
		assertNotNull(component, "no component named " + name);
		((JTextComponent)component).setText(text);
	}

	private void click(Container panel, String name)
	{
		Component component = find(panel, name);
		assertNotNull(component, "no component named " + name);
		((AbstractButton)component).doClick();
	}

	private Component find(Container container, String name)
	{
		for (Component component : container.getComponents())
		{
			if (name.equals(component.getName()))
			{
				return component;
			}
			if (component instanceof Container child)
			{
				Component found = find(child, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}
```

This works because the components are bound to a model: setting the text updates the model, and the
button acts on the model rather than reading the widgets. A panel test needs
`swing-model-components` and `model-data` as `testImplementation`.

### Command tests: through picocli, by exit code and output

Drive the command the way a terminal drives it. From `SecretSharingCommandTest`:

```java
	private int execute(String... args)
	{
		out = new StringWriter();
		CommandLine commandLine = new CommandLine(new SecretSharingCommand());
		commandLine.setOut(new PrintWriter(out));
		commandLine.setErr(new PrintWriter(new StringWriter()));
		return commandLine.execute(args);
	}

	@Test
	void splitsAndCombinesThroughTheCommandLine(@TempDir File directory) throws Exception
	{
		File sharesFile = new File(directory, "shares.txt");

		assertEquals(0, execute("split", "-s", SECRET, "-t", "3", "-n", "5", "-o",
			sharesFile.getAbsolutePath()));
		List<String> shares = Files.readAllLines(sharesFile.toPath(), StandardCharsets.UTF_8);
		assertEquals(5, shares.size(), output());

		// three of the five, given one at a time the way they would arrive
		assertEquals(0, execute("combine", "-s", shares.get(0), "-s", shares.get(2), "-s",
			shares.get(4)));

		assertEquals(SECRET, output().trim());
	}
```

Cover at least: the round trip, the refusals with a non-zero exit code
(`assertNotEquals(0, execute(...))`), that an existing output file is never overwritten, that every
subcommand answers `--help` with exit code 0, and that the contribution really offers the command
under the intended name:

```java
	@Test
	void theContributionOffersTheShareCommand()
	{
		assertEquals("share",
			new CommandLine(new SecretSharingCommandContribution().getCommands().get(0))
				.getCommandName());
	}
```

### Settings tests: point the configuration directory at a temp dir

From `FileCryptSettingsContributionTest`:

```java
	@TempDir
	File configurationDirectory;

	@BeforeEach
	void useATemporaryConfigurationDirectory()
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private void store(String key, String value) throws Exception
	{
		PluginSettingsStore.save(configurationDirectory, CONTRIBUTION.getPluginId(),
			CONTRIBUTION.getDefaults(), Map.of(key, value));
	}
```

Then assert the defaults that matter for safety (`removing the original must never be the default`)
and that a stored value is actually read back, including a nonsense value falling back to the
default:

```java
	@ParameterizedTest
	@CsvSource({ "true,true", "false,false", "yes,false" })
	void theDeleteSettingIsRead(String stored, boolean expected) throws Exception
	{
		store(FileCryptSettingsContribution.KEY_DELETE_SOURCE, stored);

		assertEquals(expected, FileCryptSettingsContribution.deleteSourceAfterEncrypt());
	}
```

### End-to-end: the plugin loaded from its zip, driven through the real UI

Every user-visible change needs an e2e test in the host
(`src/e2eTest/java/io/github/astrapi69/mystic/crypt/ui/` and the other `src/e2e*` source sets). The base class installs the built zip into a
per-test isolated home directory before the application starts, and skips the test (a JUnit
assumption, not a failure) when the zip was not built:

```java
	protected void installPluginRequiringItBuilt(Path pluginZip) throws IOException
	{
		Assumptions.assumeTrue(Files.exists(pluginZip),
			"plugin zip " + pluginZip + " not built - run 'make plugins' first");
		File pluginsDir = new File(tempHome, ".config/mystic-crypt-ui/plugins");
		...
	}
```

A test then reads like `SecretSharingUiTest`:

```java
	@Test
	void splitsASecretAndRebuildsItFromEnoughSharesThroughTheUi() throws Exception
	{
		installPluginRequiringItBuilt(SECRET_SHARING_ZIP);

		File databaseFile = new File(tempHome, "secret-sharing.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool("Split and Combine", "Split and Combine");

		GuiActionRunner.execute(() -> {
			frame.robot().finder().findByName("pwdSecret", javax.swing.JPasswordField.class, true)
				.setText(SECRET);
			frame.spinner("spnThreshold").target().setValue(3);
			frame.spinner("spnTotalShares").target().setValue(5);
		});
		robot.waitForIdle();
		GuiActionRunner.execute(() -> frame.button("btnSplit").target().doClick());
		robot.waitForIdle();
		...
	}
```

`openPluginTool(menuItemText, internalFrameTitle)` clicks the item in the "Plugins" menu and waits
for the internal frame. `PluginLoadingUiTest` is the complementary test: it proves the zips are
discovered and that their menu items are present.

Run them with `make test-e2e`; the suite runs on a display the own-display Gradle plugin starts
(Xvfb, fluxbox, JDK 25, `forkEvery=1`), rather than on the desktop's (#504, #741). A plugin build's
own unit tests get the same: its `build.gradle` applies `alias(libs.plugins.own.display)` and
`alias(libs.plugins.test.results.complete)`, and `EveryTestTaskRunsOnTheBuildsOwnDisplayTest` fails
when a plugin build does not (#505, #699).

---

## 16. Traps

### The isolated class loader

pf4j gives each plugin its own `PluginClassLoader`, and it is parent-last by default: the plugin's
own classes win, and only what it does not have is delegated to the parent, which is the host's class
loader. Consequences:

- Everything the host jar carries (mystic-crypt, crypt-data, crypt-api, BouncyCastle, the swing
  libraries, picocli, pf4j) is visible at runtime. That is why `compileOnly` is correct.
- Bundling a library inside the plugin gives you a second copy loaded by a different loader, and the
  two are different classes to the JVM. Do not.
- The host cannot reach into the plugin. A test in `src/test/java` cannot import or cast to a plugin
  class; `KeygenCurveUiTest` says it plainly: "the plugin runs in its own class loader, so the test
  cannot reach into it". E2e tests therefore assert through component names, through what the panel
  displays, and through the files it writes.
- The plugin cannot reach the application's settings object either. Read configuration through
  `PluginSettingsStore.load(pluginId, defaults)`, which finds the configuration directory on its own.
- Static state is per plugin, not shared with the host.

### mixinStandardHelpOptions on every command

Put `mixinStandardHelpOptions = true` on the root command AND on every subcommand:

```java
@Command(name = "share", mixinStandardHelpOptions = true, ...)
@Command(name = "split", mixinStandardHelpOptions = true, ...)
@Command(name = "combine", mixinStandardHelpOptions = true, ...)
```

Without it, that subcommand has no `-h/--help` and no `-V/--version`, and a user who types
`--cli share split --help` gets an unknown-option error with a non-zero exit code instead of the
usage. It is invisible in a happy-path test, so pin it:

```java
	@ParameterizedTest
	@ValueSource(strings = { "split", "combine" })
	void everySubcommandExplainsItself(String subcommand)
	{
		assertEquals(0, execute(subcommand, "--help"));
		assertTrue(output().contains("--"), output());
	}
```

### A command name that collides with a library command

The application's command line starts from the mystic-crypt library's root command and adds the
contributed commands to it. picocli refuses a duplicate subcommand name with a
`DuplicateNameException` ("Another subcommand named 'x' already exists for command '...'"), and that
throw is not caught: `MysticCryptUiCli.commands(...)` guards a contribution that fails while
producing its commands, but `addSubcommand` runs outside that guard, and `execute` has only a
`finally`. A colliding name therefore takes down the whole `--cli` invocation, library commands
included, not just the offending plugin.

Check the names in use before you pick one:

```bash
java -jar build/libs/mystic-crypt-ui-*-all.jar --cli --help
```

The library brings its own set (hash, verify, keygen, kem, checksum, der2pem, obfuscate,
disentangle, cert, keystore, sign, verify-signature at the mystic-crypt version currently consumed,
plus picocli's `help`), and the other plugins add theirs (`filecrypt`, `keyx`, `share`). Pick a name
that is in neither list, and remember that a library update can introduce a new one: when a plugin
command duplicates a name the library later takes, the CLI breaks on the next dependency bump.
`MysticCryptUiCliTest` pins a handful of library command names for exactly this reason.

### A plugin built against another version of the host

A class or a method of the host that is gone does not show when the plugin is loaded, but when its code
runs into it: the JVM throws a `NoClassDefFoundError`, an `AbstractMethodError` or a `NoSuchMethodError`,
which are errors and no exceptions. The host treats them like an exception of the plugin: what the plugin
contributes there - its menu, its settings, its entry action, its commands - is left out and logged, and
the application and the other plugins go on.

### A plugin build writes no version of the plugin API or the host

`make publish-local` puts the versions of `gradle.properties` into the local Maven cache,
`pluginApiVersion` and `projectVersion`. A plugin build takes both from `gradle/plugin-versions.gradle`. A
version written out in a `build.gradle` fails to resolve after the next bump, or compiles against a jar
that an earlier build left in the cache.

### Every plugin build formats with the host's Spotless rules

The plugin builds are standalone (their own `settings.gradle`), and the root `settings.gradle` does not
include them, so `make spotless-java` formats the host sources only. Each plugin build applies the
Spotless plugin and `gradle/plugin-formatting.gradle`, which uses the host's formatter, import order and
MIT license header (#666). The plugin targets of the Makefile run `spotlessCheck` with the tests
(`PLUGIN_TESTS`), so `make plugin-<name>`, `make plugins` and CI fail on a plugin source the host's rules
would reformat or that lacks the header. To fix one, run `./gradlew -p plugins/<name>-plugin
spotlessApply`. A new plugin build takes both lines from an existing one:
`alias(libs.plugins.spotless.plugin.gradle)` in `plugins { }` and
`apply from: '../../gradle/plugin-formatting.gradle'`.

### What a plugin may use of the host

A plugin may use the types under `io.github.astrapi69.mystic.crypt.plugin.api`, and the libraries the host brings
(section 3). Every other class of the host is its own business: it can be renamed or removed with any change.

The plugin API is an artifact of its own, `io.github.astrapi69:mystic-crypt-ui-plugin-api`, built from the directory
`plugin-api/`, a subproject of the host's build (#1092). A plugin compiles against it and never against the host. The menu
designer alone has the host's artifact instead, because it edits the application's own menu bar; no installer ships it.
`PluginApiIsAnArtifactOfItsOwnTest` fails for any other plugin that takes the host for its sources or the sources of its
tests, for an API type that names a class of the host, and for a class of the API that the application's own jar holds as
well. A test that needs the running host, as the signing of the release key plugin does, has it at run time only
(`testRuntimeOnly`, `zipTestRuntimeOnly`) and loads the class by its name.

`make check-plugin-boundary` reads every built zip with `jdeps`, the jars under its `lib/` included, and compares it with
`plugins/host-classes.txt`, which names the menu designer and nothing else. CI runs it after `make plugins`.

- **A use of a host class fails.** Take the class from a library or write it in the plugin. What several plugins
  need from the host goes into the plugin API, in a change of its own; what several plugins share and the host does not use
  is a library in their zips, as the certificate wizard is (section 11). The list gets no line for it:
  `PluginApiIsAnArtifactOfItsOwnTest` fails when it names another plugin than the menu designer.
- **A line whose use is gone fails as well.**
- **A copy of a host class in the zip fails.**

What the API has beside the extension points:

| from `io.github.astrapi69.mystic.crypt.plugin.api` | for |
|---|---|
| `HostWindow` | opening a tool window, and the owner of a dialog (section 7) |
| `ToolForm` | the layout every tool window shares |
| `PluginNotice` | a sentence in the strip of the main window with a button, handed over by a `PluginNoticeContribution` (section 9) |
| `PluginSettingsStore` | the plugin's settings (section 8) |
| `OwnedDialogs` | a message or a question in front of the window that asks |
| `TextAsWritten` | a name from outside in a label, a table or a file dialog, shown as it is written |
| `OverwriteConfirmation`, `OverwriteDecision`, `DataClass` | the question before a file is replaced |
| `OwnersFile` | a file only its owner may read |
| `ClipboardSecret` | a secret that a field took from the clipboard by a paste, cleared unless something else is there now |
| `EnDecryptPanel` | two text areas and the buttons between them, for encrypting and decrypting a text |
| `OpenPgpSigner`, `OpenPgpSigningRequest`, `OpenPgpSigningAnswer` | signing a file with OpenPGP in a hardened process of the host, handed to an `OpenPgpSignerContribution` |
| `OpenPgpKeyMaintenance`, `OpenPgpRevocationCertificateRequest`, `OpenPgpSubkeyRequest`, `OpenPgpSubkeyExtensionRequest`, `OpenPgpSubkeyRevocationRequest`, `OpenPgpKeyCopyRequest`, `OpenPgpKeyMaintenanceAnswer` | making the revocation certificate of an OpenPGP key, making a signing subkey for it, giving a subkey a later expiry, revoking one that was replaced or that somebody else may have, copying its secret keys and signing a probe with one, in a hardened process of the host, handed to an `OpenPgpKeyMaintenanceContribution` |

A new type goes to `plugin-api/src/main/java`, its texts to `plugin-api/src/main/resources/pluginapi`, and its tests to
the host's `src/test/java` under the same package, since they use the host's test support. The Javadoc is what the author of
a plugin reads: a public member without one fails the build.

`pluginApiVersion` in `gradle.properties` is the version of the API, by Semantic Versioning and independent of the
application's: a type or a method that goes or changes is a new major version, a new one is a minor version. 1.0.0 is not
released yet, and until it is, a change needs no new version. Nothing checks yet that the version goes up with a change.
A new major version needs a new `plugin.requires` in every plugin, once the plugin was built and tested against it.

The menu designer is exempt, with its reason in the list. A class that is only named in a string, for reflection, is not
seen.

### The version of a plugin

The version stands in one place, `plugin.version` in the plugin's `plugin.properties` (#1614). A new
version is a change of that line and of nothing else:

| Who needs the version | How it gets it |
|---|---|
| `build.gradle`, and with it the name of the zip | `pluginVersionOf` of `gradle/plugin-version.gradle` |
| `install.xml` | `@{<plugin>.version}`, filled in by `gradle/izpack.gradle` |
| signing, the SBOM and `verify-installer` | `scripts/shipped-plugin-zips.py` |
| the end-to-end tests | `BuiltPluginZip` |

`PluginVersionStandsInOnePlaceTest` fails when a build or `install.xml` writes a version out, and
`BuiltPluginZipsCarryTheirVersionTest` when a built zip and its descriptor disagree. A build of a new version
deletes the zip of the version before from `build/plugin-dist`, with its signature.

A plugin that changes gets a new version, by [Semantic Versioning](https://semver.org/spec/v2.0.0.html). What
counts as its public API is what a person uses it through: its menu items, its commands, its settings, and the
files it reads and writes.

| Change in the plugin | New version |
|---|---|
| a command, an option, a setting or a file that worked before no longer does | major: 2.0.0 |
| something new, or a file it writes that the version before cannot read | minor: 1.1.0 |
| everything else that changes the zip: a fix, a text, a newer library inside it | patch: 1.0.1 |

The version goes up in the pull request that changes the plugin, and once for each release: a second change
before the same release raises it again only if it needs a higher step. A plugin whose zip is the same as in the
last release keeps its version. The versions of the plugins are independent of the version of the application.

The release gate checks it: a forced run of `gradle.yml` compares every shipped zip, entry by entry, with the one in the
published installer of the release before (`make check-plugin-versions RELEASE=8.20`, `scripts/check-plugin-versions.py`).
A plugin that changed and has no higher version turns the gate red and is named with the entries that changed. Which
step a change needs is not checked.

---

## 17. Checklist for the pull request

- [ ] `plugins/{name}-plugin/` with `settings.gradle`, `build.gradle` (JDK 25 toolchain, the plugin API and
      all libraries `compileOnly`, the pf4j `annotationProcessor` line, `pluginZip`, and the Spotless
      plugin with `gradle/plugin-formatting.gradle`, section 16).
- [ ] `plugin.properties` with `plugin.id`, `plugin.class`, `plugin.version`, `plugin.provider`,
      `plugin.description`.
- [ ] The `Plugin` subclass with the `(PluginWrapper)` constructor.
- [ ] Support class with the logic, no Swing types in its signatures, crypto from the libraries.
- [ ] `@Extension` menu contribution with `getMenuName()`, and a panel bound to a model with named
      components.
- [ ] `@Extension` settings contribution: every setting editable or marked INTERNAL, every declared
      setting actually read somewhere.
- [ ] Optional `@Extension` command contribution: `mixinStandardHelpOptions` everywhere, a name that
      collides with nothing, output through `spec.commandLine().getOut()`.
- [ ] Tests: support round trip and refusals, commands through picocli, settings against a temp
      configuration directory, panel constructed headless if there is a panel, and at least one
      `*UiTest` in the host.
- [ ] Makefile: directory variable, `.PHONY`, `plugin-{name}` target, entry in `plugins:`, `cp` line
      in `plugins-install`.
- [ ] `src/main/izpack/install.xml`: `singlefile` entries, the names in `updatecheck`, the pack description.
- [ ] `AbstractUiTest`: the `*_ZIP` constant.
- [ ] `make plugin-{name}` green, `make test` green, `make test-e2e` green under the Xvfb harness.
- [ ] Conventional commit citing the issue, PR against `develop`.

---

## Reference: the files this page is built on

| Purpose | File |
|---|---|
| Extension points | `plugin-api/src/main/java/io/github/astrapi69/mystic/crypt/plugin/api/PluginMenuContribution.java`, `PluginSettingsContribution.java`, `PluginCommandContribution.java`, `PluginNoticeContribution.java` |
| Plugin manager creation, menu refresh | `src/main/java/io/github/astrapi69/mystic/crypt/MysticCryptApplicationFrame.java` |
| The "Plugins" menu | `src/main/java/io/github/astrapi69/mystic/crypt/DesktopMenu.java` |
| Settings storage and the settings tabs | `plugin-api/src/main/java/io/github/astrapi69/mystic/crypt/plugin/api/PluginSettingsStore.java`, `src/main/java/io/github/astrapi69/mystic/crypt/settings/PluginSettingsPanel.java`, `PluginsSettingsPanel.java`, `SettingsPanel.java` |
| The command line | `src/main/java/io/github/astrapi69/mystic/crypt/ui/cli/MysticCryptUiCli.java` |
| Example plugin, full set of contributions | `plugins/secret-sharing-plugin/` |
| Example plugin with a panel test and a mixin command | `plugins/file-crypt-plugin/` |
| Build, install and installer wiring | `Makefile`, `src/main/izpack/install.xml`, `gradle/izpack.gradle` |
| E2e wiring | `src/e2eSupport/java/io/github/astrapi69/mystic/crypt/ui/AbstractUiTest.java`, `PluginLoadingUiTest.java`, `SecretSharingUiTest.java` |
