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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;
import org.linguafranca.pwdb.kdbx.jackson.KdbxHistory;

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

	static Stream<Arguments> historyShapes()
	{
		return Stream.of(Arguments.of("one version with one attachment", List.of(List.of("a.txt"))),
			Arguments.of("one version with two attachments", List.of(List.of("a.txt", "b.bin"))),
			Arguments.of("one version without an attachment", List.of(List.<String> of())),
			Arguments.of("three versions, with, without and with two attachments",
				List.of(List.of("a.txt"), List.<String> of(), List.of("a.txt", "b.bin"))));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("historyShapes")
	@DisplayName("pins today: a history version with an attachment cannot be converted")
	void conversion_keepsTheAttachmentsOfEveryHistoryVersion(final String shape,
		final List<List<String>> attachmentNamesPerVersion) throws IOException
	{
		KdbxEntry read = readBack(fileWithHistory(attachmentNamesPerVersion));

		if (hasHistoryAttachment(attachmentNamesPerVersion))
		{
			assertThrows(NullPointerException.class,
				() -> KeePassEntryConverter.toEntryModelBean(read),
				"today a history version with an attachment has no database to read it from");
			return;
		}
		assertHistoryCarries(KeePassEntryConverter.toEntryModelBean(read),
			attachmentNamesPerVersion);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("historyShapes")
	@DisplayName("pins today: a history version with an attachment stops the import before an export")
	void roundTrip_returnsTheSameBytesForEveryHistoryVersion(final String shape,
		final List<List<String>> attachmentNamesPerVersion) throws IOException
	{
		KdbxEntry read = readBack(fileWithHistory(attachmentNamesPerVersion));
		if (hasHistoryAttachment(attachmentNamesPerVersion))
		{
			assertThrows(NullPointerException.class,
				() -> KeePassEntryConverter.toEntryModelBean(read),
				"the import already stops, so there is nothing to export");
			return;
		}
		MysticCryptEntryModelBean imported = KeePassEntryConverter.toEntryModelBean(read);
		KdbxDatabase exported = new KdbxDatabase();
		exported.getRootGroup().addEntry(KeePassEntryConverter.toJacksonEntry(exported, imported));

		MysticCryptEntryModelBean again = KeePassEntryConverter
			.toEntryModelBean(readBack(write(exported)));

		assertHistoryCarries(again, attachmentNamesPerVersion);
	}

	private static boolean hasHistoryAttachment(final List<List<String>> attachmentNamesPerVersion)
	{
		return attachmentNamesPerVersion.stream().anyMatch(names -> !names.isEmpty());
	}

	private static void assertHistoryCarries(final MysticCryptEntryModelBean bean,
		final List<List<String>> attachmentNamesPerVersion)
	{
		assertEquals(Map.of(CURRENT_ATTACHMENT, contentOf(-1, CURRENT_ATTACHMENT)),
			resourcesOf(bean), "the entry's own attachment");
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

	private static byte[] fileWithHistory(final List<List<String>> attachmentNamesPerVersion)
		throws IOException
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
		return write(database);
	}

	private static final byte[] PASSWORD = TestPasswords.throwaway()
		.getBytes(StandardCharsets.UTF_8);

	private static byte[] write(final KdbxDatabase database) throws IOException
	{
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		database.write(new KdbxCredentials(PASSWORD), file);
		return file.toByteArray();
	}

	private static KdbxEntry readBack(final byte[] file) throws IOException
	{
		return (KdbxEntry)KdbxDatabase
			.read(new KdbxCredentials(PASSWORD), new ByteArrayInputStream(file)).getRootGroup()
			.getEntries().get(0);
	}
}
