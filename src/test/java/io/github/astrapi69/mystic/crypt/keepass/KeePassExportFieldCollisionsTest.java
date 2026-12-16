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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.linguafranca.pwdb.Entry;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * A KeePass export does not let a custom property or an attachment overwrite another field of the
 * entry: the library keeps one value per name, so a custom property named {@code Password} replaced
 * the entry's real password in the file, and of two properties or attachments with one name only
 * the last survived. The export refuses such an entry (astrapi69/mystic-crypt-ui#865)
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

	@ParameterizedTest(name = "a custom property named \"{0}\" refuses the export")
	@ValueSource(strings = { "Title", "UserName", "Password", "URL", "Notes", "" })
	@DisplayName("A custom property that has the name of a standard field or none refuses the export")
	void aCustomPropertyWithAStandardNameOrNone_refusesTheExport(final String name)
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(),
			List.of(new KeyValuePair<>(name, "other value")), List.of());

		EntryFieldNameCollisionException refusal = assertThrows(
			EntryFieldNameCollisionException.class,
			() -> KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry));
		assertEquals(EntryFieldNameCollisionException.Kind.PROPERTY, refusal.getKind());
		assertEquals(name, refusal.getFieldName());
	}

	@Test
	@DisplayName("Two custom properties of one name refuse the export")
	void twoCustomPropertiesOfOneName_refuseTheExport()
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(),
			List.of(new KeyValuePair<>("pin", "1111"), new KeyValuePair<>("pin", "2222")),
			List.of());

		assertThrows(EntryFieldNameCollisionException.class,
			() -> KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry));
	}

	@Test
	@DisplayName("Two attachments of one name refuse the export")
	void twoAttachmentsOfOneName_refuseTheExport()
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(), List.of(),
			List.of(anAttachment("codes.txt", "first"), anAttachment("codes.txt", "second")));

		assertThrows(EntryFieldNameCollisionException.class,
			() -> KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry));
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

	@Test
	@DisplayName("The refusal names the entry by its title and path and the field by its name, and holds no value")
	void theRefusal_namesTheEntryAndTheField_butNoValue()
	{
		char[] password = TestPasswords.throwawayChars();
		MysticCryptEntryModelBean entry = anEntry(password,
			List.of(new KeyValuePair<>("Password", "typed-secret-value")), List.of());
		entry.setProperty("path", "Bank/Private");

		EntryFieldNameCollisionException refusal = assertThrows(
			EntryFieldNameCollisionException.class,
			() -> KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry));
		String shown = KeePassExportRefusal.messageFor(refusal);

		assertTrue(shown.contains("\"the bank\""), shown);
		assertTrue(shown.contains("Bank/Private"), shown);
		assertTrue(shown.contains("\"Password\""), shown);
		assertFalse(shown.contains("typed-secret-value"));
		assertFalse(shown.contains(new String(password)));
		assertFalse(String.valueOf(refusal.getMessage()).contains("typed-secret-value"));
	}

	@Test
	@DisplayName("The refusal for an attachment names the attachment")
	void theRefusalForAnAttachment_namesIt()
	{
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(), List.of(),
			List.of(anAttachment("codes.txt", "first"), anAttachment("codes.txt", "second")));

		EntryFieldNameCollisionException refusal = assertThrows(
			EntryFieldNameCollisionException.class,
			() -> KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry));

		assertEquals(EntryFieldNameCollisionException.Kind.ATTACHMENT, refusal.getKind());
		assertTrue(KeePassExportRefusal.messageFor(refusal).contains("codes.txt"));
	}

	@Test
	@DisplayName("A version in the history of the entry is checked too")
	void aVersionInTheHistory_isCheckedToo()
	{
		MysticCryptEntryModelBean version = anEntry(TestPasswords.throwawayChars(),
			List.of(new KeyValuePair<>("Title", "x")), List.of());
		MysticCryptEntryModelBean entry = anEntry(TestPasswords.throwawayChars(), List.of(),
			List.of());
		entry.setHistory(List.of(version));

		assertThrows(EntryFieldNameCollisionException.class,
			() -> KeePassEntryConverter.toJacksonEntry(new KdbxDatabase(), entry));
	}
}
