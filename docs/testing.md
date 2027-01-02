# How mystic-crypt-ui is tested

This page describes the test setup of this repository: which layers exist, what belongs
in each of them, how to run them, and what the CI gates actually check. The binding norms
(coverage targets, the round-trip duty, test naming) live in
[`.claude/rules/quality-checks.md`](../.claude/rules/quality-checks.md); this page
documents the machinery that enforces them.

Every command below assumes the repository root as the working directory.

---

## 1. The layers

`.claude/rules/quality-checks.md` draws the pyramid like this:

```
        /  E2E   \      Swing UI tests (AssertJ-Swing shape), few, critical flows
       / Integration\   whole features through real files/keystores (tmp dirs)
      /  Unit Tests  \  JUnit 5, business logic in isolation
     / Mutation (PIT) \ verifies tests actually catch bugs
```

In this repository the layers map onto directories as follows.

| Layer | Where it lives | What belongs there |
|---|---|---|
| Unit / integration, host | `src/test/java/io/github/astrapi69/mystic/crypt/**` | Vault format and file factories (`app/file/xml/`), KeePass converters (`keepass/`), menu layout (`menu/`), settings (`settings/`), locking and closing a vault (`lock/`, `vault/`), the hardened signing process (`hardened/`, `signing/`), the CLI wiring (`ui/cli/`), panel model checks (`panel/`), the build and its scripts (`tooling/`) |
| Unit / integration, plugin | `plugins/{name}-plugin/src/test/java/...` | The plugin's own support class, its settings contribution, its panel model binding. `lethenon-plugin` and `release-key-plugin` have a second suite, `src/zipTest`, which starts the plugin from its built zip |
| Construction smoke | `src/e2eTest/java/.../ui/*ConstructionSmokeTest.java` | Panels must build on the EDT with a valid model and lay out at least one child; no application launch |
| End-to-end (e2e) | `src/e2eTest`, `src/e2eLock` (locking, closing, ending) and `src/e2eKdbx` (the KDBX round trip), each `.../ui/*UiTest.java` extending `AbstractUiTest` from `src/e2eSupport` | Complete user flows through the real application: sign in, tree editing, KeePass import/export, save and reopen, settings, plugin tools. One Gradle task per source set - `e2eTest`, `e2eLockTest`, `e2eKdbxTest` - so each has its own cache key (#319). `PublishedReleaseSignatureUiTest` checks the signature of a published installer (`signedRelease` in `gradle.properties`, #1427): `make signed-release` fetches both, CI fails without them, a local run without network skips that one test |
| Release gate only | a test of `src/e2eTest` tagged `release-gate` | The vault of 10,000 entries in the window (`AVaultOfTenThousandEntriesUiTest`, #1112): left out of every run unless the build is given `-PreleaseGate`, which the forced manual run of `e2e.yml` passes (`gh workflow run e2e.yml --ref <ref> -f force=true`). Without the property the build declares every class with the tag on its own line as one that leaves no result (`ext.testClassesWithoutResult` in `gradle/testing.gradle`), so the result check does not fail the run over it; with the property the class must leave one; by hand locally, `./gradlew -PreleaseGate e2eTest --tests '*AVaultOfTenThousandEntriesUiTest'` |
| Shared by unit and e2e | `src/testSupport` | `TestPasswords`, the logging configuration, and the vaults the unit and the UI tests both write and read (`SampleVaults`, `TenThousandEntries`); a change here re-runs every suite |
| Mutation | configured in `gradle/mutation-testing.gradle` | Reruns the headless tests against mutated logic classes; never the Swing UI |
| Release smoke | `src/releaseSmoke`: `ReleaseSmokeTest` and the agent under `.../smoke/agent/`, set up in `gradle/release-smoke.gradle` | A published installer installed unattended into a throwaway home, the application started with the `Exec` line of the desktop entry it wrote, and a java agent in that JVM driving it with AssertJ Swing (#1004). `e2e.yml` runs it against the latest release: `scripts/fetch-release-jar.sh <version>` keeps the installer, then `./gradlew releaseSmokeTest -PreleaseSmokeVersion=<version>`. `release-smoke.yml` runs it against the signed installer of a release candidate, taken from the release's draft before the tag (`gh workflow run release-smoke.yml --ref <ref> -f tag=RELEASE-X.Y.Z -f commit=<headSha>`, release-workflow.md step 5) |

Two properties separate the bottom of the pyramid from the top:

* Tests below the e2e layer start no application. Most need no window; some declare that
  explicitly, for instance `FileCryptPanelTest`:

  ```java
  static
  {
      System.setProperty("java.awt.headless", "true");
  }
  ```

  A host test that does build a window or uses the clipboard carries `@NeedsADisplay`. On Linux it
  always runs, since every test task has a display (3.2); in the headless run of the unit suite on
  Windows and macOS (`host-platforms.yml`) it is skipped (#1111).

* Tests at the e2e layer need a graphical display, boot the real
  `MysticCryptApplicationFrame`, and are the repository's manual-testplan equivalent.

Cryptographic tests register BouncyCastle themselves rather than relying on the
application's startup having done it. The pattern is the same everywhere:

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

Fixtures are real: `@TempDir` directories, real keystores, real vault files, plus the
checked-in fixtures under `src/test/resources` (for example `test-db.kdbx`, used by the
KeePass import and round-trip tests), and the vaults older releases wrote, which the unit and
the UI tests share, under `src/testSupport/resources/compat/vaults`.

---

## 2. Running each layer

All Make targets set `JAVA_HOME` to the JDK `.sdkmanrc` names, where SDKMAN has it installed, and
fall back to the shell's `JAVA_HOME` otherwise. The pin wins on purpose (`:=`, not `?=`), because the
shell's JDK may be older, and the JDK-25-built jar then fails with `UnsupportedClassVersionError`.

`make` lists every target with its description, and a target that starts Gradle runs only inside the
build slot or with `make without-slot TARGET=<target>` (`docs/development.md`).

| Goal | Command | What it does |
|---|---|---|
| Everyday gate | `make test` | `./gradlew test` - the host's unit suite, no end-to-end test. Before it, the application jars of the releases the compatibility tests read are fetched; without network those tests skip locally and fail in CI |
| E2E | `make test-e2e` | Every plugin with its tests and zip, then `./gradlew e2eTest e2eLockTest e2eKdbxTest` |
| One e2e class | `./gradlew e2eTest --tests '*AddEntryUiTest'` | The task has to be the one whose source set holds the class; the plugin zips have to be built (3.7) |
| E2E, watchable | `make test-e2e-demo` | The same suites, each with `--rerun`, on the current display and with `-Dmystic.crypt.ui.test.mode=demo` |
| One plugin | `make plugin-{name}` | Publishes the host to the local Maven cache, then runs `spotlessCheck test pluginZip` in that plugin's build, `zipTest` too where the plugin has one |
| All plugins | `make plugins` | Every `plugin-{name}` target, then the tests of the Python scripts under `scripts/`; the target's list is the canonical plugin inventory |
| Coverage numbers | `make jacoco-report` | `./gradlew jacocoTestReport` (`build/reports/jacoco`); it depends on all four host suites, so it runs the end-to-end tests too |
| Mutation | `gh workflow run mutation.yml --ref <branch>` | In CI only, never locally; numbers in the job summary, HTML report in the artifact `pitest-report` |
| Full build with all checks | `make build-full` | Every plugin with its tests, the runnable jar, then `./gradlew build` (every host suite and Spotless), then the check for unused dependencies |

The four host suites are separate tasks over separate source sets: `test`, `e2eTest`, `e2eLockTest`
and `e2eKdbxTest`. `make test` runs only the first; `./gradlew build` runs all four, since `check`
depends on them. Each run ends with one line per suite, `<suite>: N classes, M tests, F failures,
E errors, S skipped`, and with `<suite>: executed in this build` for a suite that really ran: without
that line the counts come from the build cache or an earlier run (#306).

The plugins are **separate Gradle builds**, not subprojects: `settings.gradle` names the
host and two subprojects, the plugin API in `plugin-api/`, whose tests are in the host's `src/test`, and the
certificate wizard in `certificate-wizard/`, whose tests are its own and run with the host's as the suite
`certificate-wizard`, and each plugin carries its own `settings.gradle`. A plain `./gradlew test` therefore never compiles or runs plugin tests.
That is why `make plugin-{name}` depends on `publish-local`
(`./gradlew publishToMavenLocal -x test`): the plugin compiles and tests against the
artifact of the plugin API, or of the host, from the local Maven cache.

---

## 3. The end-to-end harness

This is the part that goes wrong, so it gets the detail.

### 3.1 What the test JVM is given

The three end-to-end tasks are registered in `gradle/testing.gradle`, all with the same settings:

* **`forkEvery = 1`**, a correctness setting, not a performance knob. The tests drive a process-wide
  singleton (`MysticCryptApplicationFrame`) and register listeners on the static
  `ApplicationEventBus`; one JVM per test class keeps both from leaking between classes. Without it
  classes pass in isolation and fail in a suite run. The unit suite `test` has no such fork: its
  classes share one JVM.
* **Limits.** Three minutes per test method, and a limit per suite (75 minutes for `e2eTest`, 20 for
  `e2eLockTest`, 10 for `e2eKdbxTest`), because a method limit cannot end a deadlock. Two minutes
  before a suite's limit a watchdog writes a thread dump of every test JVM into the log.
* **Declared inputs.** The plugin zips, the fixtures opened by path and, for `e2eTest`, the
  application's jars are inputs of the task. A file a test reads without a declaration here would let
  the build cache answer with an old result.

`build.gradle` and `gradle/test-jvms.gradle` add what every test JVM gets, the unit suite's too:

* `--add-opens java.base/java.util=ALL-UNNAMED`, for AssertJ-Swing's monitor, which reflects into
  `java.util.TimerTask`; the packaged application does not get it (#425);
* `awt.robot.screenshotMethod=x11`, since on Wayland `java.awt.Robot` would otherwise ask for
  permission to share the screen;
* `mystic.crypt.ui.test.mode` and `mystic.crypt.ui.test.skip.without.prerequisites`, forwarded: a
  system property on the Gradle JVM does not reach the forked test JVM by itself;
* English in its United States form, 512 MB of heap, and `TMPDIR` as `java.io.tmpdir` where it is set.
  `gradle/test-jvms.gradle` holds these for every plugin build too, with the measurements behind them.

### 3.2 The display

`AbstractUiTest` requires a display before every test, and a missing one **fails** the test:

```java
TestPrerequisites.requireADisplay();
```

It used to be an assumption, so a machine without a display skipped every UI test and the build
stayed green (#333). For a deliberate partial run by hand,
`-Dmystic.crypt.ui.test.skip.without.prerequisites=true` turns a missing prerequisite back into a
skip; nothing in this repository sets it.

The build provides that display itself, the same way in CI and on a desktop (#505). Every test
task of every Gradle build here - the host's `test`, `e2eTest`, `e2eLockTest` and `e2eKdbxTest`, and
each plugin build's `test` - gets it from the Gradle plugin `io.github.astrapi69.own-display`
(astrapi69/own-display-gradle-plugin, #741), applied in the host's `build.gradle` and in each plugin
build's. Its harness starts an Xvfb of its own, starts fluxbox on it, verifies with `wmctrl` that the
window manager answers (#322), and a hold command hands that display to the build; when the build
ends, the harness stops both. Each test task prints which display it ran on, and the harness's
output lands in `build/own-display/harness.log`. The plugin `io.github.astrapi69.test-results-complete`
beside it fails a test task in which a test class left no result (#699).

The family's other repositories whose tests open windows apply the same plugin, so their UI tests
never run on the desktop's display either (#599): swing-base-components, swing-model-components,
menu-action, roboter, swing-table-components and swing-tree-component, each with the runner
packages of the plugin's README in its CI workflow.

The harness measures that display rather than assuming it (#597). It takes it only when `ss` names
its own Xvfb as the listener on the display's socket - on a Wayland desktop XWayland serves `:1` as
well as `:0` - and a harness under another one checks the display it inherits against that
harness's Xvfb. While the tests run, it reads the `DISPLAY` every test JVM was started
with from `/proc`. A JVM on another display, or on none without `-Djava.awt.headless=true`, is
killed, the harness ends with exit 96, and every later test task of the build refuses to start. The
log names each test JVM it saw and the display it was on.

It does not use the display of the shell it is started from, whatever path starts it: on a desktop
that display is the person's real screen, and a run there does not hang, it finishes with the robot
typing on that screen (#504). Only `make test-e2e-demo` uses the current display, through
`E2E_USE_CURRENT_DISPLAY=1`. CI runs its Gradle builds and `make plugins` without `xvfb-run`; the
runner has no display at all, so a green run is evidence that the build brought its own.

The waits of the test sources date from before the harness brought its own display (#505), when the
suites ran on the desktop's. They stay, because the harness's own window manager moves windows and
hands over the focus too (#962):

```java
/**
 * Raises and focuses the given dialog. The window manager of the tests' display hands over the
 * focus in its own time, and without this the dialog can be left without it (#962)
 */
private void raiseAndFocus(DialogFixture dialogFixture)
{
    dialogFixture.moveToFront();
    dialogFixture.focus();
    UiTestSpeed.windowManagerSettle();
}
```

Three hazards are documented in the code and worth knowing before you
debug a hang:

1. **Focus races.** The window manager can move a dialog that was just shown, or leave another
   window active, between raising it and clicking in it. `UiTestSpeed.awaitSettled(...)` waits until
   the windows stand still, `UiTestSpeed.activate(...)` until the window is the active one, and
   `AbstractUiTest.awaitOptionPane()` does both for a question or a message (#962).
   `UiTestSpeed.windowManagerSettle()` is the older, fixed pause.
2. **Modal dialogs.** `SignInDialogSteps` states it: clicks whose listener opens a modal
   dialog are dispatched with `SwingUtilities.invokeLater`, because blocking on them
   through `GuiActionRunner.execute` "would deadlock the test thread against a dialog it
   is itself responsible for driving". Every step class follows this convention.
3. **`System.exit`.** The frame's close button and File > Exit end the application through
   `MysticCryptApplicationFrame.endTheApplication()`, whose last step is `System.exit(0)`. A test
   that reaches it ends its own JVM, and Gradle reads the exit code 0 as a clean finish: the
   running test counts as skipped, the rest of the class never runs, and the build is green (#288).
   Teardown therefore disposes the windows directly and never sends a closing event, and a class
   that left no result fails the task (`test-results-complete`, #699).

Pixel-coordinate robot input is avoided where it can be: text is set
through the components' own EDT API, which "fires the same listeners as typing", because
robot input proved unreliable while the tests still shared the desktop.

### 3.3 Per-test isolation

`AbstractUiTest.setUpUiTest` / `tearDownUiTest` give every test:

* a fresh `user.home`, pointed at a new temp directory, so the app under test never
  touches the real `~/.config/mystic-crypt-ui` (memoized sign-in, installed plugins,
  configuration). The original value is restored in teardown.
* a fresh AssertJ-Swing robot (`UiTestRobots.withNewAwtHierarchy()`, AssertJ-Swing's own but for
  roots that are null). The `FailOnThreadViolationRepaintManager` is deliberately not installed,
  because `StartMysticCryptApplication` constructs the frame off the EDT and the tests mirror that.
* a reset `MysticCryptApplicationFrame` singleton. The private static `instance` field is
  nulled by reflection before and after each test, so each test boots a completely fresh
  application.

Teardown order matters and is commented in place: `appThread.join(15000)` lets the application
thread finish building the UI, then all windows are disposed on the event thread, then the thread
has to end within another 15 seconds, or the test fails (#306). Only then

```java
robot.cleanUpWithoutDisposingWindows();
```

and not `robot.cleanUp()`, which would dispose windows through a window-closing path. At the end the
test fails when it opened a dialog without a parent window, unless it called
`expectWindowsWithoutParent()` (#63).

If a class reports fewer tests than it declares, or a test as skipped that clearly ran, suspect a
`System.exit` in the test JVM.

### 3.4 Launching and driving the application

`launchApplication()` starts `MysticCryptApplicationFrame::new` on a daemon thread (the
constructor blocks on the modal sign-in dialog), waits until the application reports that dialog open
(`AwaitStartup`), and finds it by title with a 15 second timeout. It leaves the frame's close
operation as it is, so a test that closes the window measures the application. The dialog matcher
requires `isShowing()` as well as the title, because the title is set by the `JDialog` constructor
before the content pane is filled.

Most tests do not start there but at one of the composed entry points:

```java
protected ApplicationSteps signInWithExistingDatabase(File databaseFile, String masterPassword)
{
    SignInDialogSteps signIn = launchApplication();
    signIn.requireOkDisabled().checkMasterPassword().typeMasterPassword(masterPassword)
        .browseApplicationFile(databaseFile).requireOkEnabled().okAndAwaitSignIn();
    return new ApplicationSteps(robot).awaitSignedIn();
}
```

The flow objects are `SignInDialogSteps`, `CreateMasterKeySteps`, `ApplicationSteps` and the other
`*Steps` classes of `src/e2eSupport`: one method per thing a real user does, composed by the tests
into complete flows. New e2e tests add a step method there rather than reaching into components
directly.

For use cases that only *start* from an existing database, `createDatabaseFileHeadless`
creates the vault file through the persistence layer without the UI; the UI creation flow
itself is covered by `CreateNewDatabaseUiTest`. For flows that span a restart,
`shutdownApplication()` joins the app thread, disposes the windows, resets the
singleton and waits for the start thread to end, so the same test can launch the application again.
`SaveAndReopenDatabaseUiTest` is the round-trip this exists for: import, save, shut down, sign in
again, assert the data is still in the tree.

### 3.5 How components are found

The main frame is normally never made visible. Menu actions are therefore not clicked
through the menu bar but fired through the item's **stable component name**:

```java
/** Finds a menu item by its stable name and fires it (the menu bar is never shown in tests) */
private void clickMenuItem(String menuItemName)
{
    JMenuItem menuItem = robot.finder().findByName(menuItemName, JMenuItem.class, false);
    SwingUtilities.invokeLater(menuItem::doClick);
}
```

Those names come from the `MenuId` enum, those of the help menu from the library's `BaseMenuId`.
`DesktopMenu` builds every item with
`.name(MenuId.SOMETHING.propertiesKey())`, and the steps call
`clickMenuItem(MenuId.IMPORT_KEEPASS.propertiesKey())`. The last argument of `findByName`
is AssertJ-Swing's `requireShowing` flag, passed as `false` here precisely because the
menu bar is not on screen; lookups for components in a visible window pass `true`.

Panel components are named in the production sources, one `setName` per component, for
example in `NewMasterPwFilePanel`:

```java
btnOk.setName("btnOk");
cbxMasterPw.setName("cbxMasterPw");
txtMasterPw.setName("txtMasterPw");
btnApplicationFileChooser.setName("btnApplicationFileChooser");
```

and used through the fixtures by that name: `dialog.button("btnOk")`,
`dialog.checkBox("cbxMasterPw")`, `dialog.textBox("txtMasterPw")`,
`frame.textBox("txtSourceFile")`, or via the finder when a specific type is needed:

```java
frame.robot().finder().findByName("pwdFile", javax.swing.JPasswordField.class, true)
    .setText(PASSPHRASE);
```

These names are load bearing beyond the tests. `MenuLayoutSupport.ACTION_ID` uses the
component name as the action id in the exported menu XML:

```java
public static final Function<AbstractButton, String> ACTION_ID = button -> button
    .getName() != null ? button.getName() : "text:" + button.getText();
```

Renaming a component therefore breaks both the tests that address it and the saved menu
layouts that reference it. Treat a component name as API.

What cannot be addressed by name is addressed by title, always combined with
`isShowing()`: dialogs through `WindowFinder.findDialog(...)` with a `GenericTypeMatcher`,
file choosers through `JFileChooserFinder`, plugin tool windows through the desktop pane's
internal frames (`findInternalFrameByTitle`). Buttons in generic message dialogs are
matched by text (`JButtonMatcher.withText("OK")`), since those are created by Swing and
carry no name.

Waiting is done on conditions, not on fixed sleeps, for example:

```java
Pause.pause(new Condition("application model is signed in")
{
    @Override
    public boolean test()
    {
        MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame.getInstance();
        return applicationFrame != null && applicationFrame.getModelObject() != null
            && applicationFrame.getModelObject().isSignedIn()
            && applicationFrame.getApplicationPanel() != null;
    }
}, 15000);
```

The end of the start is not such a condition to poll for. The menu bar exists long before the plugins
have added their entries and the items are enabled, so a test waits for the application's own report
with `awaitApplicationInitialized()` (#522).

### 3.6 Pacing: fast mode and demo mode

`UiTestSpeed` has two modes, selected with the `mystic.crypt.ui.test.mode` system property:

* **fast** (default): `UiTestSpeed.step()` is a no-op, `windowManagerSettle()` pauses 80 ms.
* **demo** (`-Dmystic.crypt.ui.test.mode=demo`, i.e. `make test-e2e-demo`): `step()` pauses
  600 ms and `windowManagerSettle()` 400 ms, so a run is paced like an unhurried user. It is the
  one run that uses your own display. This is the fastest way to see what a failing flow actually
  does.

### 3.7 Tests that need built plugin zips

E2E tests for plugin features install a **built plugin zip** into the isolated config
directory before launching the app:

```java
protected void installPluginRequiringItBuilt(Path pluginZip) throws IOException
{
    TestPrerequisites.requireBuiltPluginZip(pluginZip);
    File pluginsDir = new File(tempHome, ".config/mystic-crypt-ui/plugins");
    ...
    signWithTheThrowawayKey(installed);
}
```

The zip paths are constants on `AbstractUiTest`, made by `BuiltPluginZip`
(`plugins/{name}-plugin/build/plugin-dist/{name}-plugin-{version}.zip`, matching the
`pluginZip` task, with the version of the plugin's `plugin.properties`). A zip that is not built
**fails** the test (#333): run `make plugins` first, as `make test-e2e` does. The application starts
a plugin zip only when a trusted key signed it or the user accepted it, so the helper signs the copy
with a key made for this JVM and hands the public key to the application through the trust file of
the temporary home (#1093).

`installEveryPluginRequiringItBuilt(...)` installs the zip of every directory under `plugins/`, so a
new plugin joins the tests that call it by existing.

---

## 4. Plugin suite versus host suite

The split follows the layer rule from `.claude/rules/architecture.md`: logic lives in support
classes, the UI only wires. How much of the pattern below a given plugin has depends on how much
it does: most plugins have a `*SettingsContributionTest`, those with a panel to fill in have
binding tests, those that do work of their own have a `*SupportTest`.
`ls plugins/*/src/test/java/**/` is the honest answer for any given day.

**The plugin's own suite** (`plugins/{name}-plugin/src/test`, run by `make plugin-{name}`
or `make plugins`) starts no application and covers the plugin in isolation. A test that builds a
window gets the build's own display, as in the host (3.2):

* `*SupportTest` - the real work, through real files and real crypto. `FileCryptSupportTest`
  encrypts and decrypts files of 0, 1, 16, 17, 4096 and 100000 bytes in a `@TempDir` and
  asserts they come back byte for byte, that a wrong passphrase is refused rather than
  answered with rubbish, and that a tampered file does not open at all.
* `*SettingsContributionTest` - the plugin's own configuration: its plugin id, its
  defaults, the effect of a stored value. It redirects
  `PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY` to a `@TempDir` and restores it
  afterwards. This is where the "no dead settings, no hidden settings" rule from
  `architecture.md` gets enforced in code.
* `*PanelTest` / `*PanelBindingTest` - the panel is constructed and checked
  against its model: what is typed into a component is what the buttons act on.

**The host suite** covers everything the plugin cannot see by itself:

* that the plugin is discovered, loaded and started from its packaged zip, and that it
  contributes its items to the "Plugins" menu (`PluginLoadingUiTest`);
* that the plugin's tool opens from the menu and does its job through the real UI
  (`ApplicationSteps.openPluginTool(...)`, then driving the panel by component name; see
  `FileCryptFileUiTest`, `ChecksumPluginUiTest`, `KeygenPluginUiTest` and the other
  `*PluginUiTest` classes);
* the host's own plugin management: installing a plugin zip through the Settings dialog
  (`SettingsInstallPluginUiTest`), disabling and re-enabling a plugin
  (`SettingsEnablePluginUiTest`);
* the host-side aggregation of plugin contributions headlessly, for instance
  `MysticCryptUiCliTest`, which asserts that the command line is built from the library's
  root command plus the plugin contributions and that a broken contribution never takes
  the whole command line down.

Rule of thumb: if it can be answered without the host, it belongs in the plugin's suite.
If the question is "does the host really pick this up", it belongs in an e2e test in
`src/e2eTest/java/.../ui/`.

A new plugin wires its Makefile target, the izpack installer config and the test wiring in
the same change (`.claude/rules/architecture.md`), and the `plugins:` target in the
`Makefile` is the canonical inventory - count plugins there, not from this page.

---

## 5. Mutation testing

Configured in `gradle/mutation-testing.gradle`. It runs in CI only, never locally: `mutation.yml`
runs `./gradlew pitest`, writes the numbers into the job summary and uploads the HTML report as the
artifact `pitest-report`.

The scope is deliberately narrow:

```groovy
targetClasses = [
        "io.github.astrapi69.mystic.crypt.menu.*",
        "io.github.astrapi69.mystic.crypt.lock.*",
        "io.github.astrapi69.mystic.crypt.vault.*",
        "io.github.astrapi69.mystic.crypt.keepass.KeePassEntryConverter",
        "io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter",
        "io.github.astrapi69.mystic.crypt.keepass.EntryFieldNames",
        "io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings",
        "io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore",
        "io.github.astrapi69.mystic.crypt.hardened.Hardening",
        "io.github.astrapi69.mystic.crypt.hardened.ProcessHardening",
        "io.github.astrapi69.mystic.crypt.hardened.ChildTask",
        "io.github.astrapi69.mystic.crypt.hardened.HardenedChild",
        "io.github.astrapi69.mystic.crypt.hardened.HardenedChildCommand",
        "io.github.astrapi69.mystic.crypt.hardened.HardenedChildSession",
        "io.github.astrapi69.mystic.crypt.signing.HardenedSigning",
        "io.github.astrapi69.mystic.crypt.signing.KeyMaintenanceForPlugins"
]
// only the headless tests - excludes the whole ...crypt.ui package with its Swing tests
targetTests = [
        "io.github.astrapi69.mystic.crypt.menu.*",
        "io.github.astrapi69.mystic.crypt.lock.*",
        "io.github.astrapi69.mystic.crypt.vault.*",
        "io.github.astrapi69.mystic.crypt.keepass.KeePassEntryConverterTest",
        "io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverterTest",
        "io.github.astrapi69.mystic.crypt.keepass.KeePassExportFieldCollisionsTest",
        "io.github.astrapi69.mystic.crypt.keepass.EntryFieldNamesTest",
        "io.github.astrapi69.mystic.crypt.settings.MysticCryptSettingsTest",
        "io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStoreTest",
        "io.github.astrapi69.mystic.crypt.hardened.HardeningTest",
        "io.github.astrapi69.mystic.crypt.hardened.ProcessHardeningTest",
        "io.github.astrapi69.mystic.crypt.hardened.HardenedChildCommandTest",
        "io.github.astrapi69.mystic.crypt.hardened.HardenedChildConversationTest",
        "io.github.astrapi69.mystic.crypt.hardened.HardenedChildSessionTest",
        "io.github.astrapi69.mystic.crypt.signing.HardenedSigningTaskTest",
        "io.github.astrapi69.mystic.crypt.signing.KeyMaintenanceForPluginsTest"
]
threads = 4
// and mutators = [...]: the eleven are named, so that two runs can be compared (#589)
outputFormats = ["HTML", "XML"]
timestampedReports = false
```

The reasons, all recorded in that file:

* The Swing UI is never mutated. PIT reruns the covering tests for every single mutation,
  and the e2e tests need a display and take minutes per run; mutations in layout and
  wiring code are usually equivalent anyway, producing noise instead of insight.
* `PluginSettingsPanel` and `MysticCryptUiCli` were measured and left out again: almost
  all mutations in the panel hit `setName`/`add`/`setText` calls no assertion can see, and
  the CLI class is plumbing around the pf4j plugin manager whose calls only become
  observable with plugin zips actually installed. Both keep their own tests.
* The application file format in `...crypt.app` and the `KdbxCreds` round trip are out for
  now because their tests depend on a security provider and on fixtures another test class
  prepares, so they pass in a full suite run but not in PIT's own forked JVM. That is a
  real coupling in those tests, which PIT simply made visible.
* Of the hardened child that signs with OpenPGP (#1447), the report it gives, the detection of
  agent options and the command that starts it are measured, and the parent's half, `HardenedChild`,
  `ChildTask` and `HardenedChildSession`, by `HardenedChildConversationTest` and
  `HardenedChildSessionTest`, which start no process. What the child is asked to do for a signing is
  `HardenedSigning`, by `HardenedSigningTaskTest`, and what it is asked to do for a key (#642) is
  `KeyMaintenanceForPlugins`, by `KeyMaintenanceForPluginsTest`. `HardenedSigningTest` and
  `MakingASigningSubkeyTest` are no target tests: they start a real JVM in each of their tests.
  `LinuxProcessCalls` is out because it runs only inside the child's JVM, where PIT cannot mutate;
  the mutants of `ProcessHardening.applyToThisProcess` show as not covered for the same reason.
  Their tests drive the real child.
* One surviving mutant in `MenuLayoutSupport.harvestActions` is documented as equivalent:
  turning `index < menuBar.getMenuCount()` into `<=` makes `getMenu(count)` return null,
  which the null guard below already handles.
* There is deliberately **no** `mutationThreshold`. What guards against regressions is the mutation
  ratchet: `mutation-baseline.txt` names every detected mutant, and a run whose detected mutants are
  not exactly these lines is red, a newly detected one included. A pull request that changes them takes
  the file from the run's artifact `mutation-baseline` (`docs/development.md`).

**When it runs:** every week, by hand, which is how it is run before a release, and on pull
requests into `develop`, `master` or a hotfix branch that touch the measured packages,
`gradle/mutation-testing.gradle` or the workflow. `.claude/rules/quality-checks.md` adds:
surviving mutants in crypto, vault format or key handling get tests immediately, surviving
mutants in trivial code are ignored or documented.

---

## 6. CI workflows

Two of the workflows under `.github/workflows/` are described here, the build and the mutation
tests; `docs/build-and-release.md` ("Continuous integration") names the others.

### `gradle.yml` - "Java CI with Gradle"

Triggers: push to `master`, `develop` or `hotfix/**`, pull requests against them, and by hand, where
`force=true` makes it the unit part of the release gate and `dependency-updates=true` the dependency
currency check instead of the build. Runner: `ubuntu-latest`, the Temurin JDK `.sdkmanrc` names,
`gradle/actions/setup-gradle` v5.0.2.

Its job `build` is the check `develop` requires. In this order it runs:

* **the plugin builds** (`make plugins`), each with its tests, Spotless and its zip;
* **compilation** of everything on JDK 25, the sources of the end-to-end suites included, so a change
  that breaks a UI test's code fails here;
* **the unit suite** `test`;
* **Spotless** (`spotlessCheck`), which also checks the license header of every Java source (#686).
  Formatting really does fail the build, so run `make spotless-java` before pushing;
* **the check for unused dependencies** (`make dependency-analysis`).

It runs no end-to-end test. The three suites run in `e2e.yml` ("UI tests") after every merge, nightly,
on a pull request into a hotfix branch and by hand. A pull request into `develop` that changes the user
interface or a UI test starts them on its branch: `gh workflow run e2e.yml --ref <branch> -f force=false`.
The release gate runs every suite.

A full local `./gradlew build` differs: `check` also depends on the three end-to-end suites and on
`jacocoTestReport`, and it builds no plugin, so the tests that need a plugin zip fail unless
`make plugins` ran before. `make build-full` does both in the right order. The JaCoCo report is a
report, not a threshold: no `violationRules` are configured, so coverage cannot fail a build. The
targets in `quality-checks.md` are a norm you uphold by reading the report.

After every run, green or red, the artifact `test-reports` holds the reports and result files of the
unit suite and of every plugin build and the display harness's log, and `plugin-screenshots` the
pictures the plugin tests take of their windows; both are kept 14 days.

### `mutation.yml` - "Mutation testing"

Triggers: `workflow_dispatch`, a weekly schedule (`17 4 * * 1`, Mondays 04:17 UTC), and
pull requests against `master`, `develop` or a hotfix branch **only** when paths under
`src/main/java/.../menu|lock|vault|keepass|settings|hardened`, `HardenedSigning` and
`KeyMaintenanceForPlugins` in `.../signing`, `PluginSettingsStore` in the plugin API, the matching test paths,
`gradle/mutation-testing.gradle` or the workflow itself change; `TheMutationRunStartsForItsWholeScopeTest` holds
the list to the scope of section 5. Same runner and JDK as the build
workflow, no display needed because the UI is out of scope.

It runs `./gradlew pitest`, then the mutation ratchet (section 5), and writes a killed / survived /
not covered / total table into the job summary, so a run can be judged without downloading anything.
The HTML report is uploaded as the `pitest-report` artifact with 14 days retention, and with it the ratchet's
page of what changed against `mutation-baseline.txt`, `mutation-ratchet.html`.

The score itself fails nothing; a difference from `mutation-baseline.txt` does. A red run holds the
merge of its pull request (`.claude/rules/quality-checks.md`): `make merge-pr`, which merges a pull
request into a hotfix branch, refuses it, while auto-merge does not wait for this run.

---

## 7. Conventions to follow when adding tests

* **Naming**: `methodUnderTest_expectedOutcome_whenCondition`, or a JUnit 5 `@DisplayName`.
  The name describes behavior, not implementation. Both styles are in use, for example
  `getResultText_isTheModelsMessage_whenNothingHasRunYet` and
  `importedDataIsStillThereAfterSaveAndReopen`.
* **Real interfaces, real fixtures**: `@TempDir` files and keystores, invoke the tool the
  way the app invokes it. Mocks only for genuinely external things.
* **Edge and boundary cases** belong in one `@ParameterizedTest` with speaking display
  names, not in copied test methods (see `.claude/rules/tdd.md`); `FileCryptSupportTest`'s
  `@ValueSource(ints = { 0, 1, 16, 17, 4096, 100_000 })` is the shape to copy.
* **Bug fixes start with a failing reproduction test** that stays in the repository as a
  regression guard.
* **Vault format and file encryption changes owe a real round trip** through the real app
  path, not only unit tests, including the legacy migration path when touched
  (`.claude/rules/quality-checks.md`). `SaveAndReopenDatabaseUiTest` and
  `LegacyDatabaseMigrationUiTest` are the existing examples.
* **Every user-visible UI change needs at least one e2e test**; add the interaction as a
  method on the relevant `*Steps` class so the next test can reuse it.
* **Give new components a stable `setName`** in the production source. It is how tests and
  the saved menu layouts address them.
