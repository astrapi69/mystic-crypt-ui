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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;

/**
 * A database that is protected by a key file alone opens with the key file "Create your master key"
 * shows, whatever was generated or tried before it was chosen, and a key file that is there is
 * replaced only after a yes.
 * <p>
 * The key a save uses is held in memory. It stayed the one generated last when another key file was
 * chosen afterwards, so the database was written with a key the shown file does not hold: the
 * session went on, and the next start refused the file. When the generated key had never been
 * saved, because the question about replacing a file was answered with no, that key was on no disk.
 */
class TheChosenKeyFileIsTheKeyUiTest extends AbstractUiTest
{

	private static final String KEY_FILE_NAME = "my-key.pem";

	private final CountDownLatch saveHasEnded = new CountDownLatch(1);

	private File databaseFile;

	@BeforeEach
	void nameTheDatabase()
	{
		databaseFile = new File(tempHome, "key-file-only.mcrdb");
	}

	/** How the question about replacing the key file ends without a yes */
	enum NotAYes
	{
		/** closed with the button of its window */
		CLOSED,
		/** its button for no pressed */
		NO
	}

	@ParameterizedTest(name = "the question is ended with {0}")
	@EnumSource(NotAYes.class)
	@DisplayName("a key file that is there stays as it is without a yes, and opens the database it is chosen for")
	void theKeyFileThatIsThereStaysAndOpensTheDatabase(final NotAYes answer) throws Exception
	{
		SignInDialogSteps signIn = launchApplication();
		File keyFile = aKeyFileNamed(KEY_FILE_NAME);
		byte[] before = Files.readAllBytes(keyFile.toPath());
		CreateMasterKeySteps masterKey = signIn.startNewDatabase(databaseFile).checkKeyFile();

		DialogFixture keyDialog = masterKey.generateAKeyNamed(KEY_FILE_NAME);
		DialogFixture question = saveAndAwaitTheQuestion(keyDialog);
		if (answer == NotAYes.CLOSED)
		{
			question.close();
		}
		else
		{
			answer(question, Pattern.compile("No|Cancel"));
		}
		awaitTheEndOfTheSave();

		assertArrayEquals(before, Files.readAllBytes(keyFile.toPath()),
			"without a yes the key file is exactly as it was");
		assertTrue(keyDialog.target().isShowing(),
			"the key is still there to be saved under another name");
		masterKey.requireOkDisabled();

		SwingUtilities.invokeLater(() -> keyDialog.button("btnCancel").target().doClick());
		robot.waitForIdle();
		masterKey.browseKeyFile(keyFile).requireOkEnabled().okAndAwaitClose();

		theDatabaseOpensWith(signIn, keyFile);
	}

	@Test
	@DisplayName("a key file chosen after another one was created is the key of the database")
	void theFileChosenLastIsTheKey() throws Exception
	{
		SignInDialogSteps signIn = launchApplication();
		File chosenLast = aKeyFileNamed("chosen-last.pem");

		signIn.startNewDatabase(databaseFile).checkKeyFile().createKeyFile(KEY_FILE_NAME)
			.browseKeyFile(chosenLast).requireOkEnabled().okAndAwaitClose();

		theDatabaseOpensWith(signIn, chosenLast);
	}

	@Test
	@DisplayName("after a yes the key file holds the new key, and it opens the database")
	void aYesReplacesTheKeyFile() throws Exception
	{
		SignInDialogSteps signIn = launchApplication();
		File keyFile = aKeyFileNamed(KEY_FILE_NAME);
		byte[] before = Files.readAllBytes(keyFile.toPath());
		CreateMasterKeySteps masterKey = signIn.startNewDatabase(databaseFile).checkKeyFile();

		DialogFixture keyDialog = masterKey.generateAKeyNamed(KEY_FILE_NAME);
		answer(saveAndAwaitTheQuestion(keyDialog), Pattern.compile("Yes|OK"));
		awaitTheEndOfTheSave();

		assertFalse(Arrays.equals(before, Files.readAllBytes(keyFile.toPath())),
			"after a yes the file holds the new key");
		masterKey.requireOkEnabled().okAndAwaitClose();

		theDatabaseOpensWith(signIn, keyFile);
	}

	/**
	 * Signs in with the given key file right after the database was made, ends the application and
	 * signs in again: the first sign-in still has the memory of the dialog, the second one has only
	 * the files
	 */
	private void theDatabaseOpensWith(final SignInDialogSteps signIn, final File keyFile)
		throws Exception
	{
		signIn.checkKeyFile().browseKeyFile(keyFile).requireOkEnabled().okAndAwaitSignIn();
		new ApplicationSteps(robot).awaitSignedIn();
		shutdownApplication();

		launchApplication().checkKeyFile().browseKeyFile(keyFile)
			.browseApplicationFile(databaseFile).requireOkEnabled().okAndAwaitSignIn();
		new ApplicationSteps(robot).awaitSignedIn();
	}

	private static File aKeyFileNamed(final String fileName) throws Exception
	{
		File keyFile = new File(
			MysticCryptApplicationFrame.getInstance().getConfigurationDirectory(), fileName);
		PrivateKeyWriter.writeInPemFormat(KeyPairFactory.newKeyPair("RSA").getPrivate(), keyFile);
		return keyFile;
	}

	private DialogFixture saveAndAwaitTheQuestion(final DialogFixture keyDialog)
	{
		SwingUtilities.invokeLater(() -> {
			try
			{
				keyDialog.button("btnSave").target().doClick();
			}
			finally
			{
				saveHasEnded.countDown();
			}
		});
		return WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
		{
			@Override
			protected boolean isMatching(final Dialog candidate)
			{
				return candidate.isShowing() && candidate instanceof JDialog dialog
					&& Arrays.stream(dialog.getContentPane().getComponents())
						.anyMatch(JOptionPane.class::isInstance);
			}
		}).withTimeout(10, TimeUnit.SECONDS).using(robot);
	}

	/**
	 * Answers the question through its button and not with the mouse: the window manager may still
	 * be placing the dialog, and a mouse click that lands beside it leaves the question open
	 */
	private static void answer(final DialogFixture question, final Pattern buttonText)
	{
		JButton button = question.optionPane().buttonWithText(buttonText).target();
		SwingUtilities.invokeLater(button::doClick);
	}

	/** Waits until the click on Save has returned, which the question holds up until its answer */
	private void awaitTheEndOfTheSave() throws InterruptedException
	{
		assertTrue(saveHasEnded.await(15, TimeUnit.SECONDS),
			"the click on Save returns once the question is answered");
		robot.waitForIdle();
	}
}
