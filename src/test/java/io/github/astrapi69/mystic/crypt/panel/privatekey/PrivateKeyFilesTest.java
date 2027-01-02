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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.util.Optional;
import java.util.stream.Stream;

import org.bouncycastle.openssl.EncryptionException;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8EncryptorBuilder;
import org.bouncycastle.openssl.jcajce.JcePEMEncryptorBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.key.PublicKeyExtensions;
import io.github.astrapi69.crypt.data.key.reader.EncryptedPrivateKeyReader;
import io.github.astrapi69.crypt.data.key.writer.EncryptedPrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * Reading a private key from real files: which one needs a password, and what is said when it does
 * not open
 */
class PrivateKeyFilesTest
{

	private static final String PASSWORD = TestPasswords.throwaway();

	/**
	 * So many attempts that one of them decrypts to something with a valid padding: one in about
	 * 256 does, so all of them miss less than once in a million runs
	 */
	private static final int ATTEMPTS = 5_000;

	private static KeyPair rsa;

	@TempDir
	File directory;

	@BeforeAll
	static void newKeyPair() throws Exception
	{
		SecurityProviderSupport.ensureBouncyCastle();
		rsa = KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048);
	}

	/** Writes one kind of file */
	@FunctionalInterface
	interface Content
	{
		byte[] bytes() throws Exception;
	}

	static Stream<Arguments> protectedKeys()
	{
		return Stream.of(
			Arguments.of("PKCS#8 in DER, as the key generation window writes it",
				(Content)() -> EncryptedPrivateKeyWriter
					.encryptPrivateKeyWithPassword(rsa.getPrivate(), PASSWORD.toCharArray())),
			Arguments.of("PKCS#8 in PEM, as openssl pkcs8 writes it",
				(Content)PrivateKeyFilesTest::protectedPkcs8Pem),
			Arguments.of("PKCS#1 in PEM, as openssl rsa -traditional writes it",
				(Content)PrivateKeyFilesTest::protectedPkcs1Pem));
	}

	static Stream<Arguments> openKeys()
	{
		return Stream.of(
			Arguments.of("PEM",
				(Content)() -> ascii(PrivateKeyExtensions.toPemFormat(rsa.getPrivate()))),
			Arguments.of("PEM after a line of text",
				(Content)() -> ascii(
					"a line before\n" + PrivateKeyExtensions.toPemFormat(rsa.getPrivate()))),
			Arguments.of("DER", (Content)() -> rsa.getPrivate().getEncoded()));
	}

	static Stream<Arguments> filesWithoutAPrivateKey()
	{
		return Stream.of(
			Arguments.of("a public key in PEM",
				(Content)() -> ascii(PublicKeyExtensions.toPemFormat(rsa.getPublic()))),
			Arguments.of("a public key in DER", (Content)() -> rsa.getPublic().getEncoded()),
			Arguments.of("a note", (Content)() -> ascii("a note\n")),
			Arguments.of("nothing", (Content)() -> new byte[0]));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("protectedKeys")
	@DisplayName("a key that a password protects needs it, and opens with it")
	void aProtectedKey_opensWithItsPassword(final String kind, final Content content)
		throws Exception
	{
		File file = fileWith(content);

		assertTrue(PrivateKeyFiles.needsPassword(file));
		assertArrayEquals(rsa.getPrivate().getEncoded(),
			PrivateKeyFiles.read(file, PASSWORD.toCharArray()).getEncoded());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("protectedKeys")
	@DisplayName("another password, or an empty one, is named as the reason, with the file")
	void anotherPassword_isNamed(final String kind, final Content content) throws Exception
	{
		File file = fileWith(content);

		for (String wrong : new String[] { TestPasswords.throwaway(), "" })
		{
			assertEquals("The password does not open this private key: " + file,
				assertThrows(PrivateKeyNotOpenedException.class,
					() -> PrivateKeyFiles.read(file, wrong.toCharArray())).getMessage());
		}
	}

	@Test
	@DisplayName("the password that was asked for opens the key, and is overwritten")
	void thePasswordThatWasAskedFor_isOverwritten() throws Exception
	{
		File file = fileWith(PrivateKeyFilesTest::protectedPkcs8Pem);
		char[] answer = PASSWORD.toCharArray();

		Optional<PrivateKey> privateKey = PrivateKeyFiles.read(file, () -> Optional.of(answer));

		assertArrayEquals(rsa.getPrivate().getEncoded(), privateKey.orElseThrow().getEncoded());
		assertArrayEquals(new char[PASSWORD.length()], answer);
	}

	@Test
	@DisplayName("a wrong answer is overwritten as well")
	void aWrongAnswer_isOverwritten() throws Exception
	{
		File file = fileWith(PrivateKeyFilesTest::protectedPkcs8Pem);
		char[] answer = TestPasswords.throwaway().toCharArray();

		assertEquals("The password does not open this private key: " + file,
			assertThrows(PrivateKeyNotOpenedException.class,
				() -> PrivateKeyFiles.read(file, () -> Optional.of(answer))).getMessage());

		assertArrayEquals(new char[answer.length], answer);
	}

	@Test
	@DisplayName("a question that was cancelled gives no key, and no error")
	void aCancelledQuestion_givesNoKey() throws Exception
	{
		File file = fileWith(PrivateKeyFilesTest::protectedPkcs8Pem);

		assertEquals(Optional.empty(), PrivateKeyFiles.read(file, Optional::empty));
	}

	@Test
	@DisplayName("a password that is handed over stays the caller's")
	void aPasswordThatIsHandedOver_staysTheCallers() throws Exception
	{
		File file = fileWith(PrivateKeyFilesTest::protectedPkcs8Pem);
		char[] password = PASSWORD.toCharArray();

		PrivateKeyFiles.read(file, password);

		assertArrayEquals(PASSWORD.toCharArray(), password);
	}

	@Test
	@DisplayName("a wrong password is named as the reason also when what it decrypts happens to end like a key")
	void aWrongPasswordWhosePaddingFitsByChance_isNamed() throws Exception
	{
		File file = fileWith(PrivateKeyFilesTest::protectedPkcs1Pem);
		String wrong = Stream.generate(TestPasswords::throwaway).limit(ATTEMPTS)
			.filter(password -> thePaddingFits(file, password)).findFirst()
			.orElseThrow(() -> new AssertionError(
				"none of " + ATTEMPTS + " wrong passwords decrypted to something"));

		assertEquals("The password does not open this private key: " + file,
			assertThrows(PrivateKeyNotOpenedException.class,
				() -> PrivateKeyFiles.read(file, wrong.toCharArray())).getMessage());
	}

	@Test
	@DisplayName("a protected key file that is damaged is named with the reason, whatever the password is")
	void aDamagedProtectedKeyFile_isNamedWithTheReason() throws Exception
	{
		File file = fileWith(() -> ascii(
			"-----BEGIN ENCRYPTED PRIVATE KEY-----\nAAAA\n-----END ENCRYPTED PRIVATE KEY-----\n"));

		assertTrue(PrivateKeyFiles.needsPassword(file));
		String message = assertThrows(PrivateKeyNotOpenedException.class,
			() -> PrivateKeyFiles.read(file, PASSWORD.toCharArray())).getMessage();

		assertTrue(message.startsWith("The private key could not be read: " + file + "\n\n"),
			message);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("openKeys")
	@DisplayName("a key without a password opens from every format, and is not asked for one")
	void anOpenKey_opens(final String kind, final Content content) throws Exception
	{
		File file = fileWith(content);

		assertFalse(PrivateKeyFiles.needsPassword(file));
		assertArrayEquals(rsa.getPrivate().getEncoded(), PrivateKeyFiles.read(file).getEncoded());
		assertArrayEquals(rsa.getPrivate().getEncoded(),
			PrivateKeyFiles
				.read(file, () -> Assertions.fail("an open key was asked for a password"))
				.orElseThrow().getEncoded());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("filesWithoutAPrivateKey")
	@DisplayName("a file that holds something else is refused, without a password being asked for")
	void aFileWithoutAPrivateKey_isRefused(final String kind, final Content content)
		throws Exception
	{
		File file = fileWith(content);

		PrivateKeyNotOpenedException refused = assertThrows(PrivateKeyNotOpenedException.class,
			() -> {
				assertFalse(PrivateKeyFiles.needsPassword(file));
				PrivateKeyFiles.read(file);
			});

		assertEquals("This file does not start with a private key: " + file, refused.getMessage());
	}

	@Test
	@DisplayName("a key file that is damaged is named with the reason")
	void aDamagedKeyFile_isNamedWithTheReason() throws Exception
	{
		File file = fileWith(
			() -> ascii("-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----\n"));

		assertFalse(PrivateKeyFiles.needsPassword(file));
		String message = assertThrows(PrivateKeyNotOpenedException.class,
			() -> PrivateKeyFiles.read(file)).getMessage();

		assertTrue(
			message.matches("(?s)The private key could not be read: \\Q" + file + "\\E\n\n.+"),
			message);
	}

	@Test
	@DisplayName("a file that is not there is named with the reason")
	void aMissingFile_isNamedWithTheReason()
	{
		File file = new File(directory, "missing.pem");

		String message = assertThrows(PrivateKeyNotOpenedException.class,
			() -> PrivateKeyFiles.needsPassword(file)).getMessage();

		assertTrue(message.startsWith("The private key could not be read: " + file + "\n\n"),
			message);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("openKeys")
	@DisplayName("the window shows a PEM file as it is, and a key from another format as PEM")
	void theText_isTheFileOrThePem(final String kind, final Content content) throws Exception
	{
		File file = fileWith(content);
		PrivateKey privateKey = PrivateKeyFiles.read(file);

		String expected = "DER".equals(kind)
			? PrivateKeyExtensions.toPemFormat(privateKey)
			: Files.readString(file.toPath());

		assertEquals(expected, PrivateKeyFiles.textOf(privateKey, file));
	}

	@Test
	@DisplayName("the public key is the one of the key pair")
	void thePublicKey_isTheOneOfTheKeyPair() throws Exception
	{
		assertArrayEquals(rsa.getPublic().getEncoded(), PrivateKeyFiles
			.publicKeyOf(rsa.getPrivate(), new File(directory, "key.pem")).getEncoded());
	}

	@Test
	@DisplayName("a failure without a message is named by its type")
	void aFailureWithoutAMessage_isNamedByItsType()
	{
		assertEquals("IOException", PrivateKeyFiles.reasonOf(new IOException()));
		assertEquals("gone", PrivateKeyFiles.reasonOf(new IOException("gone")));
	}

	private File fileWith(final Content content) throws Exception
	{
		File file = new File(directory, "key.file");
		Files.write(file.toPath(), content.bytes());
		return file;
	}

	/** Whether decrypting ends without a complaint about the padding, so that only parsing fails */
	private static boolean thePaddingFits(final File file, final String password)
	{
		return !(assertThrows(IOException.class,
			() -> EncryptedPrivateKeyReader.readPasswordProtectedPrivateKey(file,
				password.toCharArray())) instanceof EncryptionException);
	}

	private static byte[] ascii(final String text)
	{
		return text.getBytes(StandardCharsets.US_ASCII);
	}

	private static byte[] protectedPkcs8Pem() throws Exception
	{
		StringWriter pem = new StringWriter();
		try (JcaPEMWriter writer = new JcaPEMWriter(pem))
		{
			writer.writeObject(new JcaPKCS8Generator(rsa.getPrivate(),
				new JceOpenSSLPKCS8EncryptorBuilder(JcaPKCS8Generator.AES_256_CBC)
					.setPassword(PASSWORD.toCharArray()).build()));
		}
		return ascii(pem.toString());
	}

	private static byte[] protectedPkcs1Pem() throws Exception
	{
		StringWriter pem = new StringWriter();
		try (JcaPEMWriter writer = new JcaPEMWriter(pem))
		{
			writer.writeObject(rsa.getPrivate(),
				new JcePEMEncryptorBuilder("AES-128-CBC").build(PASSWORD.toCharArray()));
		}
		return ascii(pem.toString());
	}
}
