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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Security;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * The date the user sets on an imported entry is the date the export writes.
 * <p>
 * An imported KeePass expiry is held twice: as the exact instant ({@code preciseExpiryTime}) and as
 * the day the entry editor shows ({@code expires}). The editor writes only the day, so the instant
 * kept the old date and the export wrote it: a date the user changed came back from KeePass as it
 * was. The path here is the real one: a KeePass file with an expiry is written and read, imported,
 * its day changed as the edit dialog does, exported, written to a KeePass file and read again.
 */
class AnExpiryEditedAfterAnImportIsExportedTest
{

	private static final Instant IMPORTED_EXPIRY = Instant.parse("2030-06-15T10:30:00Z");

	private static final LocalDate EDITED_DAY = LocalDate.parse("2031-01-20");

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@Test
	@DisplayName("a day the user changed after the import is the day the export writes")
	void aChangedDay_isWhatTheExportWrites(@TempDir File directory) throws IOException
	{
		MysticCryptEntryModelBean imported = importedEntry(directory);
		imported.setExpires(EDITED_DAY);

		Instant exported = exportedAndReadBack(directory, imported);

		// PIN of the behaviour before the fix: the instant of the import wins over the new day
		assertEquals(IMPORTED_EXPIRY, exported,
			"today the export writes the imported instant, whatever day the user set");
	}

	@Test
	@DisplayName("an expiry the user did not change keeps its time of day")
	void anUnchangedDay_keepsTheTimeOfDay(@TempDir File directory) throws IOException
	{
		MysticCryptEntryModelBean imported = importedEntry(directory);

		Instant exported = exportedAndReadBack(directory, imported);

		assertEquals(IMPORTED_EXPIRY, exported,
			"an entry whose day is still the imported one is written with its exact instant");
		assertEquals(IMPORTED_EXPIRY.atZone(ZoneOffset.UTC).toLocalDate(), imported.getExpires(),
			"the precondition: the day shown is the day of the imported instant");
	}

	private static MysticCryptEntryModelBean importedEntry(final File directory) throws IOException
	{
		File keePassFile = new File(directory, "source.kdbx");
		byte[] password = TestPasswords.throwaway().getBytes(StandardCharsets.UTF_8);
		KdbxDatabase source = new KdbxDatabase();
		KdbxEntry sourceEntry = (KdbxEntry)source.newEntry("expires-" + System.nanoTime());
		sourceEntry.setExpires(true);
		sourceEntry.setExpiryTime(IMPORTED_EXPIRY);
		source.getRootGroup().addEntry(sourceEntry);
		try (OutputStream out = Files.newOutputStream(keePassFile.toPath()))
		{
			source.write(new KdbxCredentials(password), out);
		}
		try (InputStream in = Files.newInputStream(keePassFile.toPath()))
		{
			KdbxDatabase reread = KdbxDatabase.read(new KdbxCredentials(password), in);
			return KeePassEntryConverter
				.toEntryModelBean((KdbxEntry)reread.getRootGroup().getEntries().get(0));
		}
	}

	private static Instant exportedAndReadBack(final File directory,
		final MysticCryptEntryModelBean entry) throws IOException
	{
		File exportFile = new File(directory, "export.kdbx");
		byte[] password = TestPasswords.throwaway().getBytes(StandardCharsets.UTF_8);
		KdbxDatabase target = new KdbxDatabase();
		target.getRootGroup().addEntry(KeePassEntryConverter.toJacksonEntry(target, entry));
		try (OutputStream out = Files.newOutputStream(exportFile.toPath()))
		{
			target.write(new KdbxCredentials(password), out);
		}
		try (InputStream in = Files.newInputStream(exportFile.toPath()))
		{
			KdbxDatabase reread = KdbxDatabase.read(new KdbxCredentials(password), in);
			return ((KdbxEntry)reread.getRootGroup().getEntries().get(0)).getExpiryTime();
		}
	}
}
