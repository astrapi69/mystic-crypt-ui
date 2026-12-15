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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.linguafranca.pwdb.Entry;
import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.EntryIcons;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

public class KeePassEntryConverterTest
{

	/** The folder icon, index 48 of the KeePass set */
	private static final int CHOSEN_ICON = 48;

	@Test
	public void testToEntryModelBean() throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		KdbxEntry entry = database.newEntry();
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_TITLE, "My Title");
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_USER_NAME, "my-user");
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_PASSWORD, "s3cr3t");
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_URL, "https://example.com");
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_NOTES, "some notes");
		entry.setProperty("custom-field", "custom-value");
		entry.setBinaryProperty("attachment.txt", "hello".getBytes());
		entry.setIcon(database.newIcon(7));
		Instant expiry = Instant.parse("2030-06-15T10:30:00Z");
		entry.setExpires(true);
		entry.setExpiryTime(expiry);

		MysticCryptEntryModelBean bean = KeePassEntryConverter.toEntryModelBean(entry);

		assertArrayEquals("My Title".toCharArray(), bean.getTitle());
		assertArrayEquals("my-user".toCharArray(), bean.getUserName());
		assertArrayEquals("s3cr3t".toCharArray(), bean.getPassword());
		assertArrayEquals("https://example.com".toCharArray(), bean.getUrl());
		assertArrayEquals("some notes".toCharArray(), bean.getNotes());
		assertEquals("custom-value", bean.getProperty("custom-field"));
		assertTrue(bean.getResources().stream()
			.anyMatch(resource -> "attachment.txt".equals(resource.getName())
				&& "hello".equals(new String(resource.getContent()))));

		// fields that must round-trip losslessly
		assertEquals(entry.getUuid(), bean.getId());
		assertEquals(Integer.valueOf(7), bean.getKeePassIconIndex());
		assertTrue(bean.isExpirable());
		assertEquals(expiry, bean.getPreciseExpiryTime().toInstant());
		assertEquals(expiry.atZone(ZoneOffset.UTC).toLocalDate(), bean.getExpires());
		assertNotNull(bean.getCreationTime());
		assertNotNull(bean.getLastAccessTime());
		assertNotNull(bean.getLastModificationTime());
	}

	/**
	 * Notes, URL and user name that a file does not set come into the vault as null, the way the
	 * Simple reader delivered them and every existing vault carries them. Jackson reads an unset
	 * standard field as an empty string - measured on a file written the way the 8.5 export writes,
	 * where Simple read {@code Notes=null, URL=null, UserName=null} and Jackson {@code ""} - which
	 * would turn into an empty character array here (#384, decided by the maintainer)
	 */
	@Test
	public void testUnsetNotesUrlAndUserNameAreImportedAsNull() throws Exception
	{
		KdbxDatabase written = new KdbxDatabase();
		KdbxEntry entry = written.newEntry();
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_TITLE, "the bank");
		entry.setProperty(Entry.STANDARD_PROPERTY_NAME_PASSWORD, "the password");
		written.getRootGroup().addEntry(entry);
		KdbxCredentials credentials = new KdbxCredentials(
			"unset-fields".getBytes(StandardCharsets.UTF_8));
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		written.write(credentials, file);

		KdbxEntry read = (KdbxEntry)KdbxDatabase
			.read(credentials, new ByteArrayInputStream(file.toByteArray())).getRootGroup()
			.getEntries().get(0);
		MysticCryptEntryModelBean bean = KeePassEntryConverter.toEntryModelBean(read);

		assertNull(bean.getNotes(), "unset notes");
		assertNull(bean.getUrl(), "unset URL");
		assertNull(bean.getUserName(), "unset user name");
		assertArrayEquals("the bank".toCharArray(), bean.getTitle(), "a set field still arrives");
		assertArrayEquals("the password".toCharArray(), bean.getPassword());
	}

	@Test
	public void testToEntryModelBeanNotExpirable() throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		KdbxEntry entry = database.newEntry();
		entry.setExpires(false);

		MysticCryptEntryModelBean bean = KeePassEntryConverter.toEntryModelBean(entry);

		assertFalse(bean.isExpirable());
		assertNull(bean.getPreciseExpiryTime());
		assertNull(bean.getExpires());
	}

	@Test
	public void testToJacksonEntryRoundTrip() throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		Instant preciseExpiry = Instant.parse("2030-06-15T10:30:00Z");
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder()
			.title("My Title".toCharArray()).userName("my-user".toCharArray())
			.password("s3cr3t".toCharArray()).url("https://example.com".toCharArray())
			.notes("some notes".toCharArray()).expirable(true)
			.preciseExpiryTime(preciseExpiry.atOffset(ZoneOffset.UTC)).keePassIconIndex(9).build();
		bean.setProperty("custom-field", "custom-value");

		KdbxEntry entry = KeePassEntryConverter.toJacksonEntry(database, bean);

		assertEquals("My Title", entry.getProperty(Entry.STANDARD_PROPERTY_NAME_TITLE));
		assertEquals("my-user", entry.getProperty(Entry.STANDARD_PROPERTY_NAME_USER_NAME));
		assertEquals("s3cr3t", entry.getProperty(Entry.STANDARD_PROPERTY_NAME_PASSWORD));
		assertEquals("https://example.com", entry.getProperty(Entry.STANDARD_PROPERTY_NAME_URL));
		assertEquals("some notes", entry.getProperty(Entry.STANDARD_PROPERTY_NAME_NOTES));
		assertEquals("custom-value", entry.getProperty("custom-field"));
		assertTrue(entry.getExpires());
		assertEquals(preciseExpiry, entry.getExpiryTime());
		assertEquals(9, entry.getIcon().getIndex());
	}

	@Test
	public void testToJacksonEntryNotExpirableStillSetsANonNullExpiryTime() throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder()
			.title("My Title".toCharArray()).build();

		KdbxEntry entry = KeePassEntryConverter.toJacksonEntry(database, bean);

		assertFalse(entry.getExpires());
		// KeePass writes an expiry time for every entry, expirable or not. The converter does not
		// call setExpiryTime, which throws on null; it writes the entry's Times through
		// KeePassLibraryFields, and Times(Instant) starts the expiry time at that instant (#384)
		assertNotNull(entry.getExpiryTime());
	}


	/**
	 * The three ways an entry can state when it expires: a precise timestamp, a day-precision date
	 * that gets widened to the start of that day, and nothing at all - for which the converter
	 * still has to produce a non-null time, because KeePass demands one even for entries that never
	 * expire.
	 */
	static Stream<org.junit.jupiter.params.provider.Arguments> expiryCases()
	{
		Instant precise = Instant.parse("2030-06-15T10:30:00Z");
		return Stream.of(
			org.junit.jupiter.params.provider.Arguments.of("precise timestamp",
				(Consumer<MysticCryptEntryModelBean>)bean -> bean
					.setPreciseExpiryTime(precise.atOffset(ZoneOffset.UTC)),
				precise),
			org.junit.jupiter.params.provider.Arguments.of("day precision date",
				(Consumer<MysticCryptEntryModelBean>)bean -> bean
					.setExpires(LocalDate.parse("2031-01-20")),
				Instant.parse("2031-01-20T00:00:00Z")),
			org.junit.jupiter.params.provider.Arguments.of("nothing set",
				(Consumer<MysticCryptEntryModelBean>)bean -> {
				}, null));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("expiryCases")
	public void testToJacksonEntryAlwaysSetsAnExpiryTime(String description,
		Consumer<MysticCryptEntryModelBean> prepare, Instant expected) throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder()
			.title("Expiry".toCharArray()).build();
		prepare.accept(bean);

		KdbxEntry entry = KeePassEntryConverter.toJacksonEntry(database, bean);

		assertNotNull(entry.getExpiryTime(),
			"KeePass needs an expiry time even when none was given (" + description + ")");
		if (expected != null)
		{
			assertEquals(expected, entry.getExpiryTime(),
				"the expiry time must come from the " + description);
		}
	}

	@Test
	public void testToJacksonEntryCarriesAttachmentsOver() throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		byte[] content = "attached bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8);
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder()
			.title("With attachment".toCharArray())
			.resources(List.of(FileContentInfo.builder().name("note.txt").content(content).build()))
			.build();

		KdbxEntry entry = KeePassEntryConverter.toJacksonEntry(database, bean);

		assertArrayEquals(content, entry.getBinaryProperty("note.txt"),
			"an attachment must be written as a binary property");
	}

	/**
	 * An entry made by hand and given one of the shipped icons in the entry editor, written to a
	 * KeePass file and read back (#1010). The export writes an icon only from the entry's KeePass
	 * index, so what this reads back is the icon the file carries: the one chosen, since a choice
	 * sets the index for every entry (decided by the maintainer on 2026-12-15)
	 */
	@Test
	public void testAnIconChosenForAHandMadeEntryReachesTheFile() throws Exception
	{
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder()
			.title("made by hand".toCharArray()).build();
		EntryIcons.choose(bean, KeePassIcons.pathOf(CHOSEN_ICON));

		MysticCryptEntryModelBean readBack = writtenAndReadBack(bean);

		assertEquals(Integer.valueOf(CHOSEN_ICON), readBack.getKeePassIconIndex(),
			"the chosen icon reaches the file");
	}

	private static MysticCryptEntryModelBean writtenAndReadBack(
		final MysticCryptEntryModelBean bean) throws Exception
	{
		KdbxDatabase written = new KdbxDatabase();
		written.getRootGroup().addEntry(KeePassEntryConverter.toJacksonEntry(written, bean));
		KdbxCredentials credentials = new KdbxCredentials(
			TestPasswords.throwaway().getBytes(StandardCharsets.UTF_8));
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		written.write(credentials, file);
		KdbxEntry read = (KdbxEntry)KdbxDatabase
			.read(credentials, new ByteArrayInputStream(file.toByteArray())).getRootGroup()
			.getEntries().get(0);
		return KeePassEntryConverter.toEntryModelBean(read);
	}

}
