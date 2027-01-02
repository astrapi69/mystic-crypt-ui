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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.List;

import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.PublicKeyExtensions;
import io.github.astrapi69.crypt.data.key.writer.EncryptedPrivateKeyWriter;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * "Open private key" and the window it opens say what did not work. The reasons went into the log
 * only, so a wrong password, a file without a private key or a key that cannot encrypt looked like
 * a click that was not taken.
 */
class OpenPrivateKeySaysWhatFailedUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String NOT_OPENED = "Private key not opened";

	private static final String VIEW = "Private key view";

	private ApplicationSteps application;

	@BeforeEach
	void signIn() throws Exception
	{
		File databaseFile = new File(tempHome, "open-private-key.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	/**
	 * The desktop is one for all cases of this class, so a window left open is there in the next
	 */
	@AfterEach
	void closeTheView()
	{
		application.closeInternalFrame(VIEW);
	}

	@Test
	@DisplayName("a password that does not open the key is named as the reason, and no window opens")
	void aWrongPassword_isNamed() throws Exception
	{
		File keyFile = new File(tempHome, "protected.key");
		EncryptedPrivateKeyWriter.encryptPrivateKeyWithPassword(
			newKeyPair(KeyPairGeneratorAlgorithm.RSA).getPrivate(), keyFile,
			TestPasswords.throwaway().toCharArray());

		application.pickThePrivateKeyToOpen(keyFile);
		DialogFixture prompt = application.findDialogWithTitle("Enter Password");
		GuiActionRunner.execute(() -> prompt.textBox().target().setText(TestPasswords.throwaway()));
		SwingUtilities
			.invokeLater(() -> prompt.button(JButtonMatcher.withText("OK")).target().doClick());

		assertEquals("The password does not open this private key: " + keyFile,
			application.readAndDismissMessageDialog(NOT_OPENED));
		assertFalse(application.isInternalFrameShowing(VIEW));
	}

	@Test
	@DisplayName("a file that starts with something else than a private key is refused, without asking for a password")
	void aPublicKey_isRefusedWithoutAPrompt() throws Exception
	{
		File publicKeyFile = new File(tempHome, "public.pem");
		Files.writeString(publicKeyFile.toPath(),
			PublicKeyExtensions.toPemFormat(newKeyPair(KeyPairGeneratorAlgorithm.RSA).getPublic()));

		application.pickThePrivateKeyToOpen(publicKeyFile);

		assertEquals("This file does not start with a private key: " + publicKeyFile,
			application.readAndDismissMessageDialog(NOT_OPENED));
		assertFalse(application.isInternalFrameShowing(VIEW));
	}

	@Test
	@DisplayName("a private key without a password opens from a DER file as it does from a PEM file")
	void aKeyInDerFormat_opens() throws Exception
	{
		File keyFile = new File(tempHome, "private.der");
		PrivateKeyWriter.write(newKeyPair(KeyPairGeneratorAlgorithm.RSA).getPrivate(), keyFile);
		assertFalse(startsAsPem(keyFile), "precondition: not a PEM file");

		application.openPrivateKeyViaMenu(keyFile);

		assertTrue(ShownTexts.in(application.requireInternalFrame(VIEW)).stream()
			.anyMatch(text -> text != null && text.startsWith("-----BEGIN")));
	}

	@Test
	@DisplayName("a key that cannot encrypt a text does not offer it, and the window says why")
	void aKeyThatCannotEncrypt_saysSo() throws Exception
	{
		JInternalFrameFixture view = viewOf(newKeyPair(KeyPairGeneratorAlgorithm.Ed25519));

		GuiActionRunner.execute(() -> view.textBox("txtToEncrypt").target().setText("a text"));

		assertFalse(GuiActionRunner.execute(() -> view.button("btnEncrypt").target().isEnabled()));
		assertEquals(List.of(), ShownTexts.missingIn(view.target(),
			"Only an RSA key can encrypt and decrypt a text here."));
	}

	@Test
	@DisplayName("a text that cannot be decrypted is answered with the reason")
	void aTextThatCannotBeDecrypted_isAnswered() throws Exception
	{
		JInternalFrameFixture view = viewOf(newKeyPair(KeyPairGeneratorAlgorithm.RSA));

		GuiActionRunner.execute(() -> view.textBox("txtEncrypted").target().setText("no hex"));
		SwingUtilities.invokeLater(() -> view.button("btnDecrypt").target().doClick());

		String message = application.readAndDismissMessageDialog("Decryption failed");
		assertTrue(message.startsWith("The text could not be decrypted: "), message);
		assertEquals("no hex",
			GuiActionRunner.execute(() -> view.textBox("txtEncrypted").target().getText()));
	}

	private JInternalFrameFixture viewOf(final KeyPair keyPair) throws IOException
	{
		File keyFile = new File(tempHome, "opened.pem");
		PrivateKeyWriter.writeInPemFormat(keyPair.getPrivate(), keyFile);
		application.openPrivateKeyViaMenu(keyFile);
		JInternalFrame view = application.requireInternalFrame(VIEW);
		return new JInternalFrameFixture(robot, view);
	}

	private static KeyPair newKeyPair(final KeyPairGeneratorAlgorithm algorithm) throws Exception
	{
		return KeyPairGeneratorAlgorithm.RSA.equals(algorithm)
			? KeyPairFactory.newKeyPair(algorithm, 2048)
			: KeyPairFactory.newKeyPair(algorithm);
	}

	private static boolean startsAsPem(final File file) throws IOException
	{
		return Files.readAllBytes(file.toPath())[0] == '-';
	}
}
