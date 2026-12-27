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
package io.github.astrapi69.mystic.crypt.plugin.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.stream.Stream;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.model.AesRsaCryptModel;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyStringDecryptor;
import io.github.astrapi69.mystic.crypt.key.PublicKeyStringEncryptor;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;

/**
 * The host encrypts and decrypts with the signed-in vault's key file for a plugin, which never sees
 * the key (#678)
 */
class SignedInKeyCryptTest
{

	private static final String RULE_TABLE = "<list><KeyValuePair><key>a</key></KeyValuePair></list>";

	private static ApplicationModelBean withKeyFile(final KeyPair keyPair)
	{
		return ApplicationModelBean.builder()
			.masterPwFileModelBean(MasterPwFileModelBean.builder()
				.privateKeyInfo(KeyModelExtensions.toKeyModel(keyPair.getPrivate())).build())
			.build();
	}

	@Test
	@DisplayName("what it encrypts it decrypts again, and the bytes are not the text")
	void encrypt_thenDecrypt_givesTheTextBack() throws Exception
	{
		ApplicationModelBean signedIn = withKeyFile(KeyPairFactory.newKeyPair("RSA"));
		SignedInKeyCrypt crypt = new SignedInKeyCrypt(() -> signedIn);

		byte[] encrypted = crypt.encrypt(RULE_TABLE);

		assertTrue(crypt.isAvailable());
		assertFalse(Arrays.equals(RULE_TABLE.getBytes(StandardCharsets.UTF_8), encrypted));
		assertEquals(RULE_TABLE, crypt.decrypt(encrypted));
	}

	@Test
	@DisplayName("it reads and writes what the library's own encryptor and decryptor do with the same key")
	void theFormat_isTheOneOfTheLibrary() throws Exception
	{
		KeyPair keyPair = KeyPairFactory.newKeyPair("RSA");
		SignedInKeyCrypt crypt = new SignedInKeyCrypt(() -> withKeyFile(keyPair));
		byte[] writtenByTheLibrary = RuntimeExceptionDecorator
			.decorate(() -> new PublicKeyStringEncryptor(keyPair.getPublic()).encrypt(RULE_TABLE));

		assertEquals(RULE_TABLE, crypt.decrypt(writtenByTheLibrary));
		assertEquals(RULE_TABLE,
			RuntimeExceptionDecorator
				.decorate(() -> new PrivateKeyStringDecryptor(keyPair.getPrivate())
					.decrypt(crypt.encrypt(RULE_TABLE))));
	}

	@Test
	@DisplayName("a file of 8.18 and earlier, a serialized Java object, still opens (#1259)")
	void aFileOfAnEarlierRelease_opens() throws Exception
	{
		KeyPair keyPair = KeyPairFactory.newKeyPair("RSA");
		SignedInKeyCrypt crypt = new SignedInKeyCrypt(() -> withKeyFile(keyPair));
		byte[] ofAnEarlierRelease = asTheReleasesUpTo818Wrote(keyPair.getPublic(), RULE_TABLE);

		assertEquals("aced0005", HexFormat.of().formatHex(ofAnEarlierRelease, 0, 4));
		assertEquals(RULE_TABLE, crypt.decrypt(ofAnEarlierRelease));
	}

	@Test
	@DisplayName("what it writes names its format: the marker MCKE and the version 1 (#1259)")
	void whatItWrites_namesItsFormat() throws Exception
	{
		ApplicationModelBean signedIn = withKeyFile(KeyPairFactory.newKeyPair("RSA"));

		byte[] encrypted = new SignedInKeyCrypt(() -> signedIn).encrypt(RULE_TABLE);

		assertEquals("MCKE", new String(encrypted, 0, 4, StandardCharsets.US_ASCII));
		assertEquals(1, encrypted[4]);
	}

	@Test
	@DisplayName("it reads the vault signed in at each call, not the one at its creation")
	void theVault_isReadAtEachCall() throws Exception
	{
		ApplicationModelBean[] signedIn = { withKeyFile(KeyPairFactory.newKeyPair("RSA")) };
		SignedInKeyCrypt crypt = new SignedInKeyCrypt(() -> signedIn[0]);
		byte[] encryptedForTheFirst = crypt.encrypt(RULE_TABLE);

		signedIn[0] = withKeyFile(KeyPairFactory.newKeyPair("RSA"));

		assertNotEquals(RULE_TABLE, decryptedOrNull(crypt, encryptedForTheFirst),
			"another vault's key file does not read the first vault's file");
		signedIn[0] = null;
		assertFalse(crypt.isAvailable(), "signed out, there is no key file");
	}

	static Stream<Arguments> withoutAKeyFile()
	{
		return Stream.of(Arguments.of("nothing signed in", null),
			Arguments.of("a model without credentials",
				ApplicationModelBean.builder().masterPwFileModelBean(null).build()),
			Arguments.of("a master password only",
				ApplicationModelBean.builder()
					.masterPwFileModelBean(MasterPwFileModelBean.builder()
						.masterPw(TestPasswords.throwaway().toCharArray()).withMasterPw(true)
						.withKeyFile(false).build())
					.build()));
	}

	@ParameterizedTest(name = "{0}: not available, and both operations refuse")
	@MethodSource("withoutAKeyFile")
	void withoutAKeyFile_bothRefuse(final String which, final ApplicationModelBean model)
	{
		SignedInKeyCrypt crypt = new SignedInKeyCrypt(() -> model);

		assertFalse(crypt.isAvailable(), which);
		assertThrows(VaultAccessRefusedException.class, () -> crypt.encrypt(RULE_TABLE), which);
		assertThrows(VaultAccessRefusedException.class, () -> crypt.decrypt(new byte[] { 1 }),
			which);
	}

	/**
	 * The bytes as mystic-crypt before 14.0 wrote them, built by hand, because the encryptor on the
	 * class path writes the new format: the text as a serialized string, encrypted with AES-GCM and
	 * a nonce in front, beside its key, which is encrypted with RSA and OAEP, both in one
	 * serialized object
	 */
	private static byte[] asTheReleasesUpTo818Wrote(final PublicKey publicKey, final String text)
		throws Exception
	{
		KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
		keyGenerator.init(128);
		SecretKey contentKey = keyGenerator.generateKey();
		byte[] nonce = new byte[12];
		new SecureRandom().nextBytes(nonce);
		Cipher contentCipher = Cipher.getInstance("AES/GCM/NoPadding");
		contentCipher.init(Cipher.ENCRYPT_MODE, contentKey, new GCMParameterSpec(128, nonce));
		byte[] sealedText = contentCipher.doFinal(serialized(text));
		byte[] content = Arrays.copyOf(nonce, nonce.length + sealedText.length);
		System.arraycopy(sealedText, 0, content, nonce.length, sealedText.length);
		Cipher keyCipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA1AndMGF1Padding");
		keyCipher.init(Cipher.ENCRYPT_MODE, publicKey);
		return serialized(
			new AesRsaCryptModel(keyCipher.doFinal(contentKey.getEncoded()), content));
	}

	private static byte[] serialized(final Serializable object) throws IOException
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ObjectOutputStream stream = new ObjectOutputStream(bytes))
		{
			stream.writeObject(object);
		}
		return bytes.toByteArray();
	}

	private static String decryptedOrNull(final SignedInKeyCrypt crypt, final byte[] encrypted)
	{
		try
		{
			return crypt.decrypt(encrypted);
		}
		catch (RuntimeException refused)
		{
			return null;
		}
	}
}
