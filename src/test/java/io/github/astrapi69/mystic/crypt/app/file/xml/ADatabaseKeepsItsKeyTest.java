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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.PrivateKey;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.api.key.KeyFileFormat;
import io.github.astrapi69.crypt.api.key.KeyFormat;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.lock.KeyFileVerifier;
import io.github.astrapi69.mystic.crypt.lock.UnlockCheck;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * A database with a key file belongs to one key from the moment it is created or opened: the lock
 * recognises that key at the unlock, and no save writes the database for another one.
 * <p>
 * A new database was used without its key being kept, so the lock had nothing to recognise the key
 * file by, and the right one was refused at every unlock. And a database with a password and a key
 * file was saved with whatever key lay at the path of its key file, so the key file that opened it
 * did not open it any more.
 */
class ADatabaseKeepsItsKeyTest
{

	@TempDir
	File directory;

	private final char[] passwordOfTheVault = TestPasswords.throwawayChars();

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@ParameterizedTest(name = "{0}: a new database keeps the key of the chosen key file")
	@CsvSource({ "the key file alone, false", "a password and a key file, true" })
	void aNewDatabase_keepsItsKey(final String protection, final boolean withThePassword)
		throws Exception
	{
		PrivateKey key = newKey();
		File keyFile = pem("chosen.pem", key);
		MasterPwFileModelBean credentials = credentials(vault(), keyFile, withThePassword);

		ApplicationXmlFileFactory.newApplicationFile(credentials);

		assertNotNull(credentials.getPrivateKeyInfo(), "the lock makes its verifier from this key");
		assertArrayEquals(key.getEncoded(), credentials.getPrivateKeyInfo().getEncoded());
	}

	@ParameterizedTest(name = "{0}: a new database is unlocked by its key file and by no other")
	@CsvSource({ "the key file alone, false", "a password and a key file, true" })
	void aNewDatabase_isUnlockedByItsKeyFile(final String protection, final boolean withThePassword)
		throws Exception
	{
		File keyFile = pem("chosen.pem", newKey());
		File anotherKeyFile = pem("another.pem", newKey());
		MasterPwFileModelBean credentials = credentials(vault(), keyFile, withThePassword);
		ApplicationXmlFileFactory.newApplicationFile(credentials);

		credentials.setKeyFileLockVerifier(credentials.getPrivateKeyInfo() == null
			? null
			: KeyFileVerifier.of(credentials.getPrivateKeyInfo().getEncoded()));

		assertEquals(UnlockCheck.Answer.UNLOCKS,
			UnlockCheck.check(credentials, passwordOfTheVault.clone(), keyFile).answer());
		assertEquals(UnlockCheck.Answer.REFUSED,
			UnlockCheck.check(credentials, passwordOfTheVault.clone(), anotherKeyFile).answer());
	}

	@ParameterizedTest(name = "{0}: a creation that failed keeps no key, and the next one takes the key that lies there then")
	@CsvSource({ "the key file alone, false", "a password and a key file, true" })
	void aFailedCreation_keepsNoKey(final String protection, final boolean withThePassword)
		throws Exception
	{
		File keyFile = pem("chosen.pem", newKey());
		File notADirectory = new File(directory, "not-a-directory");
		Files.writeString(notADirectory.toPath(), "a file, so nothing can be created beneath it");
		MasterPwFileModelBean credentials = credentials(new File(notADirectory, "new.mcrdb"),
			keyFile, withThePassword);
		assertThrows(RuntimeException.class,
			() -> ApplicationXmlFileFactory.newApplicationFile(credentials));
		assertNull(credentials.getPrivateKeyInfo(), "no database was written for this key");

		PrivateKey keyThatLiesThereNow = newKey();
		pem("chosen.pem", keyThatLiesThereNow);
		credentials.setApplicationFileInfo(FileInfo.toFileInfo(vault()));
		ApplicationXmlFileFactory.newApplicationFile(credentials);

		assertNotNull(credentials.getPrivateKeyInfo(), "the database written now keeps its key");
		assertArrayEquals(keyThatLiesThereNow.getEncoded(),
			credentials.getPrivateKeyInfo().getEncoded());
		assertNotNull(
			ApplicationXmlFileReader.read(credentials(vault(), keyFile, withThePassword)));
	}

