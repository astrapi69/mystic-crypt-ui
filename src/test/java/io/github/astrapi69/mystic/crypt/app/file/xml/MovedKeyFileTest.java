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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * A key file that is not where it was when the database was last saved.
 * <p>
 * A database carries the path of its key file inside its encrypted xml, as it carries its own path
 * ({@link MovedDatabaseFileTest}). The key file that opened the database is the one the sign-in was
 * given, so that one has to encrypt the next save. Taken from the path in the file, the key is
 * either gone, and the changes cannot be saved, or it is another key that lies there by now, and
 * the key file that opened the database does not open it any more.
 */
class MovedKeyFileTest
{

	@TempDir
	File directory;

	private final char[] passwordOfTheVault = TestPasswords.throwawayChars();

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@ParameterizedTest(name = "{0}: opened with the key file at its new place, a change is saved and opens with it again")
	@CsvSource({ "the key file alone, false", "a password and a key file, true" })
	void aMovedKeyFile_savesTheDatabaseItOpened(final String protection,
		final boolean withThePassword) throws Exception
	{
		File keyFile = pem("key-before-the-move.pem");
		File vault = savedWith(keyFile, withThePassword);
		File movedKeyFile = new File(directory, "key-after-the-move.pem");
		Files.move(keyFile.toPath(), movedKeyFile.toPath());

		saveAChangeWith(movedKeyFile, vault, withThePassword);

		assertEquals(List.of("changed"), titlesOpenedWith(movedKeyFile, vault, withThePassword));
	}

	@ParameterizedTest(name = "{0}: another key lies at the old place, and the save takes the one that opened the database")
	@CsvSource({ "the key file alone, false", "a password and a key file, true" })
	void anotherKeyAtTheOldPlace_doesNotEncryptTheSave(final String protection,
		final boolean withThePassword) throws Exception
	{
		File keyFile = pem("the-place-in-the-database.pem");
		File vault = savedWith(keyFile, withThePassword);
		File movedKeyFile = new File(directory, "the-key-of-the-database.pem");
		Files.move(keyFile.toPath(), movedKeyFile.toPath());
		pem("the-place-in-the-database.pem");

		saveAChangeWith(movedKeyFile, vault, withThePassword);

		assertEquals(List.of("changed"), titlesOpenedWith(movedKeyFile, vault, withThePassword));
	}

	@ParameterizedTest(name = "{0}: the open database names the key file the sign-in was given")
	@CsvSource({ "the key file alone, false", "a password and a key file, true" })
	void theOpenDatabase_namesTheKeyFileThatOpenedIt(final String protection,
		final boolean withThePassword) throws Exception
	{
		File keyFile = pem("named-in-the-database.pem");
		File vault = savedWith(keyFile, withThePassword);
		File movedKeyFile = new File(directory, "chosen-at-the-sign-in.pem");
		Files.move(keyFile.toPath(), movedKeyFile.toPath());

		MasterPwFileModelBean signedInWith = ApplicationXmlFileReader
			.read(credentials(vault, movedKeyFile, withThePassword)).getMasterPwFileModelBean();

		assertEquals(movedKeyFile.getAbsolutePath(),
			signedInWith.getKeyFileInfo().toFile().getAbsolutePath());
		assertEquals(movedKeyFile.getAbsolutePath(), signedInWith.getSelectedKeyFilePath());
	}

	@Test
	@DisplayName("a database of the password alone takes over no key file, whatever the sign-in still names")
	void aDatabaseOfThePasswordAlone_takesOverNoKeyFile() throws Exception
	{
		File vault = new File(directory, "password-alone.mcrdb");
		ApplicationXmlFileFactory.newApplicationFileWithPassword(
			MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
				.selectedApplicationFilePath(vault.getAbsolutePath())
				.masterPw(passwordOfTheVault.clone()).withMasterPw(true).build());
		MasterPwFileModelBean credentials = credentials(vault, pem("left-over.pem"), true);
		credentials.setWithKeyFile(false);

		MasterPwFileModelBean signedInWith = ApplicationXmlFileReader.read(credentials)
			.getMasterPwFileModelBean();

		assertNull(signedInWith.getKeyFileInfo());
		assertNull(signedInWith.getSelectedKeyFilePath());
	}

	private File savedWith(final File keyFile, final boolean withThePassword)
	{
		File vault = new File(directory, "vault.mcrdb");
		ApplicationModelBean model = SampleVaults.aVaultWith(entry -> {
		});
		model.setMasterPwFileModelBean(credentials(vault, keyFile, withThePassword));
		ApplicationXmlFileStoreWorker.storeApplicationFile(model);
		return vault;
	}

	private void saveAChangeWith(final File keyFile, final File vault,
		final boolean withThePassword)
	{
		ApplicationModelBean opened = ApplicationXmlFileReader
			.read(credentials(vault, keyFile, withThePassword));
		SampleVaults.entriesOf(opened, "mykeys").getFirst().setTitle("changed".toCharArray());
		opened.setDirty(true);
		ApplicationXmlFileStoreWorker.storeApplicationFile(opened);
	}

	private List<String> titlesOpenedWith(final File keyFile, final File vault,
		final boolean withThePassword)
	{
		return SampleVaults
			.entriesOf(ApplicationXmlFileReader.read(credentials(vault, keyFile, withThePassword)),
				"mykeys")
			.stream().map(entry -> new String(entry.getTitle())).toList();
	}

	/** What the sign-in dialog hands to the reader for these files */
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

	/** A new RSA key in a file of the given name */
	private File pem(final String name) throws Exception
	{
		KeyPair key = KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048);
		File keyFile = new File(directory, name);
		PrivateKeyWriter.writeInPemFormat(key.getPrivate(), keyFile);
		return keyFile;
	}
}
