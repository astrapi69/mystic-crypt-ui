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
| Unit / integration, host | `src/test/java/io/github/astrapi69/mystic/crypt/**` | Vault format and file factories (`app/file/xml/`), KeePass converters (`keepass/`), menu layout (`menu/`), settings (`settings/`), the CLI wiring (`cli/`), panel model checks (`panel/`) |
| Unit / integration, plugin | `plugins/{name}-plugin/src/test/java/...` | The plugin's own support class, its settings contribution, its panel model binding, its picocli command |
| Construction smoke | `src/e2eTest/java/.../ui/*ConstructionSmokeTest.java` | Panels must build on the EDT with a valid model and lay out at least one child; no application launch |
| End-to-end (e2e) | `src/e2eTest`, `src/e2eLock` (locking, closing, ending) and `src/e2eKdbx` (the KDBX round trip), each `.../ui/*UiTest.java` extending `AbstractUiTest` from `src/e2eSupport` | Complete user flows through the real application: sign in, tree editing, KeePass import/export, save and reopen, settings, plugin tools. One Gradle task per source set - `e2eTest`, `e2eLockTest`, `e2eKdbxTest` - so each has its own cache key (#319). `PublishedReleaseSignatureUiTest` checks the signature of a published installer (`signedRelease` in `gradle.properties`, #1427): `make signed-release` fetches both, CI fails without them, a local run without network skips that one test |
| Release gate only | a test of `src/e2eTest` tagged `release-gate` | The vault of 10,000 entries in the window (`AVaultOfTenThousandEntriesUiTest`, #1112): left out of every run unless the build is given `-PreleaseGate`, which the forced manual run of `e2e.yml` passes (`gh workflow run e2e.yml --ref <ref> -f force=true`). Without the property the build declares every class with the tag on its own line as one that leaves no result (`ext.testClassesWithoutResult` in `gradle/testing.gradle`), so the result check does not fail the run over it; with the property the class must leave one; by hand locally, `./gradlew -PreleaseGate e2eTest --tests '*AVaultOfTenThousandEntriesUiTest'` |
| Shared by unit and e2e | `src/testSupport` | `TestPasswords`, the logging configuration, and the vaults the unit and the UI tests both write and read (`SampleVaults`, `TenThousandEntries`); a change here re-runs every suite |
| Mutation | configured in `gradle/mutation-testing.gradle` | Reruns the headless tests against mutated logic classes; never the Swing UI |
| Release smoke | `src/releaseSmoke`: `ReleaseSmokeTest` and the agent under `.../smoke/agent/`, set up in `gradle/release-smoke.gradle` | A published installer installed unattended into a throwaway home, the application started with the `Exec` line of the desktop entry it wrote, and a java agent in that JVM driving it with AssertJ Swing (#1004). `e2e.yml` runs it against the latest release: `scripts/fetch-release-jar.sh <version>` keeps the installer, then `./gradlew releaseSmokeTest -PreleaseSmokeVersion=<version>`. `release-smoke.yml` runs it against the signed installer of a release candidate, taken from the release's draft before the tag (`gh workflow run release-smoke.yml --ref <ref> -f tag=RELEASE-X.Y.Z -f commit=<headSha>`, release-workflow.md step 5) |

Two properties separate the bottom of the pyramid from the top:

* Tests below the e2e layer are headless and fast. Some declare that explicitly, for
  instance `FileCryptPanelTest`:

  ```java
  static
  {
      System.setProperty("java.awt.headless", "true");
  }
  ```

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
KeePass import and round-trip tests, and `expected-empty-db-xml.mcrdb`).

---

## 2. Running each layer

All Make targets pin `JAVA_HOME` to a JDK 25 installation at the top of the `Makefile`,
deliberately with `:=` and not `?=`, because the shell's `JAVA_HOME` may point at an older
JDK and the JDK-25-built jar then fails with `UnsupportedClassVersionError`. If your JDK
lives elsewhere, edit that one line or invoke `./gradlew` directly with your own
`JAVA_HOME`.

| Goal | Command | What it does |
|---|---|---|
| Everyday gate | `make test` | `./gradlew test` - the whole host suite, e2e tests included |
| E2E only | `make test-e2e` | `./gradlew test --tests "io.github.astrapi69.mystic.crypt.ui.*" --rerun` |
| E2E, watchable | `make test-e2e-demo` | Same, plus `-Dmystic.crypt.ui.test.mode=demo` |
| One plugin | `make plugin-{name}` | Publishes the host to the local Maven cache, then runs `test pluginZip` in that plugin's build |
| All plugins | `make plugins` | Every `plugin-{name}` target; this list is the canonical plugin inventory |
| Coverage numbers | `make jacoco-report` | `./gradlew jacocoTestReport` (`build/reports/jacoco`) |
| Mutation | `gh workflow run mutation.yml --ref <branch>` | In CI only, never locally; numbers in the job summary, HTML report in the artifact `pitest-report` |
| Full build with all checks | `make build-full` | `./gradlew clean build`, then the runnable jar |

Note that `make test` already includes the e2e tests: the root `test` task has no package
filter. `make test-e2e` differs only in narrowing the selection to the `ui` package and
adding `--rerun`, so a green-and-up-to-date test task is executed again anyway. That
package filter also picks up the `*ConstructionSmokeTest` classes, which live in the `ui`
package but do not extend `AbstractUiTest` and never launch the application.

The plugins are **separate Gradle builds**, not subprojects: `settings.gradle` declares
only `rootProject.name = 'mystic-crypt-ui'`, and each plugin carries its own
`settings.gradle`. A plain `./gradlew test` therefore never compiles or runs plugin tests.
That is why `make plugin-{name}` depends on `publish-local`
(`./gradlew publishToMavenLocal -x test`): the plugin compiles and tests against the host
artifact from the local Maven cache.

---

## 3. The end-to-end harness

This is the part that goes wrong, so it gets the detail.

### 3.1 What the test JVM is given

`gradle/testing.gradle`:

```groovy
test {
    useJUnitPlatform()
    // the AssertJ-Swing UI tests drive a process-wide singleton (MysticCryptApplicationFrame)
    // and register listeners on the static ApplicationEventBus; run each test class in its own
    // fresh JVM so that static/singleton state from one class cannot contaminate the next - this
    // is what makes the full UI suite pass, not just each test in isolation
    forkEvery = 1
    testLogging {
        exceptionFormat = 'full'
        showStackTraces = true
        events 'failed'
    }
}
```

`forkEvery = 1` is a correctness setting, not a performance knob. One JVM per test class
is what keeps the singleton frame and the static event bus from leaking between classes.
Removing it makes classes pass in isolation and fail in a suite run.

`build.gradle` adds more to the test task:

```groovy
tasks.named("test") {
    it.mustRunAfter(tasks.named("jar"))
    // AssertJ-Swing's monitor reflects into java.util.TimerTask; the application itself does
    // not need this and the packaged jar does not get it (#425)
    it.jvmArgs "--add-opens", "java.base/java.util=ALL-UNNAMED"
    if (System.getProperty("mystic.crypt.ui.test.mode") != null) {
        it.systemProperty "mystic.crypt.ui.test.mode", System.getProperty("mystic.crypt.ui.test.mode")
    }
    // in a Wayland session java.awt.Robot (used by AssertJ-Swing) takes screenshots through the
    // XDG desktop portal, which pops up a "share your screen" permission dialog on every UI-test
    // run - force the X11 path instead (the Swing windows run on XWayland anyway); ignored on
    // plain X11 and in headless environments
    it.systemProperty "awt.robot.screenshotMethod", "x11"
}
```

The `mystic.crypt.ui.test.mode` forwarding is what makes `make test-e2e-demo` work: a
system property on the Gradle JVM does not reach the forked test JVM by itself.

### 3.2 The display

`AbstractUiTest` opens with an assumption, not an assertion:

```java
// no display, no UI test: skips cleanly on headless CI runners instead of failing there
Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(),
    "UI tests need a graphical display and are skipped in headless environments");
```

So a headless run reports the e2e tests as skipped and stays green. This is convenient and
also a trap: a suite that "passed" on a machine without a display has not exercised a
single UI flow. Check the skip count, not just the exit code.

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
`E2E_USE_CURRENT_DISPLAY=1`. CI runs `./gradlew build` and `make plugins` without `xvfb-run`; the
runner has no display at all, so a build that could not get its own fails instead of letting the UI
tests skip on the assumption above.

The test sources still carry the evidence of what running on a shared display costs, from before
the harness brought its own. `AbstractUiTest` and `UiTestSpeed` both describe their environment as
"this shared, live desktop display (no isolated Xvfb in this environment)", and both contain code
that exists only to survive it:

```java
/**
 * Raises and focuses the given dialog. On this shared, live desktop display (no isolated Xvfb
 * in this environment) a window manager focus race can otherwise leave it without OS focus
 */
private void raiseAndFocus(DialogFixture dialogFixture)
{
    dialogFixture.moveToFront();
    dialogFixture.focus();
    UiTestSpeed.windowManagerSettle();
}
```

Three hazards on a live display are documented in the code and worth knowing before you
debug a hang:

1. **Focus races.** A real window manager can hand focus elsewhere between raising a
   dialog and clicking in it. `UiTestSpeed.windowManagerSettle()` keeps a non-zero pause
   even in fast mode for exactly this, and it is documented as a stability wait rather
   than user-pacing.
2. **Modal dialogs.** `SignInDialogSteps` states it: clicks whose listener opens a modal
   dialog are dispatched with `SwingUtilities.invokeLater`, because blocking on them
   through `GuiActionRunner.execute` "would deadlock the test thread against a dialog it
   is itself responsible for driving". Every step class follows this convention.
3. **`EXIT_ON_CLOSE`.** The application frame is configured to exit the JVM when closed,
   and the frame registers a `CloseWindow` adapter whose `windowClosing` and
   `windowClosed` both call `System.exit(0)`. Left in place, teardown kills the test JVM
   and the finished test is reported as "skipped". The harness defuses both (see below).

Pixel-coordinate robot input is avoided throughout for the same reason: text is set
through the components' own EDT API, which "fires the same listeners as typing", because
robot input "proved unreliable on this shared, live desktop display".

### 3.3 Per-test isolation

`AbstractUiTest.setUpUiTest` / `tearDownUiTest` give every test:

* a fresh `user.home`, pointed at a new temp directory, so the app under test never
  touches the real `~/.config/mystic-crypt-ui` (memoized sign-in, installed plugins,
  configuration). The original value is restored in teardown.
* a fresh AssertJ-Swing robot (`BasicRobot.robotWithNewAwtHierarchy()`). The
  `FailOnThreadViolationRepaintManager` is deliberately not installed, because
  `StartMysticCryptApplication` constructs the frame off the EDT and the tests mirror
  that.
* a reset `MysticCryptApplicationFrame` singleton. The private static `instance` field is
  nulled by reflection before and after each test, so each test boots a completely fresh
  application.

Teardown order matters and is commented in place: first `appThread.join(15000)` so the
application thread can finish building the UI, then dispose all windows (removing the
`CloseWindow` listeners first), and only then

```java
// NOT robot.cleanUp(): the plain cleanUp also disposes windows via a window-closing
// path, and the application frame is configured with EXIT_ON_CLOSE - that kills the
// whole test JVM mid-teardown (the test then shows up as "skipped").
robot.cleanUpWithoutDisposingWindows();
```

If you see a UI test reported as skipped that clearly ran, suspect a `System.exit` during
teardown rather than an assumption.

### 3.4 Launching and driving the application

`launchApplication()` starts `MysticCryptApplicationFrame::new` on a daemon thread (the
constructor blocks on the modal sign-in dialog), finds the sign-in dialog by title with a
15 second timeout, and then downgrades the frame's close operation to `DISPOSE_ON_CLOSE`.
The dialog matcher requires `isShowing()` as well as the title, because the title is set
by the `JDialog` constructor before the content pane is filled.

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

The flow objects are `SignInDialogSteps`, `CreateMasterKeySteps` and `ApplicationSteps`:
one method per thing a real user does, composed by the tests into complete flows. New e2e
tests add a step method there rather than reaching into components directly.

For use cases that only *start* from an existing database, `createDatabaseFileHeadless`
creates the vault file through the persistence layer without the UI; the UI creation flow
itself is covered by `CreateNewDatabaseUiTest`. For flows that span a restart,
`shutdownApplication()` joins the app thread, disposes the windows and resets the
singleton so the same test can launch the application again. `SaveAndReopenDatabaseUiTest`
is the round-trip this exists for: import, save, shut down, sign in again, assert the data
is still in the tree.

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

Those names come from the `MenuId` enum. `DesktopMenu` builds every item with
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

Waiting is done on conditions, never on fixed sleeps, for example:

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

### 3.6 Pacing: fast mode and demo mode

`UiTestSpeed` has two modes, selected with the `mystic.crypt.ui.test.mode` system property:

* **fast** (default): `UiTestSpeed.step()` is a no-op, `windowManagerSettle()` pauses 80 ms.
* **demo** (`-Dmystic.crypt.ui.test.mode=demo`, i.e. `make test-e2e-demo`): `step()` pauses
  600 ms and `windowManagerSettle()` 400 ms, so a run is paced like an unhurried user and
  can be watched on screen. This is the fastest way to see what a failing flow actually
  does.

### 3.7 Tests that need built plugin zips

E2E tests for plugin features install a **built plugin zip** into the isolated config
directory before launching the app:

```java
protected void installPluginRequiringItBuilt(Path pluginZip) throws IOException
{
    Assumptions.assumeTrue(Files.exists(pluginZip),
        "plugin zip " + pluginZip + " not built - run 'make plugins' first");
    File pluginsDir = new File(tempHome, ".config/mystic-crypt-ui/plugins");
    ...
}
```

The zip paths are constants on `AbstractUiTest`
(`plugins/{name}-plugin/build/plugin-dist/{name}-plugin-1.0.0.zip`, matching the
`pluginZip` task and the `version = '1.0.0'` in each plugin build). Because the check is a
JUnit assumption, a plain `./gradlew test` without built plugins skips these tests instead
of failing. Run `make plugins` first if you want them to mean anything.

---

## 4. Plugin suite versus host suite

The split follows the layer rule from `.claude/rules/architecture.md`: logic lives in support
classes, the UI only wires. How much of the pattern below a given plugin has depends on how much
it does. A plugin whose window only shows something, such as the console or the menu designer,
has a `*SettingsContributionTest` and nothing else; the plugins that carry crypto have all four
kinds. `ls plugins/*/src/test/java/**/` is the honest answer for any given day.

**The plugin's own suite** (`plugins/{name}-plugin/src/test`, run by `make plugin-{name}`
or `make plugins`) is headless and covers the plugin in isolation:

* `*SupportTest` - the real work, through real files and real crypto. `FileCryptSupportTest`
  encrypts and decrypts files of 0, 1, 16, 17, 4096 and 100000 bytes in a `@TempDir` and
  asserts they come back byte for byte, that a wrong passphrase is refused rather than
  answered with rubbish, and that a tampered file does not open at all.
* `*SettingsContributionTest` - the plugin's own configuration: its plugin id, its
  defaults, the effect of a stored value. It redirects
  `PluginSettings.CONFIGURATION_DIRECTORY_PROPERTY` to a `@TempDir` and restores it
  afterwards. This is where the "no dead settings, no hidden settings" rule from
  `architecture.md` gets enforced in code.
* `*PanelTest` / `*PanelBindingTest` - the panel is constructed headless and checked
  against its model: what is typed into a component is what the buttons act on.
* `*CommandTest` - the picocli command the plugin contributes.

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
        "io.github.astrapi69.mystic.crypt.settings.PluginSettings",
        "io.github.astrapi69.mystic.crypt.hardened.Hardening",
        "io.github.astrapi69.mystic.crypt.hardened.ProcessHardening",
        "io.github.astrapi69.mystic.crypt.signing.HardenedChildCommand",
        "io.github.astrapi69.mystic.crypt.signing.HardenedSigning",
        "io.github.astrapi69.mystic.crypt.signing.SigningSession"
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
        "io.github.astrapi69.mystic.crypt.settings.PluginSettingsTest",
        "io.github.astrapi69.mystic.crypt.hardened.HardeningTest",
        "io.github.astrapi69.mystic.crypt.hardened.ProcessHardeningTest",
        "io.github.astrapi69.mystic.crypt.signing.HardenedChildCommandTest",
        "io.github.astrapi69.mystic.crypt.signing.HardenedSigningWithAScriptedChildTest",
        "io.github.astrapi69.mystic.crypt.signing.SigningSessionTest"
]
threads = 4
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
  agent options and the command that starts it are measured, and the parent's half, `HardenedSigning`
  and `SigningSession`, by `HardenedSigningWithAScriptedChildTest` and `SigningSessionTest`, which
  start no process. `HardenedSigningTest` is no target test: it starts a real JVM in each of its tests.
  `LinuxProcessCalls` is out because it runs only inside the child's JVM, where PIT cannot mutate;
  the mutants of `ProcessHardening.applyToThisProcess` show as not covered for the same reason.
  Their tests drive the real child.
