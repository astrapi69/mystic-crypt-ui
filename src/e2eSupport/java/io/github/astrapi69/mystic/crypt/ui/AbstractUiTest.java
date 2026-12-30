/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.ui;

import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.WindowListener;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JDesktopPane;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JOptionPaneFinder;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;

import io.github.astrapi69.awt.window.adapter.CloseWindow;
import io.github.astrapi69.file.delete.DeleteFileExtensions;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentTrustFile;
import io.github.astrapi69.swing.desktoppane.SingletonDesktopPane;

/**
 * Base class for AssertJ-Swing end-to-end UI tests of this application.
 * <p>
 * Provides per-test isolation and the shared plumbing every UI test here needs:
 * <ul>
 * <li>redirects {@code user.home} to a fresh temp directory per test, so the app under test never
 * touches the real {@code ~/.config/mystic-crypt-ui} (memoized sign-in, plugins, config)
 * <li>manages the AssertJ-Swing {@link Robot} lifecycle
 * <li>disposes every AWT window in teardown, so no test UI is left behind on screen - this includes
 * the app frame the test never showed, and any dialog a failed test left open
 * <li>resets the {@link MysticCryptApplicationFrame} singleton between tests, since each test boots
 * its own application instance
 * </ul>
 * Timing/pacing of all interactions goes through {@link UiTestSpeed} (fast mode default, demo mode
 * via {@code -Dmystic.crypt.ui.test.mode=demo})
 */
@ExtendWith(WhatWasOnScreen.class)
abstract class AbstractUiTest
{

	/**
	 * Built zips of the internal plugins, produced by {@code make plugins} (or the per-plugin
	 * targets)
	 */
	protected static final Path OBFUSCATION_ZIP = Path
		.of("plugins/obfuscation-plugin/build/plugin-dist/obfuscation-plugin-1.0.0.zip");
	protected static final Path CHECKSUM_ZIP = Path
		.of("plugins/checksum-plugin/build/plugin-dist/checksum-plugin-1.0.0.zip");
	protected static final Path CONVERSION_ZIP = Path
		.of("plugins/conversion-plugin/build/plugin-dist/conversion-plugin-1.0.0.zip");
	protected static final Path CONSOLE_ZIP = Path
		.of("plugins/console-plugin/build/plugin-dist/console-plugin-1.0.0.zip");
	protected static final Path KEYGEN_ZIP = Path
		.of("plugins/keygen-plugin/build/plugin-dist/keygen-plugin-1.0.0.zip");

	protected static final Path CERTIFICATE_ZIP = Path
		.of("plugins/certificate-plugin/build/plugin-dist/certificate-plugin-1.0.0.zip");

	protected static final Path PASSWORD_HASH_ZIP = Path
		.of("plugins/password-hash-plugin/build/plugin-dist/password-hash-plugin-1.0.0.zip");

	protected static final Path KEM_DEMO_ZIP = Path
		.of("plugins/kem-demo-plugin/build/plugin-dist/kem-demo-plugin-1.0.0.zip");

	protected static final Path MENU_DESIGNER_ZIP = Path
		.of("plugins/menu-designer-plugin/build/plugin-dist/menu-designer-plugin-1.0.0.zip");

	protected static final Path PQC_SIGNATURE_ZIP = Path
		.of("plugins/pqc-signature-plugin/build/plugin-dist/pqc-signature-plugin-1.0.0.zip");

	protected static final Path KEYSTORE_ZIP = Path
		.of("plugins/keystore-plugin/build/plugin-dist/keystore-plugin-1.0.0.zip");

	protected static final Path FILE_CRYPT_ZIP = Path
		.of("plugins/file-crypt-plugin/build/plugin-dist/file-crypt-plugin-1.0.0.zip");

	protected static final Path SECRET_SHARING_ZIP = Path
		.of("plugins/secret-sharing-plugin/build/plugin-dist/secret-sharing-plugin-1.0.0.zip");

	protected static final Path RELEASE_KEY_ZIP = Path
		.of("plugins/release-key-plugin/build/plugin-dist/release-key-plugin-1.0.0.zip");

	protected static final Path LETHENON_ZIP = Path
		.of("plugins/lethenon-plugin/build/plugin-dist/lethenon-plugin-1.0.0.zip");

	protected static final Path WIFI_QR_ZIP = Path
		.of("plugins/wifi-qr-plugin/build/plugin-dist/wifi-qr-plugin-1.0.0.zip");

