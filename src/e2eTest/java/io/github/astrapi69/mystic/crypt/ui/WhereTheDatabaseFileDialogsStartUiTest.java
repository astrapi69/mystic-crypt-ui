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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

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
import io.github.astrapi69.mystic.crypt.panel.signin.DocumentsFolder;

/**
 * The folder each file dialog for a database opens in (#1613).
 * <p>
 * It was the settings folder for all of them, a hidden one that is easily deleted to start afresh,
 * and the database with it. The dialogs for a key file still start there.
 */
class WhereTheDatabaseFileDialogsStartUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String NEW = "btnNewApplicationFile";

	private static final String BROWSE = "btnApplicationFileChooser";

	private static final String KEY_FILE = "btnKeyFileChooser";

	@Test
	@DisplayName("without a database opened before, the dialogs start in the documents folder")
	void withoutADatabaseOpenedBefore() throws Exception
	{
		SignInDialogSteps signIn = launchApplication();
		File newInTheSignIn = folderOf(() -> click(signIn.dialog(), NEW));
		File browseInTheSignIn = folderOf(() -> click(signIn.dialog(), BROWSE));
		signIn.checkKeyFile();
		File keyFileInTheSignIn = folderOf(() -> click(signIn.dialog(), KEY_FILE));
		signIn.cancel();
		awaitApplicationInitialized();
		File newInTheMenu = folderOf(
			() -> new ApplicationSteps(robot).fireMenuItem(MenuId.NEW_DATABASE.propertiesKey()));

		File documents = DocumentsFolder.ofTheUser();
		assertNotEquals(settingsFolder().getCanonicalFile(), documents.getCanonicalFile(),
			"the documents folder is not the settings folder");
		assertAll(() -> assertFolder(documents, newInTheSignIn, "New... of the sign-in"),
			() -> assertFolder(documents, browseInTheSignIn, "Browse... of the sign-in"),
			() -> assertFolder(settingsFolder(), keyFileInTheSignIn, "the key file"),
			() -> assertFolder(documents, newInTheMenu, "New Database... of the menu"));
	}

	@Test
	@DisplayName("with a database opened before, the dialogs start beside it, and New... in the documents folder")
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

		assertAll(() -> assertFolder(databases, saveAs, "Save as"),
			() -> assertFolder(databases, browseInTheSignIn, "Browse... of the sign-in"),
			() -> assertFolder(DocumentsFolder.ofTheUser(), newInTheSignIn,
				"New... of the sign-in"),
			() -> assertFolder(other, browseInCreateMasterKey,
				"Browse... of Create your master key"));
	}

	@Test
	@DisplayName("after New..., the dialog for the key file does not ask for a database")
	void theKeyFileDialogAfterNew() throws Exception
	{
		SignInDialogSteps signIn = launchApplication();
		folderOf(() -> click(signIn.dialog(), NEW));
		signIn.checkKeyFile();

		String title = read(() -> click(signIn.dialog(), KEY_FILE), JFileChooser::getDialogTitle);
		boolean showsKeyFiles = read(() -> click(signIn.dialog(), KEY_FILE),
			fileChooser -> fileChooser.accept(new File(tempHome, "my-key.pem")));

		assertAll(() -> assertNull(title, "no title of its own, so the one of the look"),
			() -> assertTrue(showsKeyFiles, "a key file is shown"));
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
		return read(open, JFileChooser::getCurrentDirectory);
	}

	/** Opens a file dialog, reads something of it and cancels it */
	private <T> T read(final Runnable open, final Function<JFileChooser, T> something)
	{
		open.run();
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(15, TimeUnit.SECONDS).using(robot).target();
		T value = GuiActionRunner.execute(() -> something.apply(fileChooser));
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
		return value;
	}
}
