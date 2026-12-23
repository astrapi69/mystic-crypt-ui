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
package io.github.astrapi69.mystic.crypt.keepass;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.format.KdbxHeader;
import org.linguafranca.pwdb.format.KdbxStreamFormat;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;
import org.linguafranca.pwdb.kdbx.jackson.KdbxHistory;
import org.linguafranca.pwdb.security.Encryption;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * An older version of an entry that carries an attachment, read from a KDBX file the way KeePass
 * and KeePassXC write one. KeePassJava2 attaches only the entries of the tree to the database, so
 * the entries inside {@code <History>} have none and reading their attachments fails; the import
 * attaches them first. Every file here is written and read back through the library, so the history
 * entries are in the state a real file puts them in.
 */
class KeePassHistoryAttachmentTest
{

	private static final String CURRENT_ATTACHMENT = "current.txt";

	/**
	 * The file formats the shapes are written in: KDBX 3.1 and KDBX 4 with the library's default
	 * key derivation (Argon2d) and with AES-KDF, the one the files of KeePass 2.x often use. KDBX 4
	 * keeps attachments in the inner header, KDBX 3.1 in the XML meta section.
	 */
	enum Format
	{
		KDBX_3_1(3, Encryption.KeyDerivationFunction.AES, () -> new KdbxHeader(3)), KDBX_4_ARGON2D(
			4, Encryption.KeyDerivationFunction.ARGON2, () -> new KdbxHeader(4)), KDBX_4_AES_KDF(4,
				Encryption.KeyDerivationFunction.AES, () -> {
					KdbxHeader header = new KdbxHeader(4);
					header.setKeyDerivationFunction(Encryption.KeyDerivationFunction.AES);
					return header;
				});

		final int majorVersion;
		final Encryption.KeyDerivationFunction keyDerivation;
		final Supplier<KdbxHeader> header;

		Format(final int majorVersion, final Encryption.KeyDerivationFunction keyDerivation,
			final Supplier<KdbxHeader> header)
		{
			this.majorVersion = majorVersion;
			this.keyDerivation = keyDerivation;
			this.header = header;
		}
	}

	static Stream<Arguments> historyShapes()
	{
		List<Arguments> shapes = List.of(
			Arguments.of("one version with one attachment", List.of(List.of("a.txt"))),
			Arguments.of("one version with two attachments", List.of(List.of("a.txt", "b.bin"))),
			Arguments.of("one version without an attachment", List.of(List.<String> of())),
			Arguments.of("three versions, with, without and with two attachments",
				List.of(List.of("a.txt"), List.<String> of(), List.of("a.txt", "b.bin"))));
		List<Arguments> formatsAndShapes = new ArrayList<>();
		for (Format format : Format.values())
		{
			for (Arguments shape : shapes)
			{
				formatsAndShapes.add(Arguments.of(format, shape.get()[0], shape.get()[1]));
			}
		}
		return formatsAndShapes.stream();
	}

