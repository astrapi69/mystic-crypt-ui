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
package io.github.astrapi69.mystic.crypt.plugin.keygen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Window;
import java.security.Security;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.api.key.KeySize;

/**
 * What the key generation window says when an operation fails. It used to write the reason into the
 * log only, so a click on Decrypt with somebody else's text did nothing at all.
 */
class KeyGenerationFailuresTest
{

	private static final long DIALOG_TIMEOUT_MILLIS = 10_000;

	/** What a dialog said */
	record Said(String title, String text) {
	}

	/** A text the window's key pair cannot decrypt */
	record ForeignText(String name, KeyPairGeneratorAlgorithm algorithm, String text) {
		@Override
		public String toString()
		{
			return algorithm + ": " + name;
		}
	}

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	static Stream<ForeignText> foreignTexts()
	{
		return Stream.of(KeyPairGeneratorAlgorithm.RSA, KeyPairGeneratorAlgorithm.EC)
			.flatMap(algorithm -> Stream.of(
				new ForeignText("no hexadecimal digits", algorithm, "hello there"),
				new ForeignText("too short", algorithm, "abcd"),
				new ForeignText("encrypted with another key pair", algorithm,
					encryptedWithAnotherKeyPairOf(algorithm))));
	}

	private static String encryptedWithAnotherKeyPairOf(final KeyPairGeneratorAlgorithm algorithm)
	{
		GenerateKeysPanel other = KeygenTestPanels.panelWithAKeyPairOf(algorithm);
		other.getEnDecryptPanel().getTxtToEncrypt().setText("for somebody else");
		other.getEnDecryptPanel().getBtnEncrypt().doClick();
		return other.getEnDecryptPanel().getTxtEncrypted().getText();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("foreignTexts")
	@DisplayName("a text the key pair cannot decrypt is refused with the reason and stays where it is")
	void aTextThatCannotBeDecrypted_isRefusedWithTheReason(final ForeignText foreign)
		throws Exception
	{
		GenerateKeysPanel panel = KeygenTestPanels.panelWithAKeyPairOf(foreign.algorithm());
		panel.getEnDecryptPanel().getTxtEncrypted().setText(foreign.text());

		Said said = whatIsSaidAfter(panel.getEnDecryptPanel().getBtnDecrypt());

		assertEquals("Decryption failed", said.title());
		assertTrue(said.text().matches("(?s)The text could not be decrypted: \\S.*"), said.text());
		assertFalse(said.text().contains("null"), said.text());
		assertEquals(foreign.text(), panel.getEnDecryptPanel().getTxtEncrypted().getText());
	}

	@Test
	@DisplayName("every key size the window offers is one a key can have")
	void everyOfferedKeySize_isOneAKeyCanHave()
	{
		JComboBox<KeySize> keySizes = new GenerateKeysPanel().getCryptographyPanel()
			.getCmbKeySize();

		assertEquals(
			List.of(KeySize.KEYSIZE_1024, KeySize.KEYSIZE_2048, KeySize.KEYSIZE_4096,
				KeySize.KEYSIZE_8192, KeySize.KEYSIZE_16384, KeySize.KEYSIZE_32768),
			IntStream.range(0, keySizes.getItemCount()).mapToObj(keySizes::getItemAt).toList());
	}

	@Test
	@DisplayName("a key pair that cannot be generated is said, and the one before it can no longer be saved")
	void aFailedGeneration_isSaid_andLeavesNothingToSave() throws Exception
	{
		GenerateKeysPanel panel = KeygenTestPanels.panelWithAnRsaKeyPair();
		CryptographyPanel keys = panel.getCryptographyPanel();
		assertTrue(keys.getBtnSavePrivateKey().isEnabled(), "there is a key pair to save");
		// no key has this size, so the generator refuses it
		panel.getModelObject().setKeySize(KeySize.UNKNOWN);

		Said said = whatIsSaidAfter(keys.getBtnGenerate());

		assertEquals("Key generation failed", said.title());
		assertTrue(said.text().matches("(?s)The key pair was not generated: \\S.*"), said.text());
		assertEquals("", keys.getTxtPrivateKey().getText());
		assertEquals("", keys.getTxtPublicKey().getText());
		assertNull(panel.getModelObject().getPrivateKey());
		assertNull(panel.getModelObject().getPublicKey());
		assertFalse(keys.getBtnSavePrivateKey().isEnabled(), "save private key");
		assertFalse(keys.getBtnSavePrivKeyWithPw().isEnabled(), "save with password");
		assertFalse(keys.getBtnSavePublicKey().isEnabled(), "save public key");
		assertFalse(keys.getBtnSaveCertificate().isEnabled(), "save certificate");
		panel.getEnDecryptPanel().getTxtToEncrypt().setText("anything");
		assertFalse(panel.getEnDecryptPanel().getBtnEncrypt().isEnabled(), "encrypt");
	}

	/** Presses the button, reads the message dialog that opens and closes it */
	private static Said whatIsSaidAfter(final AbstractButton button) throws Exception
	{
		// not waited for: the click blocks the event thread until the dialog is closed
		SwingUtilities.invokeLater(button::doClick);
		long deadline = System.currentTimeMillis() + DIALOG_TIMEOUT_MILLIS;
		AtomicReference<Said> said = new AtomicReference<>();
		while (said.get() == null && System.currentTimeMillis() < deadline)
		{
			SwingUtilities.invokeAndWait(() -> said.set(readAndCloseTheDialog()));
			Thread.sleep(50);
		}
		if (said.get() == null)
		{
			throw new AssertionError("nothing was said within " + DIALOG_TIMEOUT_MILLIS + " ms");
		}
		return said.get();
	}

	private static Said readAndCloseTheDialog()
	{
		for (Window window : Window.getWindows())
		{
			if (window instanceof JDialog dialog && dialog.isShowing()
				&& dialog.getContentPane().getComponent(0)instanceof JOptionPane optionPane)
			{
				Said said = new Said(dialog.getTitle(), String.valueOf(optionPane.getMessage()));
				dialog.dispose();
				return said;
			}
		}
		return null;
	}
}
