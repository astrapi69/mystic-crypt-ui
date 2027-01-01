# Building, packaging and releasing

Developer documentation for `mystic-crypt-ui`. Everything below is derived from the build
files in this repository: `Makefile`, `build.gradle`, `gradle.properties`, the include
files under `gradle/`, `src/main/izpack/install.xml` and `.claude/rules/release-workflow.md`.

## Prerequisites

- **JDK 25.** `build.gradle` sets both `sourceCompatibility` and the Java toolchain from
  the `projectSourceCompatibility` property in `gradle.properties`, which is `25`.
- **A pinned `JAVA_HOME`.** The `Makefile` takes the JDK that `.sdkmanrc` names, from the
  user's SDKMAN! directory:

  ```makefile
  PINNED_JAVA_HOME := $(HOME)/.sdkman/candidates/java/$(shell sed -n 's/^java=//p' .sdkmanrc)
  JAVA_HOME := $(if $(wildcard $(PINNED_JAVA_HOME)),$(PINNED_JAVA_HOME),$(JAVA_HOME))
  ```

  The comment above it states the reason: the shell's `JAVA_HOME` (for example sdkman's
  "current") may point at an older JDK, and running the JDK-25-built jar on it fails with
  `UnsupportedClassVersionError`. Every Make target prefixes its Gradle call with this
  value. Where that JDK is not installed, the shell's `JAVA_HOME` is taken; packaging takes no
  such fallback and stops.
- **The Gradle wrapper.** `gradle/wrapper/gradle-wrapper.properties` pins the version and its
  checksum. Always call `./gradlew`, never a system Gradle.
- **Python 3.9 or newer** for `scripts/merge_pr.py` and its test suite
  `scripts/merge_pr_test.py` (standard library only, no packages). `make merge-pr` runs the
  script, `make plugins` runs the suite, so the CI build job needs it too (the GitHub runner
  ships it).
