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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The folder each file dialog for a database opens in (#1613).
 */
class WhereTheDatabaseFileDialogsStartUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String NEW = "btnNewApplicationFile";

	private static final String BROWSE = "btnApplicationFileChooser";

	@Test
	@DisplayName("without a database opened before, every dialog starts in the settings folder")
	void withoutADatabaseOpenedBefore() throws Exception
	{
		SignInDialogSteps signIn = launchApplication();
		File newInTheSignIn = folderOf(() -> click(signIn.dialog(), NEW));
		File browseInTheSignIn = folderOf(() -> click(signIn.dialog(), BROWSE));
		signIn.checkKeyFile();
		File keyFileInTheSignIn = folderOf(() -> click(signIn.dialog(), "btnKeyFileChooser"));
		signIn.cancel();
		awaitApplicationInitialized();
		File newInTheMenu = folderOf(
			() -> new ApplicationSteps(robot).fireMenuItem(MenuId.NEW_DATABASE.propertiesKey()));

		assertAll(() -> assertFolder(settingsFolder(), newInTheSignIn, "New... of the sign-in"),
			() -> assertFolder(settingsFolder(), browseInTheSignIn, "Browse... of the sign-in"),
			() -> assertFolder(settingsFolder(), keyFileInTheSignIn, "the key file"),
			() -> assertFolder(settingsFolder(), newInTheMenu, "New Database... of the menu"));
	}

	@Test
	@DisplayName("with a database opened before, every dialog starts in the settings folder too")
	void withADatabaseOpenedBefore() throws Exception
	{
		File databases = Files.createDirectory(tempHome.toPath().resolve("my-databases")).toFile();
		File other = Files.createDirectory(tempHome.toPath().resolve("other-folder")).toFile();
		File opened = new File(databases, "opened-before.mcrdb");
		createDatabaseFileHeadless(opened, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(opened, MASTER_PASSWORD);
		File saveAs = folderOf(
			() -> application.fireMenuItem(MenuId.SAVE_AS_APPLICATION_FILE.propertiesKey()));
		shutdownApplication();

		SignInDialogSteps signIn = launchApplication();
		File browseInTheSignIn = folderOf(() -> click(signIn.dialog(), BROWSE));
		File newInTheSignIn = folderOf(() -> click(signIn.dialog(), NEW));
		CreateMasterKeySteps createMasterKey = signIn
			.startNewDatabase(new File(other, "chosen-first.mcrdb"));
		File browseInCreateMasterKey = folderOf(() -> click(createMasterKey.dialog(), BROWSE));
		createMasterKey.cancelAndAwaitClose();

		assertAll(() -> assertFolder(settingsFolder(), saveAs, "Save as"),
			() -> assertFolder(settingsFolder(), browseInTheSignIn, "Browse... of the sign-in"),
			() -> assertFolder(settingsFolder(), newInTheSignIn, "New... of the sign-in"),
			() -> assertFolder(settingsFolder(), browseInCreateMasterKey,
				"Browse... of Create your master key"));
	}

	private static File settingsFolder()
	{
		return MysticCryptApplicationFrame.getInstance().getConfigurationDirectory();
	}

	private static void assertFolder(final File expected, final File actual, final String dialog)
		throws IOException
	{
		assertEquals(expected.getCanonicalFile(), actual.getCanonicalFile(),
			"the folder in which this dialog starts: " + dialog);
	}

	private static void click(final DialogFixture dialog, final String button)
	{
		SwingUtilities.invokeLater(() -> dialog.button(button).target().doClick());
	}

	/** Opens a file dialog, reads the folder it shows and cancels it */
	private File folderOf(final Runnable open)
	{
		open.run();
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(15, TimeUnit.SECONDS).using(robot).target();
		File folder = GuiActionRunner.execute(fileChooser::getCurrentDirectory);
		SwingUtilities.invokeLater(fileChooser::cancelSelection);
		Pause.pause(new Condition("the file dialog is closed")
		{
			@Override
			public boolean test()
			{
				return !GuiActionRunner.execute(fileChooser::isShowing);
			}
		}, 15000);
		robot.waitForIdle();
		return folder;
	}
}