	/** The key of this JVM that signs the plugin zips its tests install (#1093) */
	private static DevelopmentPluginSigner throwawaySigner;

	private String originalUserHome;

	/** Per-test isolated home directory that {@code user.home} points to during the test */
	protected File tempHome;

	protected Robot robot;

	private final SignInDialogDiagnostics diagnostics = new SignInDialogDiagnostics();

	/** Fails the test if a window opens with Swing's shared owner frame as owner (#63) */
	private final SharedOwnerFrameGuard sharedOwnerFrameGuard = new SharedOwnerFrameGuard();

	/** The class and display name of the running test, for the guard's report */
	private String currentTest;

	/**
	 * Whether this test opens windows without a parent on purpose, see
	 * {@link #expectWindowsWithoutParent()}
	 */
	private boolean windowsWithoutParentExpected;

	private Thread appThread;

	/** How many sign-in dialogs this test has already found, through {@link AwaitStartup} */
	private int signInDialogsSeen;

	@BeforeEach
	void setUpUiTest(final TestInfo testInfo) throws IOException
	{
		currentTest = testInfo.getTestClass().map(Class::getSimpleName).orElse("?") + " > "
			+ testInfo.getDisplayName();
		// no display, no UI test - and that FAILS rather than skips (#333). This used to skip
		// "cleanly on headless CI runners", which was written before CI ran the suite under
		// xvfb-run at all; today the display is there, so the only thing this can still catch is
		// the display going away, which would remove 149 tests from a green build
		TestPrerequisites.requireADisplay();
		DeadWindows.takeOffTheList();
		originalUserHome = System.getProperty("user.home");
		tempHome = Files.createTempDirectory("mystic-crypt-ui-test-home").toFile();
		System.setProperty("user.home", tempHome.getAbsolutePath());
		resetApplicationFrameSingleton();
		AwaitStartup.switchOn();
		signInDialogsSeen = 0;
		// no FailOnThreadViolationRepaintManager: StartMysticCryptApplication constructs the frame
		// off the EDT (tests mirror that), so enforcing EDT-only construction would fail every test
		// for a pre-existing app characteristic unrelated to what the tests check
		diagnostics.beginTest();
		robot = UiTestRobots.withNewAwtHierarchy();
		diagnostics.robotCreated();
		sharedOwnerFrameGuard.switchOn();
	}

	@AfterEach
	void tearDownUiTest() throws InterruptedException
	{
		if (robot == null)
		{
			// setup was skipped by the headless assumption - nothing to tear down
			return;
		}
		try
		{
			// let the application thread finish its frame construction first: after the sign-in
			// dialog closes, the MysticCryptApplicationFrame constructor keeps building the full
			// UI on that thread - disposing windows underneath it (or starting the next test
			// while it still runs) causes cross-test flakiness in a shared JVM
			if (appThread != null)
			{
				appThread.join(15000);
			}
			disposeAllWindows();
			// a dialog the test left open is closed by that, and only then the code that showed it
			// goes on, on the event thread: after the notice about refused plugins the application
			// writes down that it told them, into the home that is deleted below
			robot.waitForIdle();
			awaitApplicationThreadEnd();
		}
		finally
		{
			// NOT robot.cleanUp(): the plain cleanUp also disposes windows via a window-closing
			// path, and the application frame is configured with EXIT_ON_CLOSE - that kills the
			// whole test JVM mid-teardown (the test then shows up as "skipped"). All windows are
			// already disposed above, with the close operation defused in launch
			robot.cleanUpWithoutDisposingWindows();
			resetApplicationFrameSingleton();
			AwaitStartup.switchOff();
			diagnostics.endTest();
			sharedOwnerFrameGuard.switchOff();
			System.setProperty("user.home", originalUserHome);
		}
		deleteTempHome();
		if (windowsWithoutParentExpected)
		{
			sharedOwnerFrameGuard.report(currentTest);
		}
		else
		{
			sharedOwnerFrameGuard.requireNone();
		}
	}

	/**
	 * Says that this test opens windows without a parent on purpose, so the guard of #63 lists them
	 * instead of failing the test. Only for a test about such windows themselves
	 */
	protected final void expectWindowsWithoutParent()
	{
		windowsWithoutParentExpected = true;
	}

