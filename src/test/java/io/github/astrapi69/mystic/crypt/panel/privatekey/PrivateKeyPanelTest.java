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
package io.github.astrapi69.mystic.crypt.panel.privatekey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.security.KeyPair;
import java.security.KeyPairGenerator;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.crypt.data.key.PublicKeyExtensions;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyHexDecryptor;
import io.github.astrapi69.mystic.crypt.key.PublicKeyHexEncryptor;
import io.github.astrapi69.mystic.crypt.panel.keygen.EnDecryptPanel;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * What the window of an opened private key shows for each kind of key
 */
class PrivateKeyPanelTest
{

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@ParameterizedTest(name = "{0}, length {1}")
	@DisplayName("the size is the length where the library knows it, and the type of the key otherwise")
	@CsvSource({ "RSA, 2048, 2048", "EC, 1, 1", "Ed25519, 0, Ed25519", "ML-DSA-65, -1, ML-DSA-65" })
	void theSize_isTheLengthOrTheType(final String algorithm, final int keyLength,
		final String shown) throws Exception
	{
		KeyPair keyPair = KeyPairGenerator
			.getInstance(algorithm, BouncyCastleProvider.PROVIDER_NAME).generateKeyPair();

		PrivateKeyPanel panel = PrivateKeyPanel.of(modelOf(keyPair).keyLength(keyLength).build(),
			"the key");

		assertEquals(shown, panel.getPrivateKeyViewPanel().getLblKeySizeDisplay().getText());
	}

	@Test
	@DisplayName("the window shows both keys, and without an encryptor why no text can be encrypted")
	void withoutAnEncryptor_theReasonIsShown() throws Exception
	{
		KeyPair keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();

		PrivateKeyPanel panel = PrivateKeyPanel.of(modelOf(keyPair).build(), "the key");
		panel.getEnDecryptPanel().getTxtToEncrypt().setText("a text");

		assertEquals("the key", panel.getPrivateKeyViewPanel().getTxtPrivateKey().getText());
		assertEquals(PublicKeyExtensions.toPemFormat(keyPair.getPublic()),
			panel.getPrivateKeyViewPanel().getTxtPublicKey().getText());
		assertFalse(panel.getEnDecryptPanel().getBtnEncrypt().isEnabled());
		assertEquals("Only an RSA key can encrypt and decrypt a text here.",
			panel.getEnDecryptPanel().getLblReason().getText());
	}

	@Test
	@DisplayName("with an RSA key a text is encrypted and decrypted again")
	void withAnRsaKey_aTextGoesThereAndBack() throws Exception
	{
		KeyPair keyPair = KeyPairGenerator.getInstance("RSA").generateKeyPair();
		PrivateKeyPanel panel = PrivateKeyPanel
			.of(modelOf(keyPair).decryptor(new PrivateKeyHexDecryptor(keyPair.getPrivate()))
				.encryptor(new PublicKeyHexEncryptor(keyPair.getPublic())).build(), "the key");
		EnDecryptPanel texts = panel.getEnDecryptPanel();

		texts.getTxtToEncrypt().setText("a text");
		texts.getBtnEncrypt().doClick();
		assertEquals("", texts.getTxtToEncrypt().getText());
		assertNotEquals("", texts.getTxtEncrypted().getText());
		texts.getBtnDecrypt().doClick();

		assertEquals("a text", texts.getTxtToEncrypt().getText());
		assertEquals("", texts.getTxtEncrypted().getText());
	}

	private static PrivateKeyModelBean.PrivateKeyModelBeanBuilder modelOf(final KeyPair keyPair)
	{
		return PrivateKeyModelBean.builder().privateKey(keyPair.getPrivate())
			.publicKey(keyPair.getPublic());
	}
}