	@Test
	@DisplayName("a password and a key file: with another key at the path of the key file nothing is saved, and the reason names the file")
	void anotherKeyAtThePathOfTheKeyFile_isRefused() throws Exception
	{
		PrivateKey keyOfTheVault = newKey();
		File keyFile = pem("database.pem", keyOfTheVault);
		ApplicationModelBean opened = openedWithAChange(keyFile, true);
		byte[] before = Files.readAllBytes(vault().toPath());
		pem("database.pem", newKey());

		RuntimeException refusal = assertThrows(RuntimeException.class,
			() -> ApplicationXmlFileStoreWorker.storeApplicationFile(opened));

		assertTrue(refusal.getMessage().contains(keyFile.getAbsolutePath()), refusal::getMessage);
		assertArrayEquals(before, Files.readAllBytes(vault().toPath()), "the file is as it was");
		assertTrue(opened.isDirty(), "the change is still unsaved");

		pem("database.pem", keyOfTheVault);
		ApplicationXmlFileStoreWorker.storeApplicationFile(opened);
		assertEquals(List.of("changed"), titlesOpenedWith(keyFile, true));
	}

	@Test
	@DisplayName("a password and a key file: a new database is not saved with another key either")
	void aNewDatabase_isNotSavedWithAnotherKey() throws Exception
	{
		File keyFile = pem("database.pem", newKey());
		MasterPwFileModelBean credentials = credentials(vault(), keyFile, true);
		ApplicationXmlFileFactory.newApplicationFile(credentials);
		ApplicationModelBean created = SampleVaults.aVaultWith(entry -> {
		});
		created.setMasterPwFileModelBean(credentials);
		pem("database.pem", newKey());

		assertThrows(RuntimeException.class,
			() -> ApplicationXmlFileStoreWorker.storeApplicationFile(created));
	}

	@ParameterizedTest(name = "a password and a key file: the same key written as {0} saves the database")
	@CsvSource({ "PKCS_1", "PKCS_8" })
	void theSameKeyInAnotherFormat_savesTheDatabase(final KeyFormat format) throws Exception
	{
		PrivateKey key = newKey();
		File keyFile = pem("database.pem", key);
		ApplicationModelBean opened = openedWithAChange(keyFile, true);
		try (OutputStream out = new FileOutputStream(keyFile))
		{
			PrivateKeyWriter.write(key, out, KeyFileFormat.PEM, format);
		}

		ApplicationXmlFileStoreWorker.storeApplicationFile(opened);

		assertEquals(List.of("changed"), titlesOpenedWith(keyFile, true));
	}

	@Test
	@DisplayName("the key file alone: a save takes the key that opened the database, whatever lies at the path by then")
	void theKeyFileAlone_savesWithTheKeyThatOpenedIt() throws Exception
	{
		PrivateKey keyOfTheVault = newKey();
		File keyFile = pem("database.pem", keyOfTheVault);
		ApplicationModelBean opened = openedWithAChange(keyFile, false);
		pem("database.pem", newKey());

		ApplicationXmlFileStoreWorker.storeApplicationFile(opened);

		pem("database.pem", keyOfTheVault);
		assertEquals(List.of("changed"), titlesOpenedWith(keyFile, false));
	}

	/** A database on the disk, opened with its key file, with a change that is not saved yet */
	private ApplicationModelBean openedWithAChange(final File keyFile,
		final boolean withThePassword)
	{
		ApplicationModelBean model = SampleVaults.aVaultWith(entry -> {
		});
		model.setMasterPwFileModelBean(credentials(vault(), keyFile, withThePassword));
		ApplicationXmlFileStoreWorker.storeApplicationFile(model);
		ApplicationModelBean opened = ApplicationXmlFileReader
			.read(credentials(vault(), keyFile, withThePassword));
		SampleVaults.entriesOf(opened, "mykeys").getFirst().setTitle("changed".toCharArray());
		opened.setDirty(true);
		return opened;
	}

	private List<String> titlesOpenedWith(final File keyFile, final boolean withThePassword)
	{
		return SampleVaults.entriesOf(
			ApplicationXmlFileReader.read(credentials(vault(), keyFile, withThePassword)), "mykeys")
			.stream().map(entry -> new String(entry.getTitle())).toList();
	}

	private File vault()
	{
		return new File(directory, "vault.mcrdb");
	}

	/** What the dialogs hand over once a key file is chosen: its path, and no key yet */
	private MasterPwFileModelBean credentials(final File vault, final File keyFile,
		final boolean withThePassword)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
			.selectedApplicationFilePath(vault.getAbsolutePath())
			.keyFileInfo(FileInfo.toFileInfo(keyFile))
			.selectedKeyFilePath(keyFile.getAbsolutePath())
			.masterPw(withThePassword ? passwordOfTheVault.clone() : null)
			.withMasterPw(withThePassword).withKeyFile(true).minPasswordLength(6).build();
	}

	private static PrivateKey newKey() throws Exception
	{
		return KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048).getPrivate();
	}

	private File pem(final String name, final PrivateKey key) throws Exception
	{
		File keyFile = new File(directory, name);
		PrivateKeyWriter.writeInPemFormat(key, keyFile);
		return keyFile;
	}
}
