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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;
import io.github.astrapi69.mystic.crypt.pw.PassphraseEnvelope;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerReader;
import io.github.astrapi69.mystic.crypt.vault.container.ReadContainer;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;

/**
 * What an envelope held is overwritten once the vault is open, and also when it was refused (#294,
 * #866). Every test keeps the array across the call and reads it afterwards: zeros, not a reference
 * that was dropped.
 */
class DecryptedVaultContentTest
{

	private static final ApplicationModelBean VAULT = SampleVaults.aVaultWith(entry -> {
	});

	/** One of the ways to read what an envelope held */
	@FunctionalInterface
	private interface Reading
	{
		Object of(byte[] content) throws Exception;
	}

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	static Stream<Arguments> everyContentThatOpens() throws IOException
	{
		Reading password = DecryptedVaultContent::behindThePassword;
		Reading keyFile = DecryptedVaultContent::behindTheKeyFile;
		return Stream.of(
			Arguments.of("the xml behind a password", xml().getBytes(StandardCharsets.UTF_8),
				password),
			Arguments.of("the container behind a password", container(), password),
			Arguments.of("the xml behind a key file", serialized(xml()), keyFile),
			Arguments.of("the container behind a key file", container(), keyFile),
			Arguments.of("the container behind a password and a key file", container(),
				(Reading)DecryptedVaultContent::behindBothFactors));
	}

	@ParameterizedTest(name = "{0} is overwritten, and the model holds the vault")
	@MethodSource("everyContentThatOpens")
	void theContent_isOverwritten_whenItOpened(final String name, final byte[] content,
		final Reading reading) throws Exception
	{
		ApplicationModelBean opened = (ApplicationModelBean)reading.of(content);

		assertAllZero(content);
		assertEquals(SampleVaults.entryLines(VAULT), SampleVaults.entryLines(opened));
	}

	static Stream<Arguments> everyContentThatIsRefused() throws Exception
	{
		Reading password = DecryptedVaultContent::behindThePassword;
		Reading keyFile = DecryptedVaultContent::behindTheKeyFile;
		Reading text = DecryptedVaultContent::textBehindTheKeyFile;
		byte[] noXml = "no xml at all".getBytes(StandardCharsets.UTF_8);
		return Stream.of(
			Arguments.of("text that is no xml behind a password", noXml.clone(), password,
				VaultContentUnreadableException.class),
			Arguments.of("a container that was cut off, behind a password", cutOff(), password,
				VaultContentUnreadableException.class),
			Arguments.of("text that is no xml behind a key file", serialized("no xml at all"),
				keyFile, VaultContentUnreadableException.class),
			Arguments.of("a container that was cut off, behind a key file", cutOff(), keyFile,
				VaultContentUnreadableException.class),
			Arguments.of("bytes that are no object stream behind a key file", noXml.clone(),
				keyFile, VaultFormatUnknownException.class),
			Arguments.of("a list behind a key file", serialized(new ArrayList<>(List.of("a"))),
				keyFile, VaultFormatUnknownException.class),
			Arguments.of("a password layer behind a key file alone",
				PassphraseEnvelope.encrypt(PasswordVaultFormat.MAGIC, container(),
					TestPasswords.throwawayChars()),
				keyFile, VaultNeedsItsPasswordException.class),
			Arguments.of("a container that was cut off, behind a password and a key file", cutOff(),
				(Reading)DecryptedVaultContent::behindBothFactors,
				VaultContentUnreadableException.class),
			Arguments.of("an xml behind a password and a key file in the format of 9.0",
				xml().getBytes(StandardCharsets.UTF_8),
				(Reading)DecryptedVaultContent::behindBothFactors,
				VaultFormatUnknownException.class),
			Arguments.of("a list where the password layer is expected",
				serialized(new ArrayList<>(List.of("a"))), text, VaultFormatUnknownException.class),
			Arguments.of("a container where the password layer is expected", container(), text,
				VaultOpensWithTheKeyFileAloneException.class));
	}

	@ParameterizedTest(name = "{0} is overwritten, and refused")
	@MethodSource("everyContentThatIsRefused")
	void theContent_isOverwritten_whenItIsRefused(final String name, final byte[] content,
		final Reading reading, final Class<? extends Exception> refusal)
	{
		assertThrows(refusal, () -> reading.of(content));

		assertAllZero(content);
	}