* One surviving mutant in `MenuLayoutSupport.harvestActions` is documented as equivalent:
  turning `index < menuBar.getMenuCount()` into `<=` makes `getMenu(count)` return null,
  which the null guard below already handles.
* There is deliberately **no** `mutationThreshold` yet. The plan recorded in the file is to
  measure first, then set it just below what was reached, so it guards against regressions.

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

Triggers: push to `master`, `develop` or `hotfix/**`, and pull requests against them.
Runner: `ubuntu-latest`, Temurin JDK 25, `gradle/actions/setup-gradle` v5.0.2.

Since 2026-11-23 the required check `build` runs the compile (the end-to-end sources included), the unit tests,
Spotless and the plugin builds; the three end-to-end suites run in `e2e.yml` ("UI tests") after every merge,
nightly, on a pull request into a hotfix branch and by hand, and no merge into develop waits for them; since
2026-12-10 a pull request into develop does not run them. The release gate runs every suite. What
follows describes the task graph of a full local `./gradlew build`, which `make build-full` runs. From
`./gradlew build --dry-run`, the task graph is, in order:

```
:generateEffectiveLombokConfig
:compileJava :processResources :classes :jar :assemble
:compileTestJava :processTestResources :testClasses
:test
:jacocoTestReport
:licenseMain :licenseTest :license
:spotlessJava :spotlessJavaCheck :spotlessMisc :spotlessMiscCheck :spotlessCheck
:check :build
```