	static Stream<Arguments> formats()
	{
		return Stream.of(Format.values()).map(Arguments::of);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("formats")
	@DisplayName("the file is written in the format the case names, key derivation included")
	void write_producesTheNamedFormat(final Format format) throws IOException
	{
		byte[] file = write(new KdbxDatabase(), format);

		KdbxStreamFormat captured = new KdbxStreamFormat(new KdbxHeader());
		KdbxDatabase.read(captured, new KdbxCredentials(PASSWORD), new ByteArrayInputStream(file));
		KdbxHeader header = captured.getStreamConfiguration();
		assertEquals(format.majorVersion, header.getVersion());
		assertEquals(format.keyDerivation.getKdfUuid(),
			header.getKeyDerivationFunction().getKdfUuid());
		assertEquals(Encryption.Cipher.AES.getCipherUuid(),
			header.getCipherAlgorithm().getCipherUuid());
	}

	@ParameterizedTest(name = "{0}: {1}")
	@MethodSource("historyShapes")
	@DisplayName("the history versions of a file keep their attachments when converted")
	void conversion_keepsTheAttachmentsOfEveryHistoryVersion(final Format format,
		final String shape, final List<List<String>> attachmentNamesPerVersion) throws IOException
	{
		KdbxEntry read = readBack(fileWithHistory(attachmentNamesPerVersion, format));

		MysticCryptEntryModelBean bean = KeePassEntryConverter.toEntryModelBean(read);

		assertHistoryCarries(bean, attachmentNamesPerVersion);
	}

	@ParameterizedTest(name = "{0}: {1}")
	@MethodSource("historyShapes")
	@DisplayName("import, export and read again returns the same history attachments")
	void roundTrip_returnsTheSameBytesForEveryHistoryVersion(final Format format,
		final String shape, final List<List<String>> attachmentNamesPerVersion) throws IOException
	{
		MysticCryptEntryModelBean imported = KeePassEntryConverter
			.toEntryModelBean(readBack(fileWithHistory(attachmentNamesPerVersion, format)));
		KdbxDatabase exported = new KdbxDatabase();
		exported.getRootGroup().addEntry(KeePassEntryConverter.toJacksonEntry(exported, imported));

		MysticCryptEntryModelBean again = KeePassEntryConverter
			.toEntryModelBean(readBack(write(exported, format)));

		assertHistoryCarries(again, attachmentNamesPerVersion);
	}

	private static void assertHistoryCarries(final MysticCryptEntryModelBean bean,
		final List<List<String>> attachmentNamesPerVersion)
	{
		Map<String, byte[]> own = resourcesOf(bean);
		assertEquals(Set.of(CURRENT_ATTACHMENT), own.keySet(), "the entry's own attachment");
		assertArrayEquals(contentOf(-1, CURRENT_ATTACHMENT), own.get(CURRENT_ATTACHMENT));
		assertNotNull(bean.getHistory());
		assertEquals(attachmentNamesPerVersion.size(), bean.getHistory().size(),
			"number of history versions");
		for (int index = 0; index < attachmentNamesPerVersion.size(); index++)
		{
			Map<String, byte[]> expected = new TreeMap<>();
			for (String name : attachmentNamesPerVersion.get(index))
			{
				expected.put(name, contentOf(index, name));
			}
			Map<String, byte[]> actual = resourcesOf(bean.getHistory().get(index));
			assertEquals(expected.keySet(), actual.keySet(),
				"attachment names of history version " + index);
			expected.forEach((name, content) -> assertArrayEquals(content, actual.get(name),
				"content of " + name));
		}
	}

	private static Map<String, byte[]> resourcesOf(final MysticCryptEntryModelBean bean)
	{
		Map<String, byte[]> resources = new TreeMap<>();
		for (FileContentInfo resource : bean.getResources())
		{
			resources.put(resource.getName(), resource.getContent());
		}
		return resources;
	}

	private static byte[] contentOf(final int versionIndex, final String name)
	{
		return ("content of " + name + " in version " + versionIndex)
			.getBytes(StandardCharsets.UTF_8);
	}

	private static byte[] fileWithHistory(final List<List<String>> attachmentNamesPerVersion,
		final Format format) throws IOException
	{
		KdbxDatabase database = new KdbxDatabase();
		KdbxEntry entry = database.newEntry();
		entry.setTitle("the entry");
		entry.setBinaryProperty(CURRENT_ATTACHMENT, contentOf(-1, CURRENT_ATTACHMENT));
		List<KdbxEntry> versions = new ArrayList<>();
		for (int index = 0; index < attachmentNamesPerVersion.size(); index++)
		{
			KdbxEntry version = database.newEntry();
			version.setTitle("version " + index);
			for (String name : attachmentNamesPerVersion.get(index))
			{
				version.setBinaryProperty(name, contentOf(index, name));
			}
			versions.add(version);
		}
		KdbxHistory history = new KdbxHistory();
		history.setEntry(versions);
		KeePassLibraryFields.setHistory(entry, history);
		database.getRootGroup().addEntry(entry);
		return write(database, format);
	}

	private static final byte[] PASSWORD = TestPasswords.throwaway()
		.getBytes(StandardCharsets.UTF_8);

	private static byte[] write(final KdbxDatabase database, final Format format) throws IOException
	{
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		database.write(new KdbxStreamFormat(format.header.get()), new KdbxCredentials(PASSWORD),
			file);
		byte[] bytes = file.toByteArray();
		assertEquals(format.majorVersion, (bytes[10] & 0xFF) | ((bytes[11] & 0xFF) << 8),
			"major version in bytes 10 and 11 of the written file");
		return bytes;
	}

	private static KdbxEntry readBack(final byte[] file) throws IOException
	{
		return (KdbxEntry)KdbxDatabase
			.read(new KdbxCredentials(PASSWORD), new ByteArrayInputStream(file)).getRootGroup()
			.getEntries().get(0);
	}
}