- **Xvfb, fluxbox, wmctrl, xdpyinfo, xprop and ss for any test run.** Every test task gets a virtual
  display from the own-display Gradle plugin (astrapi69/own-display-gradle-plugin, #741), locally and
  in CI alike, and never uses the desktop's (#505); `ss` (iproute2) names the listener on the
  display's socket (#597). See `.claude/rules/lessons-learned.md`.

## The version lives in exactly one place

`projectVersion` in `gradle.properties` is the only hand-edited version field:

```properties
projectVersion=8.2-SNAPSHOT
```

Everything else derives from it:

| Consumer | How it derives the version |
|---|---|
| `build.gradle` | `version = "$projectVersion"` |
| Jar manifest (`gradle/packaging.gradle`) | `Manifest-Version` and `Implementation-Version` from `project.version` |
| Fat jar file name | `mystic-crypt-ui-<projectVersion>-all.jar` (classifier `all`) |
| IzPack installer (`gradle/izpack.gradle`) | `app.version` and `app.subpath` from `${projectVersion}`; output file `build/distributions/mystic-crypt-ui-<projectVersion>-installer.jar` |
| `install.xml` | reads `@{app.version}` for `<appversion>` and for the jar it packs |
| Release tag (`gradle/tagging.gradle`) | `RELEASE-${project.version}` |
| Release-vs-snapshot switches | `def releaseVersion = !version.endsWith("SNAPSHOT")` in `gradle/packaging.gradle` and `gradle/publishing.gradle` |

That last line is worth internalising: **the string `SNAPSHOT` in `projectVersion` is the
switch** that decides whether jars get signed, whether the Maven publication is signed,
and whether publishing goes to the Sonatype releases or the snapshots repository.

The signing keys are on the maintainer's machine and nowhere else - not in the repository
and not in the CI secrets, deliberately - so **a release is always cut locally**. What that
costs the runner is covered since #431: on a release version, a publish to the LOCAL Maven
repository without a signing key signs nothing and prints that it did not. A publish to a
remote repository without one used to fail; there is no remote repository since #453. CI needs the local publish to build the
plugins (#333), and before this a version bump could not pass CI at all - it died in
`signMavenJavaPublication` with "No configured signatory" before a single test ran.

`.claude/rules/release-workflow.md` states the rule directly: "Version source:
`gradle.properties` (`projectVersion`), the ONLY hand-edited version field. Nothing else
carries an independent version literal; if one appears, fix the derivation, not the
literal."

### The version the info dialog shows

The info dialog takes its version from the running jar's manifest: `ApplicationInfo` reads
`Implementation-Version`, which the build writes from `projectVersion`, and shows "development"
when the jar has none. No second literal exists to be edited at release time; the two the
dialog once carried (`InfoJPanel.version.value` in `messages.properties` and in `DesktopMenu`)
went with #115.

## Make targets by purpose

Every target is described on its own rule line in the `Makefile`, after `##`, with the group it
belongs to: `make` or `make help` prints them all, grouped into start, build, test, plugins,
quality and release. That list is the reference; this section does not repeat it, because a copy
of it here drifted from the Makefile within weeks (#911). `MakefileTargetsAreDescribedTest` fails
on a target without a description and on a target this page, the README, `docs/development.md` or
`CLAUDE.md` names that the Makefile does not have. Which target to run for what, with or without
tests, is in [development.md](development.md).

Every target runs `./gradlew` with the Makefile's `JAVA_HOME` and appends `GRADLE_FLAGS`. What the
one-line descriptions cannot say:

- `make build` cleans, because `createAllDependendiesJar` declares `dependsOn: [clean, ...]`;
  `make all-dependencies-jar` builds the same jar without the clean and without signing, and is
  what `make run` uses.
- `make build-full` is the local equivalent of CI: every plugin with its tests, the release jars
  the compatibility tests read, the runnable jar, then `./gradlew build`.
- The broken bootRun target is gone: it installed the plugins into the real profile and then
  called a Gradle task this build does not have (#918). `make run` is the path that is wired end
  to end, and a start in the real profile is what the installed release is for.

### Tests

Mutation testing has no Make target and never runs locally: `mutation.yml` runs it in CI
(`gh workflow run mutation.yml --ref <branch>`). Its scope is configured in
`gradle/mutation-testing.gradle` and is deliberately limited to headless logic classes (menu,
lock, vault, KeePass converters, settings, the signing in a hardened child process), never the Swing UI.

Test configuration worth knowing (from `gradle/testing.gradle` and `build.gradle`):

- `useJUnitPlatform()` and `forkEvery = 1`. Each test class gets a fresh JVM, because the
  UI tests drive the process-wide `MysticCryptApplicationFrame` singleton and register
  listeners on the static `ApplicationEventBus`.
- `test` is ordered with `mustRunAfter(tasks.named("jar"))`.
- `awt.robot.screenshotMethod` is set to `x11`, so a Wayland session does not raise the
  XDG portal "share your screen" dialog on every UI-test run.
- `-Dmystic.crypt.ui.test.mode` is forwarded from the Gradle JVM into the forked test JVM
  only when it is set on the command line.
- `check.dependsOn jacocoTestReport`, so any `build`/`check` run also produces the
  coverage report.

### Formatting and license headers

The Spotless Java step uses `src/test/resources/spotless/importorder.properties` and the
Eclipse config `src/test/resources/spotless/alpharo-formatter.xml`; the `misc` format
covers `*.gradle`, `*.md` and `.gitignore`. Never hand-format against the formatter. Since #686
Spotless also writes and checks the license header of every Java source of the host build, from
`src/test/resources/spotless/license-header.txt`; `make license-format` is the same as
`make spotless-java`.

### Internal plugins

Each feature plugin lives under `plugins/{name}-plugin/` and is built as a standalone
Gradle build against the plugin API published to the local Maven repository, or, where it still
uses a class of the host outside the API, against the host: every
`make plugin-<name>` runs `make publish-local` first, then the plugin's tests and `pluginZip`.

The Makefile `plugins:` target is the canonical inventory of internal plugins; do not
count them from any document, read that target. Each plugin directory is bound to a
`PLUGIN_*_DIR` variable at the top of the Makefile, and `PLUGIN_INSTALL_DIR` is
`$(HOME)/.config/mystic-crypt-ui/plugins`.

The plugin API, `plugin-api/`, is a subproject of the host's build with an artifact of its own,
`io.github.astrapi69:mystic-crypt-ui-plugin-api:<pluginApiVersion>` (#1092): the types a plugin may use of
the application ([plugin-development.md](plugin-development.md), "What a plugin may use of the host"). The
host depends on it, and the runnable jar holds its classes like those of every library.

The certificate wizard, `certificate-wizard/`, is a second subproject,
`io.github.astrapi69:mystic-crypt-ui-certificate-wizard:<certificateWizardVersion>`. The host does not depend on
it: the certificate and the key generation plugin show it, and each brings its jar under `lib/` of its zip. Its
tests are its own, and `./gradlew test` runs them with the host's.

All three must be published locally first because the plugins compile `compileOnly` against the API, or the
host, plus each library their panels use directly. `gradle/plugin-versions.gradle` reads the three versions
from the root `gradle.properties`, and no plugin build repeats one as a literal (#217). From
`plugins/checksum-plugin/build.gradle`:

```gradle
apply from: '../../gradle/plugin-versions.gradle'

dependencies {
    compileOnly "io.github.astrapi69:mystic-crypt-ui-plugin-api:$pluginApiVersion"
    ...
    compileOnly libs.pf4j
    annotationProcessor libs.pf4j
}
```

The plugin's Java toolchain must stay at the level of the API and the host (the plugin sets
`JavaLanguageVersion.of(25)` with the comment that a lower toolchain's javac cannot read
JDK 25 class files from the compile classpath).

`pluginZip` packages the layout the host's `DefaultPluginManager` expects, that is
`plugin.properties` at the zip root and the compiled classes under `classes/`:

```gradle
tasks.register('pluginZip', Zip) {
    archiveFileName = "obfuscation-plugin-${version}.zip"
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

Each plugin has a version of its own, independent of `projectVersion`. It stands in one place,
`plugin.version` in the plugin's `plugin.properties`: the plugin build reads it with
`gradle/plugin-version.gradle`, `install.xml` names the zips with `@{<plugin>.version}`, and
`scripts/shipped-plugin-zips.py` prints the resulting paths for the targets that sign and check
them. When it goes up is described in [The version of a
plugin](plugin-development.md#the-version-of-a-plugin).

### Packaging and installer

The installer ships the internal plugin zips (pack `plugins` in `src/main/izpack/install.xml`),
except the menu designer, each with a detached signature `<zip>.asc` by the plugin signing subkey
(#1093). The zips are built by `make plugins` and signed by `make sign-plugin-zips`, which only the
maintainer runs, on the signing machine: it builds the application too and starts its `sign-openpgp`
once, in the [hardened mode](wiki/The-Command-Line.md#the-hardened-mode), for all zips, so the
passphrase is typed once, and gpg takes no part (#1447). `make izpack-installer` and `make izpack-installer-signed`
build neither, they pack the signed zips as they are, and stop at `check-plugin-zip-signatures` when
a zip, a signature, or a good signature by that subkey is missing, so a rebuilt zip cannot slip in
under the signature of another. The release steps pin the subkey's fingerprint once, as
`plugin_subkey` in `scripts/verify-installer.sh` (made 2026-12-23, expires 2028-12-22); should it
be the all-zero placeholder, signing and packing refuse. The application pins the same subkey in
`PluginTrust`, beside the certificate it embeds, and judges the installed zips by that certificate
alone; `make verify-installer` checks the zips in the installer against the certificate in the
application jar.
The installer targets also need the release keystore; see
[Building the installer](#building-the-installer).

## The fat jar

The runnable artifact is a fat jar, produced by `withAllDependendiesJar` in
`gradle/packaging.gradle` (the task name is spelled with the double "d", both here and in
`createAllDependendiesJar`):

```gradle
task withAllDependendiesJar(type: Jar) {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest.from jar.manifest
    archiveClassifier = "all"
    from {
        configurations.runtimeClasspath.collect { it.isDirectory() ? it : zipTree(it) }
    } {
        exclude "META-INF/*.SF"
        exclude "META-INF/*.DSA"
        exclude "META-INF/*.RSA"
    }
    with jar
}
```

The signature files of the bundled dependencies are excluded on purpose: a shaded jar that
keeps another party's `META-INF` signatures fails verification at startup.

The manifest is built in the `jar` block and carries, among others, `Main-Class` from the
`mainClass` property in `gradle.properties`
(`io.github.astrapi69.mystic.crypt.StartMysticCryptApplication`), `Implementation-Version`
from `project.version`, build timestamp, JDK and OS. It declares no `Add-Opens`: the one it
carried was for KeePassJava2's Simple model, which the application no longer uses (#408).

The aggregate task fixes the order:

```gradle
task createAllDependendiesJar(dependsOn: [clean, withAllDependendiesJar, jar]) {
    withAllDependendiesJar.mustRunAfter(clean)
    jar.mustRunAfter(withAllDependendiesJar)
}
```

`jar` runs **after** the fat jar deliberately: the signing step hangs off `jar.doLast` and
signs everything sitting in `build/libs` at that moment, the fat jar included.

## Signing configuration

### Where it comes from

The keystore coordinates are not in this repository. `gradle.properties` only holds the
**names** of the properties to look up:

```properties
############################
# keystore properties keys #
############################
mysticCryptStoreFile=release.mystic-crypt.store.file
mysticCryptStoreType=release.mystic-crypt.store.type
mysticCryptStorePassword=release.mystic-crypt.store.password
mysticCryptKeyPassword=release.mystic-crypt.key.password
mysticCryptKeyAlias=release.mystic-crypt.key.alias
```

`gradle/packaging.gradle` then resolves that indirection with
`project.property("$mysticCryptKeyAlias")` and friends. So the five keys a developer sets
in their **private** Gradle properties file outside this repository, normally
`~/.gradle/gradle.properties`, are:

| Property key | What it names |
|---|---|
| `release.mystic-crypt.store.file` | path to the keystore file |
| `release.mystic-crypt.store.type` | keystore type, passed to `signjar` as `storetype` |
| `release.mystic-crypt.store.password` | keystore password |
| `release.mystic-crypt.key.password` | key password |
| `release.mystic-crypt.key.alias` | alias of the signing key |

**Their values are never committed to this repository, never printed by the build, and
never written to any log.** The build reads them only to hand them to Ant's `signjar` task
and reports nothing but whether the set is present or absent. Do not paste a value into an
issue, a commit, a CI variable dump, a chat message or a document, and do not add the
keystore file itself to the working tree; `.claude/rules/coding-standards.md` forbids
committing keys, keystores with real keys and passwords outright.

### When signing runs

```gradle
def releaseVersion = !version.endsWith("SNAPSHOT")
def createIzPackInstaller = project.property('createIzPackInstaller').toBoolean()
...
def signingConfigured = [mysticCryptKeyAlias, mysticCryptStoreFile, mysticCryptStorePassword,
                         mysticCryptKeyPassword, mysticCryptStoreType].every { project.hasProperty(it) }
```

Signing happens when `releaseVersion || createIzPackInstaller` is true **and** all five
properties are present. `createIzPackInstaller` is a property in `gradle.properties` and
ships as `false`.

The build fails open rather than hard, by design. The comment in the file says it: the
keystore properties live in the developer's private `gradle.properties`, never in the
repository, so a build that wants signing but has no keystore configured (CI, a fresh
clone, a contributor's machine) says so and produces an unsigned jar instead of failing.
The two messages you will see are `No signing configuration found, the created jar file is
not signed. Set the release.mystic-crypt.* properties to sign it.` and `Created jar file
is not signed. IzPackInstaller can not be created because it depends on signed jar.`

When it does run, every jar in `build/libs` is signed into `build/signed` through
`ant.signjar`, preserving last-modified timestamps.

Because the `jar` task's `doLast` reaches for script objects at execution time, the task
opts out of the configuration cache explicitly:

```gradle
jar.notCompatibleWithConfigurationCache(
        "jar signing doLast uses script objects at execution time")
```

### The other signing: the Maven publication

`gradle/publishing.gradle` applies the `signing` plugin to the publication, and only for a
release version:

```gradle
signing {
    if (releaseVersion) {
        sign publishing.publications.mavenJava
    }
}
```

This is Gradle's own signing plugin over the published artifacts, separate from the
`release.mystic-crypt.*` jar signing above.

## Building the installer

The IzPack configuration is split between `gradle/izpack.gradle` (the Gradle side) and
`src/main/izpack/install.xml` (the installer definition). The Gradle side:

```gradle
izpack {
    baseDir = file("$buildDirectory")
    installFile = file("src/main/izpack/install.xml")
    outputFile = file("$buildDirectory/distributions/$rootProject.name-${projectVersion}-installer.jar")
    compression = "deflate"
    compressionLevel = 9
    appProperties = ["app.group": "$groupPackage", ...]
}
```

`baseDir` is `build`, so every `src` path inside `install.xml` is relative to the **build
directory**, not to the source tree. That is why the installer definition refers to
`resources/main/doc/start.sh` (the processed resources under `build/resources/main`),
`signed/mystic-crypt-ui-<version>-all.jar` (the signed fat jar under `build/signed`) and
`../plugins/...` and `../README.md` (back out of `build` into the project).

`appProperties` are the `@{...}` placeholders in `install.xml`: `app.group`, `app.name`,
`app.title`, `app.version`, `app.java.version`, `app.author`, `app.author.email`,
`app.url` and `app.subpath`, all derived from `gradle.properties`, and `<plugin>.version` for every
plugin build, from the plugin's `plugin.properties`.

IzPack records for every packed file where it came from, by its absolute path, and the installer lays
the build directory down on the user's machine too, in `.installationinformation`. So `izPackCreateInstaller`
runs `scripts/installer-build-path.py remove` on it, which makes these paths relative to the project
(#920): `/<somewhere>/build/../README.md` becomes `build/../README.md`. The build
fails when it finds none or when one is left. `make verify-installer` checks the finished file again
(`build path`).

The IzPack Ant library is pulled in through its own configuration in
`gradle/dependencies.gradle`:

```gradle
izpack libs.izpack.ant
```

The installer jar does not start with IzPack's own class but with `InstallerStart`
(`src/installerStart`), which `gradle/izpack.gradle` puts into the finished jar before the
checksums are written. The installer holds English and German, and IzPack asks for one of them on
standard input even when it runs unattended; `InstallerStart` names English when an installation
with `-options`, `-options-system` or `-options-auto` names no language itself:

```bash
java -jar mystic-crypt-ui-<version>-installer.jar -options install.options
java -jar mystic-crypt-ui-<version>-installer.jar -options install.options -language deu
```

The windows and `-console` still ask.

### The three packs

`install.xml` defines:

1. `executables` (`required="yes"`): `CHANGELOG.md`, `LICENSE`, `README.md`, the icon, the
   `start.sh` / `start.bat` launchers, the `.desktop` entry, and the application jar as
   `<singlefile src="signed/@{app.name}-@{app.version}-all.jar" target="${INSTALL_PATH}/@{app.name}.jar" />`.
   The desktop entry is installed twice, into the install path and into
   `${USER_HOME}/.local/share/applications`, and both copies are `parsable` so that
   `${INSTALL_PATH}` is substituted into `Exec` and `Icon`; the Desktop Entry
   specification does not expand `~`, so the real path has to be written in. `Exec` runs
   `start.sh`, not `java`: a menu start has no terminal and the session's PATH, whose `java`
   may be older than 25. `start.sh` takes the Java the installer ran on, which the parsable
   one-line file `installer-java-home` holds (IzPack's `JAVA_HOME` is the installing JVM's
   `java.home`), then the PATH's, needs 25 or newer, and otherwise names what it tried on
   standard error, in `zenity` or `notify-send` when present, and exits 1 (#1009). That
   search and the JVM flags are written once, in `find-java.sh`, which this pack installs
   and which `start.sh` and `mystic-crypt` source. `start.bat` and `mystic-crypt.bat` call
   `find-java.bat`, which this pack installs too and which has the same order and the same
   minimum of 25 (the installer's Java from `installer-java-home`, then the PATH's
   `java.exe`); once more, because a batch file cannot read them, the flags are in the two
   batch files. `start.bat` starts the found `javaw.exe` without a console window and, when
   no Java fits, shows the reason in a dialog (a PowerShell message box; `msg.exe` sends to
   Remote Desktop sessions, not to the local user) and exits 1 (#1195).
   `python scripts/windows_launcher_test.py` runs both batch files against stub `java.exe`
   and `javaw.exe` executables; it needs Windows, so it is not in `SCRIPT_TESTS` but runs
   on a Windows runner in `windows-launchers.yml`, which is not a required check.
   `python3 scripts/start_launcher_test.py` runs `start.sh` against stub `java` executables.
2. `commandline` (optional, preselected): the `mystic-crypt` and `mystic-crypt.bat`
   launcher scripts, which run the application jar's command line, the path
   `java -jar mystic-crypt-ui.jar --cli` takes, so the installed plugins' commands come with
   the library's. `mystic-crypt` resolves its own path, so a symlink to it works from any
   directory, and takes its Java from `find-java.sh` like `start.sh`; when none fits it says
   so on standard error only, without a dialog, and exits 1. Arguments, standard input and
   the command's exit code pass through. On Linux and macOS the pack runs
   `mystic-crypt-link.sh` after installing, which links the starter as
   `~/.local/bin/mystic-crypt` (creating the directory, never replacing a file of that name
   that is not a link to an installation of this application), and again before the
   uninstaller deletes the installation, which removes that link. Windows gets no PATH entry;
   `mystic-crypt.bat` is called in the installation directory and takes its Java from
   `find-java.bat` like `start.bat`; when none fits it says so on standard error only and
   exits 1 (#1195). `python3
   scripts/cli_launcher_test.py` runs the starter against stub `java` executables and the link
   script in a temporary home. Depends on `executables`.
3. `plugins` (optional, preselected): every internal plugin zip with its signature, installed into
   `${INSTALL_PATH}/plugins`, the folder beside the application's jar, which the application
   reads and never writes (#1612). Before 8.21 they went into
   `${USER_HOME}/.config/mystic-crypt-ui/plugins`, where they were gone with the settings; copies
   left there give way to the installed ones. Without this pack the "Plugins" menu stays empty
   until the user installs plugins by hand through Settings, Plugins, "Install from Zip...".
   Depends on `executables`.

**The plugin set in `install.xml` must match the Makefile `plugins:` list.** The release
gate in `.claude/rules/release-workflow.md` calls this out explicitly. The entries name the zips by
plugin and version, so a renamed plugin breaks the installer build with a missing-file error; a new
version does not, since the entries take it from the plugin's `plugin.properties`.

**An update removes the plugin zips of the version before.** The version is part of the file name, so
the new zip does not replace the old one. The `updatecheck` of the pack names every shipped plugin,
`plugins/<plugin>-*.zip` and its `.asc`: after the pack is installed, IzPack deletes the files these
names match and it has not just written, and leaves everything else in the folder alone.
`InstallerRemovesOldPluginZipsTest` holds the names to the zips the pack ships. A plugin the installer
stops shipping keeps its two lines, so that the update takes its zip away.

### What the installer needs in place

`make izpack-installer` runs four steps (the target in the `Makefile`): its prerequisite
`check-plugin-zip-signatures` refuses unless every shipped plugin zip, built by `make plugins` and
signed by `make sign-plugin-zips`, carries a good signature by the plugin signing subkey, and builds
no zip itself; `createAllDependendiesJar -PcreateIzPackInstaller=true`,
with the keystore's passwords from `scripts/with-signing-passwords.sh`, cleans and builds the
fat jar and signs it; `checksumInstaller`, which depends on `izPackCreateInstaller`, builds
the installer and then writes its `.sha256` and `.sha512` files next to it; and `make sbom`, which
writes the SBOM of the release beside it (see "The SBOM of a release" in `docs/development.md`). The SBOM
has no checksum files, its signature is its only protection, and what `verify-installer` can compare with the
installer has a limit: the application jar merges the host's libraries into one jar, so their names and versions
are compared with the list the build writes into it and their bytes never are; only the jars of the plugin zips
are compared by SHA-256. What the installer step reads from `build`:

- `build/resources/main/...`, that is a completed `processResources`, for the launchers,
  the desktop entry and the icon;
- `build/signed/mystic-crypt-ui-<version>-all.jar`, that is a signed fat jar, which
  requires `createIzPackInstaller=true` or a non-SNAPSHOT version **and** the keystore: its
  file, type and alias as `release.mystic-crypt.*` properties, and its two passwords from the
  environment `scripts/with-signing-passwords.sh` fills from the keyring, else from the two
  password properties (#579);
- the plugin zips under `plugins/*/build/plugin-dist/`, which the `plugins` prerequisite
  provides.

The two other targets:

- `make clean-build-installer` builds the plugins and the signed fat jar the same way, then runs
  `build izPackCreateInstaller`; it writes no checksums.
- `make izpack-installer-signed` checks the plugin zip signatures like `izpack-installer`, then runs
  `createIzPackInstallerFromSignedJar`, which orders the whole chain:

  ```gradle
  task createIzPackInstallerFromSignedJar(dependsOn: [clean, withAllDependendiesJar, jar, izPackCreateInstaller]) {
      withAllDependendiesJar.mustRunAfter(clean)
      jar.mustRunAfter(withAllDependendiesJar)
      izPackCreateInstaller.mustRunAfter(jar)
  }
  ```

  clean, then the fat jar, then `jar` (whose `doLast` signs everything in `build/libs` into
  `build/signed`), then the installer.

The result is `build/distributions/mystic-crypt-ui-<projectVersion>-installer.jar`.

`DEPLOYMENT-INFO.md` points at the project wiki for the IzPack walkthrough:
<https://github.com/astrapi69/mystic-crypt-ui/wiki/How-to-create-izpack-installer-with-gradle>

## Publishing

This application is not published to a remote repository. It is distributed as an installer,
and it has never been on Maven Central. `gradle/publishing.gradle` builds one publication,
`mavenJava`, with `artifactId` set to the root project name, the main component plus a
`sourcesJar` and a `javadocJar`, and a full POM (name, description, url, organization, issue
management, license, developer, scm), all assembled from `gradle.properties` values. Its only
target is the local Maven repository, through `make publish-local`, which publishes the plugin API and the
certificate wizard with it (`plugin-api/build.gradle`, `certificate-wizard/build.gradle`;
`gradle/publication.gradle` holds what the three POMs say alike).

Until #453 the file also declared a remote repository: the OSSRH staging endpoint for a release
version, which was shut down, and the snapshot repository otherwise. No release ever went there.
It was removed rather than moved, because nothing needs the host as a Maven artifact. If that
changes, the host gets the libraries' Central Portal shape (`com.gradleup.nmcp`, `USER_MANAGED`)
and a snapshot run before anything depends on it.

Note also `gradle/repositories.gradle`, where `mavenLocal()` is **off unless asked for**:
`./gradlew build -PuseMavenLocal`. Anything in the local repository otherwise wins over Maven
Central, so a snapshot published hours ago becomes what the build compiles against - on that
machine and nowhere else (#475). The handshake between the host and the plugin builds still
works without the flag, because every plugin build takes its repositories from
`gradle/plugin-repositories.gradle`, which keeps `mavenLocal()` scoped to the three modules it needs
from there - and, with the same `-PuseMavenLocal`, admits the family's libraries as well (#508):

```groovy
mavenLocal {
    content {
        if (providers.gradleProperty('useMavenLocal').isPresent()) {
            includeGroup('io.github.astrapi69')
        } else {
            includeModule('io.github.astrapi69', 'mystic-crypt-ui')
            includeModule('io.github.astrapi69', 'mystic-crypt-ui-plugin-api')
            includeModule('io.github.astrapi69', 'mystic-crypt-ui-certificate-wizard')
        }
    }
}
```

So without the flag a locally published library or chain snapshot cannot shadow Central for a
plugin, and with it `make bump-check GRADLE_FLAGS=-PuseMavenLocal` checks a crypt-data or
mystic-crypt candidate in the host and in every plugin before it is on Central.

## The release sequence

The binding sequence is `.claude/rules/release-workflow.md`; this page does not copy its steps,
because a copy here kept naming `vX.Y.Z` tags and a `make test` plus `make test-e2e` gate long
after the rules had moved on (#911). In short: capture the state and wait for confirmation, pick
the version per SemVer, run the dependency currency check in GitHub Actions
(`gh workflow run gradle.yml --ref develop -f dependency-updates=true`) and merge its bump pull
requests, assemble the changelog from `changelog.d/` and the `build(deps)` commits of the release, bump `projectVersion`, merge the release pull
request, run the gate in GitHub Actions on the merged state
(`gh workflow run gradle.yml --ref develop -f force=true`, which also fails when a plugin changed since the
release before and kept its version, and the same for `e2e.yml`, and the
double build with `gh workflow run reproducible-build.yml --ref develop`, and the unit suite on
Windows and macOS with `gh workflow run host-platforms.yml --ref develop`), build the
installer on the gated commit with `make without-slot TARGET=sign-plugin-zips PLUGIN_TESTS= PLUGIN_ZIP_TESTS= SCRIPT_TESTS=no`
(the maintainer signs the plugin zips) and then
`make without-slot TARGET=izpack-installer`, have
the maintainer sign it and the SBOM beside it with the release key's signing subkey, named by its fingerprint and `!`
(`gpg --armor --detach-sign --local-user`, the command in release-workflow.md step 5, #1108, #1110) and
check it with `make without-slot TARGET=verify-installer PREVIOUS=<last release>`, then
create the GitHub release as a draft, before the tag, with `--target` the gated commit and the installer, its
checksums, its signature, the SBOM and its signature, run the release smoke against that draft in GitHub Actions
(`gh workflow run release-smoke.yml --ref <ref> -f tag=RELEASE-X.Y.Z -f commit=<headSha>`, #1004), do the three things that stay by hand,
on the installer whose SHA-256 the smoke recorded (one look at the window, TC-0183, and the maintainer's real
database of the previous release opened with the installed candidate, saved and reopened), then `make tag-release`, push the tag and move `master` onto it, and publish the
very draft once the tag on GitHub names the gate's commit, every run of the tagged commit is green and the installer
downloaded from the draft passed `verify-installer` again (release-workflow.md, steps 5 to 8).

### Two things to know before you tag

- **Tag name.** `make tag-release` runs the `tagRelease` task in `gradle/tagging.gradle`, which
  creates the tag `RELEASE-${project.version}` with the message `New release in version
  ${project.version}` locally, signed with the release key's signing subkey, so only the maintainer can run it;
  without that subkey there is no tag. Pushing it is a step of its own. Every release tag of this
  repository has that name (#291).
- **Signing and the installer.** As soon as `projectVersion` no longer ends in `SNAPSHOT`,
  the `jar` task wants to sign; without the keystore it says so and leaves the jar unsigned. An
  installer build refuses instead: it needs the `release.mystic-crypt.*` properties for the
  keystore's file, type and alias, and its two passwords, which `make izpack-installer` takes from
  the keyring through `scripts/with-signing-passwords.sh` (#579).

## Comparing a release with a rebuild

Whoever wants to know whether a published installer was built from the published source builds its tag again
and compares the two (#920). Nothing of the release machine is needed for it: no keystore, no signing key.

```bash
git worktree add --detach ../rebuild-8.19 RELEASE-8.19
cd ../rebuild-8.19
./gradlew --no-build-cache publishToMavenLocal -x test
for plugin in plugins/*/; do ./gradlew --no-build-cache -p "$plugin" pluginZip -x test || break; done
./gradlew --no-build-cache withAllDependendiesJar
mkdir -p build/signed && cp build/libs/mystic-crypt-ui-*-all.jar build/signed/
scripts/stand-in-signatures.sh .
./gradlew --no-build-cache izPackCreateInstaller
cd -
python3 -I scripts/compare-release.py <directory>/mystic-crypt-ui-8.19-installer.jar ../rebuild-8.19
```

- `JAVA_HOME` is a JDK of the version `.sdkmanrc` of the tag names; the text of the release names it too.
- The script is run from a checkout that has it, since the older tags do not.
- `publishToMavenLocal` puts the host of that version into `~/.m2`, where the plugin builds look for it.
- Without the keystore the build says that the jar is not signed. That is what the comparison expects.
- The last three steps pack an installer from the unsigned jar and from files that stand in for the signatures of the
  plugin zips. It is there to be compared and never to be installed. The installers before 8.19 pack no signatures of
  plugin zips, so their tags have no `scripts/stand-in-signatures.sh` and need none.

`scripts/compare-release.py` passes only when

- every plugin zip in the installer is byte for byte the one the tag builds;
- the application jar holds the entries of the rebuilt one with the same content and no others, except for
  what signing adds: the signature files and the digests in the manifest;
- every other packed file, the launchers and licence texts among them, is a file of the tree, and the packs
  hold nothing besides packed files;
- the installer itself holds the entries of the rebuilt one with the same content and no others: IzPack's classes, the
  class it starts with, its manifest and what it reads from `resources/`, except for the records below.

It names every difference and ends with 1 then, and also when there is nothing it could compare.

What it does not cover:

- **Four records of IzPack**: `info`, `packs.info`, `vars` and `dynvariables` under `resources/`. They say, among
  other things, where each packed file goes, and two builds never write them alike: they hold the time of each packed
  file and lists whose order changes from build to build, and in the installers up to 8.19 the build directory as
  well. A release in which only these records were changed would pass.
- **Who released it.** That is what the signatures are for: `SECURITY.md` says how to check them.

Each published installer compared with a rebuild of its tag, on another machine and with another vendor's build of
the JDK (Ubuntu's 25.0.5.1+2, where the releases were built with Temurin):

| Release | Application jar | Plugin zips | Other packed files | The installer's own entries | Compared on |
|---|---|---|---|---|---|
| 8.17 | the same entries | 14 of 14 | 65 of 65 | not compared | 2026-12-27 |
| 8.18 | the same entries | 15 of 15 | 68 of 68 | not compared | 2026-12-27 |
| 8.18.1 | the same entries | 15 of 15 | 68 of 68 | not compared | 2026-12-27 |
| 8.18.2 | the same entries | 15 of 15 | 68 of 68 | 2836 of 2836 | 2026-12-28 |
| 8.19 | the same entries | 15 of 15 | 69 of 69 | 4008 of 4008 | 2026-12-28 |

## Continuous integration

A hotfix branch runs the workflow files of the release it was cut from, because GitHub takes a
workflow from the commit of the event, for a pull request its merge commit. `gradle.yml`, `e2e.yml`
and `lethenon-plugin-platforms.yml` name `hotfix/**` since 8.17 or earlier; `codeql.yml`,
`mutation.yml`, `reproducible-build.yml` and `windows-launchers.yml` name it from the first release
after 8.18.

Among the workflows under `.github/workflows/`:

- **`gradle.yml`** ("Java CI with Gradle"), on push and pull request against `master`,
  `develop` and `hotfix/**`. Temurin JDK 25, `gradle/actions/setup-gradle`, installs Xvfb,
  fluxbox, wmctrl, x11-utils and iproute2, builds the plugins and runs the compile, the unit tests and Spotless: the required
  check `build`. The three end-to-end suites run in **`e2e.yml`** ("UI tests") after every merge, nightly, on a
  pull request into a hotfix branch and by hand, since 2026-12-10 not on a pull request into `develop`; their
  test tasks bring their own display (#505), and a test without one fails instead of being skipped (#333).
  Every run of `gradle.yml`, green or red, uploads the reports and result files of the unit suite and of the
  plugin builds for 14 days.
- **`mutation.yml`** ("Mutation testing"), on `workflow_dispatch`, on a weekly cron
  (Mondays 04:17 UTC) and on pull requests into `master`, `develop` or a hotfix branch that touch the
  measured logic packages, their tests, `gradle/mutation-testing.gradle` or the workflow. It runs `./gradlew pitest`, writes killed / survived /
  not covered / total into the job summary from `build/reports/pitest/mutations.xml`, and
  uploads the HTML report. A run whose detected mutants differ from `mutation-baseline.txt` is red. It is kept off the push path on purpose: PIT reruns the
  covering tests for every mutation, so it is far slower than a normal build.
- **`reproducible-build.yml`** ("Reproducible build"), on `workflow_dispatch` and on pull requests into
  `develop` or a hotfix branch that change the workflow, `scripts/double-build.sh` or
  `gradle/reproducible-archives.gradle`, never on a push.
  The release gate starts it on the commit to be tagged (release-workflow.md, step 5).
  It runs `scripts/double-build.sh` in its `archives` mode: the host jars, the jar of the plugin API and every
  plugin zip are built twice from one commit, the second time in another language, time zone and directory, and compared by
  SHA-256. An artifact that differs or that only one build has, no artifact compared, or a build that
  failed fails the job; the table goes into the job summary. `-f commit=<tag or commit>` builds another
  commit than the head. The installer is not compared; "Comparing a release with a rebuild" above does
  that for a published one (#920).
- **`host-platforms.yml`** ("Host tests on Windows and macOS"), every night on develop since the maintainer's
  decision of 2026-12-28, and on `workflow_dispatch`, which is how the release gate starts it (#1111,
  release-workflow.md step 5); never on a pull request. On `windows-latest` and `macos-latest` it runs
  the unit suite headless (`java.awt.headless=true` set by an init script, so the own-display plugin gives no display), and a red suite fails the job. A test that
  needs a display carries `@NeedsADisplay` and is skipped there; a test that runs a shell script is skipped on
  Windows. On Linux neither skip happens, and `EveryTestTaskRunsOnTheBuildsOwnDisplayTest` fails a unit suite
  that runs without the build's display. The job also runs a named selection of end-to-end tests about files,
  paths and charsets, on the runner's display, which own-display 1.1 takes because that step sets
  `OWN_DISPLAY_USE_THE_RUNNERS_DISPLAY=1`; they count, so a red or missing result fails the job. Each outcome,
  its duration, the counts and the failed classes go into the job summary.
- **`release-smoke.yml`** ("Release smoke"), on `workflow_dispatch` only, with the inputs `tag` (`RELEASE-X.Y.Z`),
  `commit` (the full commit to be tagged, required) and `previous` (optional). Part of the release run (#1004,
  release-workflow.md step 5), against the signed installer of a release, a draft made before the tag or a
  published one. The first release whose draft it read was 8.20 (run 52736554270, `draft=true` in the log of
  `fetch`). Three jobs: `fetch` (`contents: write`, no project code) downloads the installer, its two
  checksum files and its `.asc`, checks the checksums, writes their SHA-256 into the job summary and hands the
  files on as an artifact kept one day; `smoke` (`contents: read`) checks the signature against the release
  signing subkey, installs the previous release and the candidate over it and runs `releaseSmokeTest`; `cleanup`
  (`actions: write` only) deletes the artifact when the smoke ends. The first step of `fetch` refuses a bad
  tag, previous release or commit before anything is read.
- **`wiki-mirror.yml`** ("Wiki mirror"), on push to `master` that changes `docs/wiki/**`, and on
  `workflow_dispatch`, never on a pull request. It runs `scripts/mirror-wiki.sh`, which clones the
  GitHub wiki with plain git, writes and deletes pages until the wiki holds exactly the pages of
  `docs/wiki/`, names every page written or deleted, and pushes; the list goes into the job
  summary. It needs `contents: write` and nothing else. A `docs/wiki/` without a page, a wiki it
  cannot clone and a refused push each fail the run (#869).

## Gradle build layout

`build.gradle` stays small and delegates:

```gradle
apply from: "gradle/apply-gradle-files.gradle"
```

which reads `gradle/gradle-files.list` line by line and applies each file. To add a new
build concern, add the file **and** its line in `gradle-files.list`, otherwise it is
silently not applied. The file itself is the current list; this page does not repeat it.

Dependency versions live in the version catalog `gradle/libs.versions.toml` and are
referenced as `libs.*` (libraries) and `libs.plugins.*` (plugins). `make
version-catalog-update` and `make version-catalog-format` maintain it;
`gradle/version-catalog-update.gradle` sets `sortByKey` and `keepUnusedVersions = true`.

### Configuration cache

`gradle.properties` turns on caching, parallel execution, configure-on-demand, file-system
watching and the configuration cache, and lets configuration-cache problems fail the build
(#1110):

```properties
org.gradle.caching=true
org.gradle.parallel=true
org.gradle.configureondemand=true
org.gradle.vfs.watch=true
org.gradle.configuration-cache=true
org.gradle.configuration-cache.problems=fail
```

`fail` is Gradle's recommendation: in warn mode Gradle stores cache entries even when problems are
present, which can lead to silently incorrect builds on a cache hit, while a task declared
incompatible with the cache does not fail the build on its problems (Gradle user guide, "Debugging
and Troubleshooting the Configuration Cache"). The setting was `warn` for the grgit plugin, which
started git processes at configuration time; the build no longer applies grgit (the tag task is a
plain `Exec` in `gradle/tagging.gradle`). The one task declared incompatible is `:jar`
(`jar.notCompatibleWithConfigurationCache(...)`, because of its signing step, which is not touched); the other
one, `:runtimeLicences`, was replaced by the CycloneDX SBOM of the host (`gradle/sbom.gradle`, #1110).

Measured on `f8ad3773`, the head of the pull request that made the switch, in GitHub Actions; no run
failed because of it. Java CI on the pull request (49770303522), forced (49770307850) and with the
dependency-update check (49770312664), the double build (49770323363), mutation testing (49770328469)
and the verification metadata (49770333335) all succeeded; the UI run (49770318335) wrote all three
suites and failed one test on the lost settings-tab click of #962, which is not a configuration-cache
problem. The Gradle invocations of the release that run only on the maintainer's machine ran on a
throwaway branch with a keystore made for the run (49770454507): `createAllDependendiesJar
-PcreateIzPackInstaller=true`, `checksumInstaller` and `tagRelease --dry-run` each ended in
`BUILD SUCCESSFUL` and wrote the installer and its two checksum files. The only problems any of these
runs reported are those of the two tasks declared incompatible then: `:runtimeLicences` (cannot serialize the
dependency handler) and the signing step of `:jar` (`Task.project` at execution time,
`gradle/packaging.gradle` lines 68 and 80 to 82).
