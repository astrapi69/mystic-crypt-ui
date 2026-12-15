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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.linguafranca.pwdb.Entry;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * What a KeePass export does with a custom property or an attachment that has the name of another
 * field of the entry (astrapi69/mystic-crypt-ui#865). Today's behaviour, pinned before the fix: the
 * library keeps one value per name, so the standard property is replaced and of two fields of one
 * name only one survives
 */
class KeePassExportFieldCollisionsTest
{

	private static MysticCryptEntryModelBean anEntry(final char[] password,
		final List<KeyValuePair<String, String>> properties, final List<FileContentInfo> resources)
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder()
			.title("the bank".toCharArray()).password(password).build();
		entry.setProperties(new ArrayList<>(properties));
		entry.setResources(new ArrayList<>(resources));
		return entry;
	}

	private static FileContentInfo anAttachment(final String name, final String content)
	{
		return FileContentInfo.builder().name(name).content(content.getBytes()).build();
	}

	@Test
	@DisplayName("Today a custom property named Password replaces the entry's password in the export")
	void aCustomPropertyNamedPassword_replacesThePasswordInTheExport()
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(),
			List.of(new KeyValuePair<>("Password", "other value")), List.of());

		KdbxEntry exported = KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry);

		assertEquals("other value", exported.getProperty(Entry.STANDARD_PROPERTY_NAME_PASSWORD));
	}

	@Test
	@DisplayName("Today of two custom properties of one name only one survives the export")
	void twoCustomPropertiesOfOneName_oneSurvivesTheExport()
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(),
			List.of(new KeyValuePair<>("pin", "1111"), new KeyValuePair<>("pin", "2222")),
			List.of());

		KdbxEntry exported = KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry);

		assertEquals(1, exported.getPropertyNames().stream().filter("pin"::equals).count());
	}

	@Test
	@DisplayName("Today of two attachments of one name only one survives the export")
	void twoAttachmentsOfOneName_oneSurvivesTheExport()
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(), List.of(),
			List.of(anAttachment("codes.txt", "first"), anAttachment("codes.txt", "second")));

		KdbxEntry exported = KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry);

		assertEquals(1, exported.getBinaryPropertyNames().size());
	}

	@Test
	@DisplayName("Names that differ only in case are different fields in the library and export as two")
	void namesThatDifferInCase_exportAsTwoFields()
	{
		char[] password = TestPasswords.throwawayChars();
		MysticCryptEntryModelBean entry = anEntry(password,
			List.of(new KeyValuePair<>("password", "lower"), new KeyValuePair<>("pin", "1111")),
			List.of(anAttachment("a.txt", "one"), anAttachment("A.txt", "two")));

		KdbxEntry exported = KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry);

		assertArrayEquals(password,
			exported.getProperty(Entry.STANDARD_PROPERTY_NAME_PASSWORD).toCharArray());
		assertEquals("lower", exported.getProperty("password"));
		assertEquals("1111", exported.getProperty("pin"));
		assertEquals(2, exported.getBinaryPropertyNames().size());
	}
}
