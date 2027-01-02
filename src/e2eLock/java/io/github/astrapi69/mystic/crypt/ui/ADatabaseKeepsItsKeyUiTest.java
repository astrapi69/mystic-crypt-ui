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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import javax.swing.JFileChooser;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * A database with a key file belongs to the key it was created or opened with, through the
 * application.
 * <p>
 * A database made with "New Database..." and a key file that was there already stayed locked after
 * the first lock: the right password and the right key file were refused, and what was not saved
 * was lost with the end of the application. And a database with a password and a key file was saved
 * with another key when the file at the path of its key file had been replaced.
 */
class ADatabaseKeepsItsKeyUiTest extends AbstractUiTest
{

	private static final String ENTRY_TITLE = "not-saved-before-the-lock";

	@ParameterizedTest(name = "New Database... with {0}: locked and unlocked, and the unsaved entry is still there")
	@CsvSource({ "a key file alone, false", "a password and a key file, true" })
	void aNewDatabaseWithAKeyFile_isUnlockedAgain(final String protection,
		final boolean withThePassword) throws Exception
	{
		String password = TestPasswords.throwaway();
		File keyFile = newKeyFile(new File(tempHome, "existing.pem"));
		launchApplication().cancel();
		awaitApplicationInitialized();
		CreateMasterKeySteps masterKey = newDatabaseFromTheMenu(
			new File(tempHome, "created-by-the-menu.mcrdb"));
		if (withThePassword)
		{
			masterKey.checkMasterPassword().typeMasterPasswordWithRepeat(password);
		}
		masterKey.checkKeyFile().browseKeyFile(keyFile).requireOkEnabled().okAndAwaitClose();
		ApplicationSteps application = new ApplicationSteps(robot).awaitSignedIn();
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0).addEntry(frame, ENTRY_TITLE, "someone",
			TestPasswords.throwaway());

		application.lockWorkspace().unlockWorkspaceWith(withThePassword ? password : null, null);

		assertTrue(application.entryExistsWithTitle(ENTRY_TITLE),
			"what was not saved is there again after the unlock");
	}

	@Test
	@DisplayName("a save while another key lies at the path of the key file says so, writes nothing, and works once the key file is back")
	void aSaveWithAnotherKeyAtThePath_isRefusedAndSaysSo() throws Exception
	{
		String password = TestPasswords.throwaway();
		File keyFile = new File(tempHome, "database.pem");
		File database = new File(tempHome, "database.mcrdb");
		createDatabaseFileWithKeyFileHeadless(database, password, keyFile);
		ApplicationSteps application = signIn(password, keyFile, database);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0).addEntry(frame, ENTRY_TITLE, "someone",
			TestPasswords.throwaway());
		byte[] before = Files.readAllBytes(database.toPath());
		File drawer = new File(tempHome, "database-in-a-drawer.pem");
		Files.move(keyFile.toPath(), drawer.toPath());
		newKeyFile(keyFile);

		application.fireMenuItem(MenuId.SAVE_APPLICATION_FILE.propertiesKey());
		String refusal = application.readAndDismissMessageDialog("The database could not be saved");

		assertTrue(
			refusal
				.contains("The key file " + keyFile.getAbsolutePath() + " holds another key than "),
			() -> "the message names the key file: " + refusal);
		assertTrue(refusal.contains("Your changes are still open and still unsaved."), refusal);
		assertArrayEquals(before, Files.readAllBytes(database.toPath()), "nothing was written");

		Files.delete(keyFile.toPath());
		Files.move(drawer.toPath(), keyFile.toPath());
		application.saveDatabase();
		shutdownApplication();

		assertTrue(signIn(password, keyFile, database).entryExistsWithTitle(ENTRY_TITLE),
			"once the key file is back, the save wrote what had waited");
	}

	private ApplicationSteps signIn(final String password, final File keyFile, final File database)
	{
		launchApplication().checkMasterPassword().typeMasterPassword(password).checkKeyFile()
			.browseKeyFile(keyFile).browseApplicationFile(database).requireOkEnabled()
			.okAndAwaitSignIn();
		return new ApplicationSteps(robot).awaitSignedIn();
	}

	/** "New Database..." of the File menu, up to the dialog that asks for the master key */
	private CreateMasterKeySteps newDatabaseFromTheMenu(final File database)
	{
		JMenuItem newDatabase = robot.finder().findByName(MenuId.NEW_DATABASE.propertiesKey(),
			JMenuItem.class, false);
		// invokeLater: the action opens a modal file chooser, which would block a synchronous call
		SwingUtilities.invokeLater(newDatabase::doClick);
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(15, TimeUnit.SECONDS).using(robot).target();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(database);
			fileChooser.approveSelection();
		});
		return new CreateMasterKeySteps(robot,
			WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
			{
				@Override
				protected boolean isMatching(final Dialog candidate)
				{
					return SignInTitles.newDatabase().equals(candidate.getTitle())
						&& candidate.isShowing();
				}
			}).withTimeout(15, TimeUnit.SECONDS).using(robot));
	}

	private static File newKeyFile(final File keyFile) throws Exception
	{
		PrivateKeyWriter.writeInPemFormat(
			KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048).getPrivate(), keyFile);
		return keyFile;
	}
}