	private void deleteTempHome()
	{
		if (tempHome != null && tempHome.exists())
		{
			try
			{
				DeleteFileExtensions.delete(tempHome);
			}
			catch (IOException e)
			{
				throw new UncheckedIOException("could not delete the test home " + tempHome
					+ ", still there: " + filesLeftIn(tempHome.toPath()), e);
			}
		}
	}

	private static List<Path> filesLeftIn(final Path directory)
	{
		try (Stream<Path> left = Files.walk(directory))
		{
			return left.filter(Files::isRegularFile).map(directory::relativize).toList();
		}
		catch (IOException | UncheckedIOException e)
		{
			return List.of();
		}
	}

	/**
	 * Waits until the application has finished initializing.
	 * <p>
	 * The application reports it: the last statement of {@code onAfterInitialize} is
	 * {@link io.github.astrapi69.mystic.crypt.StartupSignal#startCompleted()}, after
	 * {@code onEnableMenu()} has put the menu into the state that belongs to the signed-in or the
	 * public case (#522).
	 * <p>
	 * Do NOT wait for the menu bar to exist instead: it exists long before any of that, and a test
	 * that waits for it reads a menu which has not been reorganized, has no plugins menu, and has
	 * never been enabled or disabled for the state it is in. Three separate measurements in the
	 * #232 investigation reported findings that were nothing but this race.
	 */
	protected void awaitApplicationInitialized()
	{
		if (appThread == null)
		{
			return;
		}
		AwaitStartup.startCompleted();
		robot.waitForIdle();
	}

	/**
	 * Launches the application the same way {@code StartMysticCryptApplication.main} does, on a
	 * background thread (the constructor blocks on the modal sign-in dialog), and returns the steps
	 * object for the sign-in dialog once it is showing
	 *
	 * @return steps for the "Enter your credentials" sign-in dialog
	 */
	protected SignInDialogSteps launchApplication()
	{
		return new SignInDialogSteps(robot, launchApplicationAndFindSignInDialog());
	}

	/**
	 * Waits for the sign-in dialog of an application that is ALREADY running and hands back the
	 * steps for it - the case where "Open Database..." puts the dialog up a second time (#266),
	 * rather than the launch below which starts the application to get one
	 *
	 * @return steps for the sign-in dialog
	 */
	protected SignInDialogSteps awaitSignInDialog()
	{
		signInDialogsSeen = AwaitStartup.signInDialogOpened(signInDialogsSeen, null);
		return new SignInDialogSteps(robot, findSignInDialog());
	}

	/**
	 * What {@link SignInDialogDiagnostics} would print if the lookup of the sign-in dialog failed
	 * now (#1070)
	 *
	 * @return the diagnosis
	 */
	protected String signInDialogDiagnosis()
	{
		return diagnostics.report(robot);
	}

	/**
	 * Waits for the question or the message that was just opened, until its dialog stands still and
	 * is the active window, so that the next click reaches the button it aims at: the window
	 * manager moves a dialog once more after it is shown first. Two clicks made without this wait
	 * were lost, "No" in "Replace the existing file?" (run 51898161955) and "Cancel" in "Convert
	 * the chain file?" (run 50462869186), and the dialogs stayed open (#962)
	 *
	 * @return the option pane, ready to be clicked
	 */
	protected final JOptionPaneFixture awaitOptionPane()
	{
		JOptionPaneFixture optionPane = JOptionPaneFinder.findOptionPane()
			.withTimeout(20, TimeUnit.SECONDS).using(robot);
		Window dialog = GuiActionRunner
			.execute(() -> SwingUtilities.getWindowAncestor(optionPane.target()));
		UiTestSpeed.awaitSettled(dialog);
		UiTestSpeed.activate(dialog);
		return optionPane;
	}