So what this gate really checks is:

* **compilation** of main and test sources on JDK 25;
* **the full test suite**, e2e tests included, because every test task borrows the display
  their assumption requires from the harness. A build that cannot get one fails rather than
  letting them skip;
* **`jacocoTestReport`**, wired in with `check.dependsOn jacocoTestReport` in
  `gradle/testing.gradle`. It produces XML and HTML reports. It is a report, not a
  threshold: no `violationRules` are configured anywhere in the Gradle files, so coverage
  cannot fail this build. The targets in `quality-checks.md` are a norm you uphold by
  reading the report, not a gate;
* **Spotless** (`spotlessJavaCheck`, `spotlessMiscCheck`) - formatting really does fail
  the build, so run `make spotless-java` before pushing;
* **the license header check is disabled.** `gradle/licensing.gradle` sets
  `ignoreFailures = true` and additionally disables the `licenseMain` and `licenseTest`
  tasks outright (a documented workaround for license plugin issue #76). The tasks appear
  in the graph and do nothing. `make license-format` still applies headers.

On failure, `build/reports/tests/test` and `build/test-results/test` are uploaded as the
`test-reports` artifact with 14 days retention, because the console only prints the top
stack frame of a failure.

### `mutation.yml` - "Mutation testing"

Triggers: `workflow_dispatch`, a weekly schedule (`17 4 * * 1`, Mondays 04:17 UTC), and
pull requests against `master`, `develop` or a hotfix branch **only** when paths under
`src/main/java/.../menu|lock|vault|keepass|settings|hardened`, `HardenedChildCommand`,
`HardenedSigning` and `SigningSession` in `.../signing`, the matching test paths,
`gradle/mutation-testing.gradle` or the workflow itself change. Same runner and JDK as the build
workflow, no display needed because the UI is out of scope.

It runs `./gradlew pitest`, then, with `if: always()`, parses
`build/reports/pitest/mutations.xml` and writes a killed / survived / not covered / total
table into the GitHub job summary, so a run can be judged without downloading anything. If
no report was produced, it says so in the summary. The HTML report is uploaded as the
`pitest-report` artifact with 14 days retention.

Note that the summary step reports numbers but does not fail on them, and PIT itself has no
threshold configured: the numbers fail nothing. A red run still holds the merge of its pull request
(`.claude/rules/quality-checks.md`), and `make merge-pr`, which merges a pull request into a hotfix
branch, waits for the run and refuses a red one.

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
