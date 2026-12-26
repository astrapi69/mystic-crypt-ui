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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.Security;
import java.util.Arrays;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * A save that cannot finish must not take the previous database with it.
 * <p>
 * Writing straight through the database file empties it before the new content exists. Measured on
 * a file system with no room left: 40,000 bytes of database became 102,400 bytes of half a
 * database, and the previous content was gone. A full disk, a quota, a stick pulled out or a power
 * cut all land in that window.
 */
class VaultFileWriterTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	/**
	 * The ordinary case: the content arrives, and nothing is left lying around
	 */
	@Test
	@DisplayName("the content arrives and no half written file stays behind")
	void theContentArrives(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "arrives.mcrdb");
		byte[] content = "the database, encrypted".getBytes(StandardCharsets.UTF_8);

		VaultFileWriter.write(vault, content);

		assertArrayEquals(content, Files.readAllBytes(vault.toPath()));
		assertEquals(1, directory.list().length,
			"something was left next to the database: " + String.join(", ", directory.list()));
	}

	/**
	 * Writing over an existing database replaces it whole
	 */
	@Test
	@DisplayName("an existing database is replaced whole")
	void anExistingDatabaseIsReplaced(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "replaced.mcrdb");
		Files.write(vault.toPath(), "the old database".getBytes(StandardCharsets.UTF_8));
		byte[] fresh = "the new database, longer than the old one".getBytes(StandardCharsets.UTF_8);

		VaultFileWriter.write(vault, fresh);

		assertArrayEquals(fresh, Files.readAllBytes(vault.toPath()));
	}

	/**
	 * The reason this class exists: a write that cannot complete leaves the previous database as it
	 * was, rather than a torn file that is neither.
	 * <p>
	 * A full disk cannot be arranged from inside a test, so the write is made to fail in the other
	 * way it can: the path it writes to is occupied by a directory.
	 */
	@Test
	@DisplayName("a save that cannot be written leaves the previous database untouched")
	void aFailedSaveLeavesThePreviousDatabase(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "survives.mcrdb");
		byte[] previous = "the database that must survive".getBytes(StandardCharsets.UTF_8);
		Files.write(vault.toPath(), previous);
		// occupy the path the writer needs, so the write fails after the point where writing
		// straight through the database would already have emptied it
		File blocked = new File(directory,
			"survives.mcrdb" + VaultFileWriter.WORK_IN_PROGRESS_SUFFIX);
		assertTrue(blocked.mkdir());

		assertThrows(Exception.class, () -> VaultFileWriter.write(vault,
			"the database that never arrives".getBytes(StandardCharsets.UTF_8)));

		assertArrayEquals(previous, Files.readAllBytes(vault.toPath()),
			"the previous database was destroyed by a save that could not be written");
	}

	/**
	 * And the same through the real save, so the guarantee holds where it matters and not only in
	 * the helper
	 */
	@Test
	@DisplayName("a database saved through the application keeps its previous content on failure")
	void aFailedApplicationSaveKeepsTheDatabase(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "through-the-app.mcrdb");
		Files.createFile(vault.toPath());
		MasterPwFileModelBean credentials = credentialsFor(vault);
		ApplicationXmlFileFactory.newApplicationFileWithPassword(credentials);
		byte[] afterTheFirstSave = Files.readAllBytes(vault.toPath());
		assertTrue(afterTheFirstSave.length > 0);

		ApplicationModelBean opened = ApplicationXmlFileReader
			.readApplicationFileWithPassword(credentials);
		opened.setLastId(4242L);
		File blocked = new File(directory,
			vault.getName() + VaultFileWriter.WORK_IN_PROGRESS_SUFFIX);
		assertTrue(blocked.mkdir());

		assertThrows(Exception.class,
			() -> ApplicationXmlFileStoreWorker.saveToFileWithPassword(opened));

		assertArrayEquals(afterTheFirstSave, Files.readAllBytes(vault.toPath()),
			"the database was destroyed by a save that could not be written");
		assertFalse(PasswordVaultFormat.decrypt(vault, MASTER_PASSWORD).isEmpty(),
			"the database no longer opens after a failed save");
	}

	/**
	 * The previous database survives its replacement as the sibling backup (#847): when the new
	 * file turns out unreadable later, the previous state is still there
	 */
	@Test
	@DisplayName("a replaced database keeps its previous bytes as the sibling backup (#847)")
	void aReplacedDatabaseKeepsItsBackup(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "no-backup.mcrdb");
		byte[] previous = "the previous database".getBytes(StandardCharsets.UTF_8);
		Files.write(vault.toPath(), previous);
		byte[] fresh = "the new database".getBytes(StandardCharsets.UTF_8);

		VaultFileWriter.write(vault, fresh);

		assertArrayEquals(fresh, Files.readAllBytes(vault.toPath()));
		assertArrayEquals(previous,
			Files.readAllBytes(new File(directory, "no-backup.mcrdb.bak").toPath()),
			"the backup holds exactly the previous bytes (#847)");
		assertEquals(2, directory.list().length,
			"the database and its backup, nothing else: " + String.join(", ", directory.list()));
	}

	/**
	 * Creating a database makes its empty file first, so its first save has no previous state to
	 * keep. An empty backup would look like one to whoever finds it beside the database
	 */
	@Test
	@DisplayName("the first save of a new database keeps no backup")
	void aNewDatabaseKeepsNoBackup(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "new-database.mcrdb");
		MasterPwFileModelBean credentials = credentialsFor(vault);

		ApplicationXmlFileFactory.newApplicationFileWithPassword(credentials);

		assertTrue(vault.length() > 0, "the database is written");
		assertArrayEquals(new String[] { vault.getName() }, directory.list(),
			"the new database lies alone in its directory");
	}

	/**
	 * A database file that was emptied, by a full disk for instance, is no previous state either,
	 * and must not take the place of a backup that holds one
	 */
	@Test
	@DisplayName("an empty file does not replace the backup that is there")
	void anEmptyFileDoesNotReplaceTheBackup(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "emptied.mcrdb");
		assertTrue(vault.createNewFile());
		File backup = new File(directory, vault.getName() + VaultFileWriter.BACKUP_SUFFIX);
		byte[] kept = "the state before the last save".getBytes(StandardCharsets.UTF_8);
		Files.write(backup.toPath(), kept);

		VaultFileWriter.write(vault, "a new database".getBytes(StandardCharsets.UTF_8));

		assertArrayEquals(kept, Files.readAllBytes(backup.toPath()));
	}

	/**
	 * The first successful read removes the backup, since a read is the proof the new file is good,
	 * and a second copy of the encrypted data does not stay longer than needed (#847); a read
	 * without a backup has nothing to do and does not fail
	 */
	@Test
	@DisplayName("the first successful open removes the backup (#847)")
	void aSuccessfulOpenRemovesTheBackup(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "opened.mcrdb");
		MasterPwFileModelBean credentials = credentialsFor(vault);
		ApplicationXmlFileFactory.newApplicationFileWithPassword(credentials);
		File backup = new File(directory, "opened.mcrdb.bak");
		Files.write(backup.toPath(),
			"the previous database, kept as the backup".getBytes(StandardCharsets.UTF_8));

		assertNotNull(ApplicationXmlFileReader.read(credentials));

		assertFalse(backup.exists(), "the first successful read removes the backup (#847)");
		assertNotNull(ApplicationXmlFileReader.read(credentials),
			"a read without a backup has nothing to do and does not fail");
	}

	/**
	 * A failed open never reaches the point that removes the backup, so the backup stays as the way
	 * back (#847)
	 */
	@Test
	@DisplayName("a failed open leaves the backup as the way back (#847)")
	void aFailedOpenLeavesTheBackup(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "failed-open.mcrdb");
		MasterPwFileModelBean credentials = credentialsFor(vault);
		ApplicationXmlFileFactory.newApplicationFileWithPassword(credentials);
		File backup = new File(directory, "failed-open.mcrdb.bak");
		byte[] previous = "the previous database, kept as the backup"
			.getBytes(StandardCharsets.UTF_8);
		Files.write(backup.toPath(), previous);
		MasterPwFileModelBean wrong = MasterPwFileModelBean.builder()
			.applicationFileInfo(FileInfo.toFileInfo(vault))
			.selectedApplicationFilePath(vault.getAbsolutePath())
			.masterPw(("not-" + MASTER_PASSWORD).toCharArray()).withMasterPw(true)
			.withKeyFile(false).minPasswordLength(6).build();

		assertThrows(Exception.class, () -> ApplicationXmlFileReader.read(wrong));

		assertArrayEquals(previous, Files.readAllBytes(backup.toPath()),
			"a failed open must leave the backup as the way back (#847)");
	}

	/**
	 * TC-0022 of the test plan: a database that was saved and is then unreadable (here cut to half
	 * its length) fails to open, the backup still holds the state before that save, and that backup
	 * opens once it is put in the database's place. The vault is a real one, saved twice through
	 * the store worker, and every open goes through {@link ApplicationXmlFileReader#read}, the call
	 * the sign-in makes, since only that one removes a backup
	 */
	@Test
	@DisplayName("a truncated database fails to open, and its backup still opens with the previous state (#847)")
	void aTruncatedDatabaseFailsToOpenAndTheBackupStillOpensWithThePreviousState(
		@TempDir File directory) throws Exception
	{
		ApplicationModelBean model = SampleVaults
			.aVaultWith(entry -> entry.setTitle("state one".toCharArray()));
		File vault = SampleVaults.save(model, directory, MASTER_PASSWORD.toCharArray());
		File backup = new File(directory, vault.getName() + VaultFileWriter.BACKUP_SUFFIX);
		ApplicationModelBean opened = ApplicationXmlFileReader.read(credentialsFor(vault));
		SampleVaults.entriesOf(opened, "root").get(0).setTitle("state two".toCharArray());
		SampleVaults.save(opened, directory, MASTER_PASSWORD.toCharArray());
		byte[] backupBytes = Files.readAllBytes(backup.toPath());
		byte[] saved = Files.readAllBytes(vault.toPath());
		Files.write(vault.toPath(), Arrays.copyOf(saved, saved.length / 2));

		assertThrows(RuntimeException.class,
			() -> ApplicationXmlFileReader.read(credentialsFor(vault)),
			"a truncated database must not open");

		assertArrayEquals(backupBytes, Files.readAllBytes(backup.toPath()),
			"the failed open must leave the backup as the way back (#847)");
		Files.copy(backup.toPath(), vault.toPath(), StandardCopyOption.REPLACE_EXISTING);
		ApplicationModelBean fromBackup = ApplicationXmlFileReader.read(credentialsFor(vault));
		assertEquals("state one",
			new String(SampleVaults.entriesOf(fromBackup, "root").get(0).getTitle()),
			"the backup holds the state before the last save");
	}

	private static MasterPwFileModelBean credentialsFor(final File vault)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
			.selectedApplicationFilePath(vault.getAbsolutePath())
			.masterPw(MASTER_PASSWORD.toCharArray()).withMasterPw(true).withKeyFile(false)
			.minPasswordLength(6).build();
	}

	private static String permissionsOf(final File file) throws Exception
	{
		assumeTrue(file.toPath().getFileSystem().supportedFileAttributeViews().contains("posix"),
			"the file system knows no POSIX permissions");
		return PosixFilePermissions.toString(Files.getPosixFilePermissions(file.toPath()));
	}

	/**
	 * A new database through the way the application saves one, which first creates the empty file
	 */
	@Test
	@DisplayName("a new database is a file of its owner")
	void aNewDatabaseIsAFileOfItsOwner(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "new.mcrdb");

		ApplicationXmlFileFactory.newApplicationFileWithPassword(credentialsFor(vault));

		assertEquals("rw-------", permissionsOf(vault));
	}

	/**
	 * A save writes a new file and moves it onto the database; what its owner has set is still set
	 * afterwards, on the database and on the backup
	 */
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "rw-------", "rw-r-----", "rw-rw-r--", "r--------" })
	@DisplayName("a save leaves the permissions of the database as they are")
	void aSaveLeavesThePermissionsAsTheyAre(final String permissions, @TempDir File directory)
		throws Exception
	{
		File vault = new File(directory, "kept.mcrdb");
		Files.writeString(vault.toPath(), "the previous database");
		permissionsOf(vault);
		Files.setPosixFilePermissions(vault.toPath(), PosixFilePermissions.fromString(permissions));

		VaultFileWriter.write(vault, "the new database".getBytes(StandardCharsets.UTF_8));

		assertEquals("the new database", Files.readString(vault.toPath()));
		assertEquals(permissions, permissionsOf(vault));
		assertEquals(permissions,
			permissionsOf(new File(directory, "kept.mcrdb" + VaultFileWriter.BACKUP_SUFFIX)));
	}

	/**
	 * A file a broken off save has left behind is not written into: it is replaced
	 */
	@Test
	@DisplayName("a file an earlier save left behind gives nothing to the new database")
	void aLeftoverGivesNothingToTheNewDatabase(@TempDir File directory) throws Exception
	{
		File vault = new File(directory, "leftover.mcrdb");
		Path leftover = Files.writeString(
			directory.toPath().resolve("leftover.mcrdb" + VaultFileWriter.WORK_IN_PROGRESS_SUFFIX),
			"half of a database");
		permissionsOf(leftover.toFile());
		Files.setPosixFilePermissions(leftover, PosixFilePermissions.fromString("rw-rw-rw-"));

		VaultFileWriter.write(vault, "whole".getBytes(StandardCharsets.UTF_8));

		assertEquals("whole", Files.readString(vault.toPath()));
		assertEquals("rw-------", permissionsOf(vault));
	}
}
