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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.cli.MysticCryptCli;
import io.github.astrapi69.mystic.crypt.pw.PassphraseEnvelope;

/**
 * Functional end-to-end test of a file the file encryption plugin sealed, on the command line
 * (#983): the window, installed from its zip into the running application, writes the format the
 * library's {@code encrypt} writes, and {@code decrypt}, the command {@code --cli} runs, opens it
 * byte for byte. The other direction is {@link FileCryptOpensWhatEncryptWroteUiTest}.
 */
class TheCommandLineOpensWhatTheWindowWroteUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String PASSPHRASE = TestPasswords.throwaway();

	@Test
	void decryptsAFileEncryptedThroughTheUiOnTheCommandLine() throws Exception
	{
		installPluginRequiringItBuilt(FILE_CRYPT_ZIP);
		File databaseFile = new File(tempHome, "file-crypt-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool("Encrypt and Decrypt", "Encrypt and Decrypt");

		File source = new File(tempHome, "sealed-in-the-window.txt");
		byte[] original = "sealed in the window, opened by decrypt"
			.getBytes(StandardCharsets.UTF_8);
		Files.write(source.toPath(), original);
		File encrypted = new File(tempHome, "sealed-in-the-window.txt.mcenc");
		GuiActionRunner.execute(() -> {
			frame.textBox("txtSourceFile").target().setText(source.getAbsolutePath());
			for (String field : new String[] { "pwdFile", "pwdFileRepeated" })
			{
				frame.robot().finder().findByName(field, javax.swing.JPasswordField.class, true)
					.setText(PASSPHRASE);
			}
		});
		robot.waitForIdle();
		FileCryptWindow.pressAndAwaitTheAnswer(frame, robot, "btnEncryptFile");

		assertTrue(encrypted.exists(), "encrypting must write the file: "
			+ GuiActionRunner.execute(() -> frame.label("lblResult").target().getText()));
		assertArrayEquals(original,
			PassphraseEnvelope.decrypt("MCFILE".getBytes(StandardCharsets.US_ASCII),
				Files.readAllBytes(encrypted.toPath()), PASSPHRASE.toCharArray()),
			"the window must write the format encrypt writes");

		File decrypted = new File(tempHome, "opened-on-the-command-line.txt");
		assertEquals(0, decryptOnTheCommandLine(encrypted, decrypted),
			"the library's decrypt must open the file");
		assertArrayEquals(original, Files.readAllBytes(decrypted.toPath()),
			"decrypt must open what the window sealed, byte for byte");
	}

	/** Opens a file with the library's {@code decrypt}, the passphrase on standard input */
	private static int decryptOnTheCommandLine(final File encrypted, final File decrypted)
	{
		InputStream originalIn = System.in;
		try
		{
			System.setIn(
				new ByteArrayInputStream((PASSPHRASE + "\n").getBytes(StandardCharsets.UTF_8)));
			return MysticCryptCli.execute("decrypt", "-i", encrypted.getAbsolutePath(), "-o",
				decrypted.getAbsolutePath(), "--passphrase-stdin");
		}
		finally
		{
			System.setIn(originalIn);
		}
	}
}