	@Test
	@DisplayName("a password layer of format 9.0 is overwritten when the password opened it and when it did not")
	void aPasswordLayer_isOverwritten() throws Exception
	{
		char[] password = TestPasswords.throwawayChars();
		byte[] opened = PassphraseEnvelope.encrypt(PasswordVaultFormat.MAGIC, container(),
			password);
		byte[] refused = opened.clone();

		ApplicationXmlFileReader.behindTheKeyEnvelopeAndThePassword(opened, password);
		assertThrows(SecurityException.class, () -> ApplicationXmlFileReader
			.behindTheKeyEnvelopeAndThePassword(refused, TestPasswords.throwawayChars()));

		assertAllZero(opened);
		assertAllZero(refused);
	}

	@Test
	@DisplayName("the stream around a password layer is overwritten, and the layer is there")
	void theStreamAroundAPasswordLayer_isOverwritten() throws Exception
	{
		byte[] content = serialized("the password layer");

		assertEquals("the password layer", DecryptedVaultContent.textBehindTheKeyFile(content));

		assertAllZero(content);
	}

	@Test
	@DisplayName("the characters of an xml are overwritten when it opened and when it is refused")
	void theCharactersOfAnXml_areOverwritten()
	{
		char[] opened = xml().toCharArray();
		char[] refused = "no xml at all".toCharArray();

		DecryptedVaultContent.ofTheXml(opened);
		assertThrows(VaultContentUnreadableException.class,
			() -> DecryptedVaultContent.ofTheXml(refused));

		assertAllZero(opened);
		assertAllZero(refused);
	}

	@Test
	@DisplayName("what was read out of a container is overwritten, and the model keeps copies of its own")
	void whatWasReadOutOfAContainer_isOverwritten_whenItOpened()
	{
		ReadContainer read = read();
		List<char[]> passwords = passwordsOf(read);
		List<byte[]> attachments = List.copyOf(read.blobs().values());

		ApplicationModelBean opened = VaultContainerOpening.toModel(read, "9.0",
			MasterPwFileModelBean.builder().withMasterPw(true).build());

		assertOverwritten(passwords, attachments);
		assertEquals(SampleVaults.entryLines(VAULT), SampleVaults.entryLines(opened));
		assertArrayEquals("the recovery codes".getBytes(StandardCharsets.UTF_8), SampleVaults
			.entriesOf(opened, "root").getFirst().getResources().getFirst().getContent());
	}

	@Test
	@DisplayName("what was read out of a container is overwritten when there is no model of it")
	void whatWasReadOutOfAContainer_isOverwritten_whenItIsRefused()
	{
		ReadContainer read = read();
		byte[] attachmentOfNoEntry = "of no entry".getBytes(StandardCharsets.UTF_8);
		ReadContainer withoutItsAttachment = new ReadContainer(read.document(),
			Map.of("another attachment", attachmentOfNoEntry), false);
		List<char[]> passwords = passwordsOf(read);

		assertThrows(VaultContentUnreadableException.class,
			() -> VaultContainerOpening.toModel(withoutItsAttachment, "9.0",
				MasterPwFileModelBean.builder().withMasterPw(true).build()));

		assertOverwritten(passwords, List.of(attachmentOfNoEntry));
	}

	private static void assertOverwritten(final List<char[]> passwords,
		final List<byte[]> attachments)
	{
		assertEquals(2, passwords.size(), "both entries of the vault carry a password");
		assertEquals(1, attachments.size());
		passwords.forEach(DecryptedVaultContentTest::assertAllZero);
		attachments.forEach(DecryptedVaultContentTest::assertAllZero);
	}

	private static List<char[]> passwordsOf(final ReadContainer read)
	{
		return read.document().entries().stream().map(entry -> entry.content().password()).toList();
	}

	private static ReadContainer read()
	{
		return ContainerReader.read(container(), VaultContentLimits.STARTING_VALUES);
	}

	private static byte[] container()
	{
		return FormatNineVaults.containerOf(VAULT);
	}

	private static byte[] cutOff()
	{
		byte[] container = container();
		return Arrays.copyOf(container, container.length - 1);
	}

	private static String xml()
	{
		return new String(VaultXmlCodec.toXml(VAULT));
	}

	private static byte[] serialized(final Serializable object) throws IOException
	{
		ByteArrayOutputStream stream = new ByteArrayOutputStream();
		try (ObjectOutputStream objects = new ObjectOutputStream(stream))
		{
			objects.writeObject(object);
		}
		return stream.toByteArray();
	}

	private static void assertAllZero(final byte[] content)
	{
		assertTrue(content.length > 0, "an empty array proves nothing");
		assertArrayEquals(new byte[content.length], content);
	}

	private static void assertAllZero(final char[] content)
	{
		assertTrue(content.length > 0, "an empty array proves nothing");
		assertArrayEquals(new char[content.length], content);
	}
}