	private DialogFixture findSignInDialog()
	{
		diagnostics.mark("looking for the sign-in dialog");
		try
		{
			return WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
			{
				@Override
				protected boolean isMatching(Dialog dialog)
				{
					// dialog.getTitle() is set by the JDialog constructor before the app thread
					// finishes assembling and showing the content, so also require isShowing() -
					// otherwise this can match a dialog whose content pane is still empty
					return SignInTitles.signIn().equals(dialog.getTitle()) && dialog.isShowing();
				}
			}).withTimeout(15, TimeUnit.SECONDS).using(robot);
		}
		catch (RuntimeException notFound)
		{
			for (String line : diagnostics.report(robot).split("\n"))
			{
				System.out.println(WhatWasOnScreen.TAG + line);
			}
			throw notFound;
		}
	}

	private DialogFixture launchApplicationAndFindSignInDialog()
	{
		diagnostics.mark("launchApplication begun");
		WhatWasOnScreen.startThreadLaunched();
		appThread = new Thread(MysticCryptApplicationFrame::new, WhatWasOnScreen.START_THREAD);
		appThread.setUncaughtExceptionHandler(WhatWasOnScreen::startThreadDied);
		appThread.setDaemon(true);
		appThread.start();

		signInDialogsSeen = AwaitStartup.signInDialogOpened(signInDialogsSeen, appThread);
		diagnostics.mark("the application reported its sign-in dialog open");
		DialogFixture signInDialog = findSignInDialog();
		// The close operation used to be overridden here to DISPOSE_ON_CLOSE, to keep a
		// window-closing during teardown from calling System.exit and killing the test JVM. It
		// never did that: System.exit is called by the frame's own listener, whatever the close
		// operation says, so the override protected nothing and only hid which setting was really
		// in effect. What actually keeps the JVM alive is that teardown disposes windows directly
		// instead of sending a closing event, and that the frame now refuses to close on a
		// cancelled question (#288). The frame's own DO_NOTHING_ON_CLOSE is left in place, so a
		// test that does send the event measures the application rather than the harness
		raiseAndFocus(signInDialog);
		return signInDialog;
	}

	/**
	 * Creates a password-only application database file directly through the persistence layer (no
	 * UI), for tests whose use case STARTS from an already existing database - the UI creation flow
	 * itself is covered by {@code CreateNewDatabaseUiTest}
	 *
	 * @param databaseFile
	 *            the database file to create
	 * @param masterPassword
	 *            the master password
	 */
	protected void createDatabaseFileHeadless(File databaseFile, String masterPassword)
		throws IOException
	{
		if (java.security.Security
			.getProvider(org.bouncycastle.jce.provider.BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			java.security.Security
				.addProvider(new org.bouncycastle.jce.provider.BouncyCastleProvider());
		}
		Files.createFile(databaseFile.toPath());
		io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean masterPwFileModelBean = io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean
			.builder()
			.applicationFileInfo(
				io.github.astrapi69.file.create.model.FileInfo.toFileInfo(databaseFile))
			.selectedApplicationFilePath(databaseFile.getAbsolutePath())
			.masterPw(masterPassword.toCharArray()).withMasterPw(true).withKeyFile(false)
			.minPasswordLength(6).build();
		io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileFactory
			.newApplicationFileWithPassword(masterPwFileModelBean);
	}

	/**
	 * Creates a database file protected by a master password AND a private key file, without the
	 * application: the key file is written as PEM, then the database is built with both
	 *
	 * @param databaseFile
	 *            the database file to create, which must not exist yet
	 * @param masterPassword
	 *            the master password
	 * @param keyFile
	 *            the PEM key file to write, whose directory must exist
	 * @throws Exception
	 *             if the key pair, the key file or the database cannot be made
	 */
	protected void createDatabaseFileWithKeyFileHeadless(File databaseFile, String masterPassword,
		File keyFile) throws Exception
	{
		if (java.security.Security
			.getProvider(org.bouncycastle.jce.provider.BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			java.security.Security
				.addProvider(new org.bouncycastle.jce.provider.BouncyCastleProvider());
		}
		io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter.writeInPemFormat(
			io.github.astrapi69.crypt.data.factory.KeyPairFactory.newKeyPair("RSA").getPrivate(),
			keyFile);
		Files.createFile(databaseFile.toPath());
		io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileFactory
			.newApplicationFileWithPasswordAndPrivateKey(
				io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean.builder()
					.applicationFileInfo(
						io.github.astrapi69.file.create.model.FileInfo.toFileInfo(databaseFile))
					.selectedApplicationFilePath(databaseFile.getAbsolutePath())
					.keyFileInfo(io.github.astrapi69.file.create.model.FileInfo.toFileInfo(keyFile))
					.masterPw(masterPassword.toCharArray()).withMasterPw(true).withKeyFile(true)
					.minPasswordLength(6).build());
	}

	/**
	 * Complete "open an existing database" use case through the UI: launch, check the master
	 * password box, type the password, browse to the database file, click OK - and wait until the
	 * application is signed in
	 *
	 * @return steps for the signed-in application
	 */
	protected ApplicationSteps signInWithExistingDatabase(File databaseFile, String masterPassword)
	{
		SignInDialogSteps signIn = launchApplication();
		signIn.requireOkDisabled().checkMasterPassword().typeMasterPassword(masterPassword)
			.browseApplicationFile(databaseFile).requireOkEnabled().okAndAwaitSignIn();
		return new ApplicationSteps(robot).awaitSignedIn();
	}

	/**
	 * Copies the given built plugin zip into the (isolated, per-test) config plugins directory so
	 * the application's DefaultPluginManager discovers and loads it during initialization. Must be
	 * called BEFORE launching the application. A zip that is not built fails the test
	 * ({@link TestPrerequisites#requireBuiltPluginZip(Path)})
	 *
	 * @param pluginZip
	 *            the built plugin zip (one of the {@code *_ZIP} constants)
	 */
	protected void installPluginRequiringItBuilt(Path pluginZip) throws IOException
	{
		TestPrerequisites.requireBuiltPluginZip(pluginZip);
		File pluginsDir = new File(tempHome, ".config/mystic-crypt-ui/plugins");
		if (!pluginsDir.mkdirs() && !pluginsDir.isDirectory())
		{
			throw new IOException("could not create plugins dir " + pluginsDir);
		}
		Path installed = pluginsDir.toPath().resolve(pluginZip.getFileName());
		Files.copy(pluginZip, installed, StandardCopyOption.REPLACE_EXISTING);
		signWithTheThrowawayKey(installed);
	}

	/**
	 * Signs an installed plugin zip with the key this JVM made for its tests and hands the public
	 * key to the host through the trust file of the temporary home, the way {@code make run} does
	 * for its profile (#1093). The key is made at run time and never leaves the JVM
	 */
	protected void signWithTheThrowawayKey(Path installedZip) throws IOException
	{
		DevelopmentPluginSigner signer = throwawaySigner();
		signer.sign(installedZip);
		DevelopmentTrustFile.write(tempHome.toPath().resolve(".config/mystic-crypt-ui"),
			List.of(signer.trustedKey()));
	}

	private static synchronized DevelopmentPluginSigner throwawaySigner() throws IOException
	{
		if (throwawaySigner == null)
		{
			throwawaySigner = DevelopmentPluginSigner.withNewKey();
		}
		return throwawaySigner;
	}

	/**
	 * Installs the built zip of every directory under {@code plugins/} except the ones named, so a
	 * new plugin joins every test that calls this by existing. Must be called BEFORE launching the
	 * application. A missing zip fails the test (TestPrerequisites): a plugin that is not installed
	 * here is a plugin the test silently does not measure
	 *
	 * @param notInstalled
	 *            the names of the plugin directories to leave out
	 * @return the names of the plugin directories whose zips were installed, in name order
	 */
	protected List<String> installEveryPluginRequiringItBuilt(final Set<String> notInstalled)
		throws IOException
	{
		List<String> names = new ArrayList<>();
		List<Path> zips = new ArrayList<>();
		try (Stream<Path> directories = Files.list(Path.of("plugins")))
		{
			for (Path directory : directories.filter(Files::isDirectory)
				.collect(Collectors.toCollection(TreeSet::new)))
			{
				String name = directory.getFileName().toString();
				if (!notInstalled.contains(name))
				{
					names.add(name);
					zips.add(directory.resolve("build/plugin-dist/" + name + "-1.0.0.zip"));
				}
			}
		}
		TestPrerequisites.requireBuiltPluginZips(zips.toArray(Path[]::new));
		for (Path zip : zips)
		{
			installPluginRequiringItBuilt(zip);
		}
		return names;
	}

	/**
	 * Shuts the running application instance down (as far as tests can: window disposal plus
	 * singleton reset) so the same test can launch the application again - for use cases that span
	 * an application restart, like "save, reopen, data still there".
	 * <p>
	 * It returns only when the start thread has ended. Disposing the sign-in dialog of a start that
	 * was still waiting on it releases that thread, and it then builds the rest of the frame, look
	 * and feel switch included. Not waiting for it ran two starts in one JVM, and the next start's
	 * sign-in dialog was built while the old one switched the look: {@code ClassCastException:
	 * FlatLightLaf cannot be cast to NimbusLookAndFeel} at {@code NimbusStyle.validate}, measured
	 * twice in nine restarts on two cores (#1070). A real process has one start.
	 */
	protected void shutdownApplication() throws InterruptedException
	{
		diagnostics.mark("shutdownApplication begun");
		if (appThread != null)
		{
			appThread.join(15000);
		}
		disposeAllWindows();
		// the close events of the disposed windows, the JDK's own disposal of the shared owner
		// frame
		// and AssertJ-Swing's task that answers it all run before the next start: a dialog of that
		// start created earlier would be owned by the frame and hidden by the task (#1070)
		robot.waitForIdle();
		resetApplicationFrameSingleton();
		awaitApplicationThreadEnd();
		appThread = null;
		diagnostics.mark("shutdownApplication ended, windows disposed, start thread ended");
	}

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

	/**
	 * Waits for the application thread to end AFTER the windows are disposed, and fails the test if
	 * it does not (#306).
	 * <p>
	 * The join above runs while the modal sign-in dialog is still up, so a constructor waiting on
	 * that dialog cannot finish inside it - it finishes here, once disposing the windows has
	 * released it. Without this second wait the thread keeps assembling the application with nobody
	 * waiting, and what happens next is decided by timing: it runs into the next test in the same
	 * JVM, or the JVM exits under it.
	 * <p>
	 * The second case is where the failure-level annotations in green CI jobs came from.
	 * {@code ImageIO.read} registers a JVM shutdown hook for its stream cache, so a toolbar icon
	 * loaded while the JVM is shutting down throws {@code IllegalStateException: Shutdown in
	 * progress} out of a thread no test is watching: stderr gets a stack trace, the job stays
	 * SUCCESS, and GitHub renders an error annotation nobody can act on. Measured in run
	 * 34444294710 (twice) and 34399662684 (twice), always from
	 * {@code MysticCryptApplicationFrame.newJToolBar}.
	 * <p>
	 * A surviving thread FAILS rather than warns: it is the same leak either way, and the version
	 * that runs into the next test is the cross-test flakiness this teardown exists to prevent.
	 */
	private void awaitApplicationThreadEnd() throws InterruptedException
	{
		if (appThread == null)
		{
			return;
		}
		appThread.join(15000);
		if (appThread.isAlive())
		{
			throw new IllegalStateException("the application thread was still building the "
				+ "application 15 seconds after its windows were disposed. It now runs into the "
				+ "next test, or into this JVM's shutdown - the second is what raises "
				+ "\"Shutdown in progress\" out of a green job (#306). Thread state: "
				+ appThread.getState() + ", top frame: "
				+ (appThread.getStackTrace().length > 0
					? appThread.getStackTrace()[0].toString()
					: "none"));
		}
	}

	/** Disposes every AWT window still alive, on the EDT, so nothing stays on screen */
	private void disposeAllWindows()
	{
		GuiActionRunner.execute(() -> {
			for (Window window : Window.getWindows())
			{
				// the application frame registers a CloseWindow adapter whose windowClosing AND
				// windowClosed both call System.exit(0) - triggered by dispose(), that kills the
				// test JVM mid-teardown and the finished test gets reported as "skipped"
				for (WindowListener windowListener : window.getWindowListeners())
				{
					if (windowListener instanceof CloseWindow)
					{
						window.removeWindowListener(windowListener);
					}
				}
				window.dispose();
			}
			emptyTheDesktopPane();
		});
	}

	/**
	 * Takes the tool windows off the desktop pane, which the library keeps once for the whole JVM:
	 * the next start in this JVM would find them there, and they would answer its events with a
	 * plugin whose files are deleted by then (#921). A real process has one start and one pane.
	 * <p>
	 * They are taken off together and not closed one by one, since closing a window brings the next
	 * one to the front, which is an event of its own
	 */
	private static void emptyTheDesktopPane()
	{
		JDesktopPane desktopPane = SingletonDesktopPane.getInstance();
		desktopPane.removeAll();
	}

	/**
	 * Nulls {@link MysticCryptApplicationFrame}'s private static {@code instance} field so the next
	 * test boots a completely fresh application (the singleton is only assigned once per JVM
	 * otherwise, and several panels resolve their configuration directory through it)
	 */
	private static void resetApplicationFrameSingleton()
	{
		try
		{
			Field instanceField = MysticCryptApplicationFrame.class.getDeclaredField("instance");
			instanceField.setAccessible(true);
			instanceField.set(null, null);
		}
		catch (ReflectiveOperationException exception)
		{
			throw new IllegalStateException(
				"could not reset MysticCryptApplicationFrame.instance for test isolation",
				exception);
		}
	}
}
