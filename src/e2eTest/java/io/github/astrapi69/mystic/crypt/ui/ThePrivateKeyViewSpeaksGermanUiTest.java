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

import java.awt.Window;
import java.io.File;
import java.security.PrivateKey;
import java.util.List;
import java.util.Locale;

import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.EncryptedPrivateKeyWriter;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * "Open private key" in a German run: the question for the password of a protected key, and the
 * window the key opens in (#150)
 */
class ThePrivateKeyViewSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String VIEW = "Ansicht des privaten Schlüssels";

	private ApplicationSteps application;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void signIn() throws Exception
	{
		File databaseFile = new File(tempHome, "german-private-key.mcrdb");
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
	@DisplayName("the question for the password of a private key is German, and its answer opens the key")
	void thePasswordOfAKey_isAskedForInGerman() throws Exception
	{
		String keyPassword = TestPasswords.throwaway();
		File keyFile = new File(tempHome, "protected.key");
		EncryptedPrivateKeyWriter.encryptPrivateKeyWithPassword(newPrivateKey(), keyFile,
			keyPassword.toCharArray());

		application.pickThePrivateKeyToOpen(keyFile);

		DialogFixture question = application.findDialogWithTitle("Passwort eingeben");
		Window window = question.target();
		assertEquals(List.of(), ShownTexts.missingIn(window, "Passwort:", "OK", "Abbrechen"),
			() -> "missing among " + ShownTexts.in(window));
		assertEquals(List.of(), CutOffContent.onceLaidOut(window));
		GuiActionRunner.execute(() -> question.textBox().target().setText(keyPassword));
		SwingUtilities
			.invokeLater(() -> question.button(JButtonMatcher.withText("OK")).target().doClick());
		application.requireInternalFrame(VIEW);
	}

	@Test
	@DisplayName("the window of a private key has German labels and buttons that fit")
	void theWindowOfAKey_isShownInGerman() throws Exception
	{
		File keyFile = new File(tempHome, "opened.pem");
		PrivateKeyWriter.writeInPemFormat(newPrivateKey(), keyFile);

		application.pickThePrivateKeyToOpen(keyFile);

		JInternalFrame view = application.requireInternalFrame(VIEW);
		assertEquals(List.of(),
			ShownTexts.missingIn(view, "Schlüssellänge", "Privater Schlüssel",
				"Öffentlicher Schlüssel", "Zu verschlüsselnder Text", "Verschlüsseln >",
				"< Entschlüsseln", "Verschlüsselter Text"),
			() -> "missing among " + ShownTexts.in(view));
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(view)));
	}

	private static PrivateKey newPrivateKey() throws Exception
	{
		return KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048).getPrivate();
	}
}
