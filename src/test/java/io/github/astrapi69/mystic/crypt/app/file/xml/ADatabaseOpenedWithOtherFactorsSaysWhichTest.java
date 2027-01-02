/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.key.reader.PrivateKeyReader;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * A database opened with a factor too many or too few says which factors open it, where the file
 * tells it: a database of the master password alone from its marker, and one with a password and a
 * key file from the password layer that its key file opened. The other two cases are pinned in
 * {@link KeyFileDatabaseOpenedWithThePasswordAloneTest} (the key file is missing) and in
 * {@link WhatTheReadPathLogsTest} (the password is too many).
 * <p>
 * The fixtures were written by the releases they name, the ones with a key file with the key in
 * {@code pem/private.pem}.
 */
class ADatabaseOpenedWithOtherFactorsSaysWhichTest
{

	private static final String OPENS_WITH_ITS_MASTER_ALONE = "This database opens with its master password alone, without a key file. It was not opened, and the file is unchanged.";

	private static final String NEEDS_ITS_MASTER_AS_WELL = "This database is protected with a master password. Enter its master password as well.";

	private static final String NO_DATABASE = "This file is not a database this application can open. It was not opened, and the file is unchanged.";

	@TempDir
	File directory;

	private File keyFile;

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@BeforeEach
	void copyTheKeyFile() throws IOException
	{
		keyFile = copyOf("/pem/private.pem");
	}

	/** What a sign-in asks for besides a password alone */
	enum WithAKeyFile
	{
		ALONE, AND_A_PASSWORD
	}

	static Stream<Arguments> everyDatabaseOfThePasswordAlone()
	{
		return Stream
			.of("vault-8.14.mcrdb", "vault-8.14-keepass-import.mcrdb",
				"vault-8.14-lethenon-wallet.mcrdb")
			.flatMap(fixture -> Stream.of(WithAKeyFile.values())
				.map(factors -> Arguments.of(fixture, factors)));
	}

	@ParameterizedTest(name = "{0}, opened with a key file {1}: opens with its master password alone")
	@MethodSource("everyDatabaseOfThePasswordAlone")
	void aDatabaseOfThePasswordAlone_openedWithAKeyFile_saysSo(final String fixture,
		final WithAKeyFile factors) throws IOException
	{
		SignInRefusedException refused = refusalOf(copyOf("/compat/vaults/" + fixture),
			factors == WithAKeyFile.ALONE ? null : TestPasswords.throwawayChars());

		assertEquals(html(OPENS_WITH_ITS_MASTER_ALONE), refused.getHtml());
	}

	@ParameterizedTest(name = "opened with a key file {0}")
	@MethodSource("everyWayWithAKeyFile")
	@DisplayName("a database this version wrote with a password alone says that it opens with its master password alone")
	void aDatabaseOfTodaysWriter_openedWithAKeyFile_saysSo(final WithAKeyFile factors)
		throws IOException
	{
		char[] password = TestPasswords.throwawayChars();
		File database = SampleVaults.save(SampleVaults.aVaultWith(entry -> {
		}), directory, password);

		SignInRefusedException refused = refusalOf(database,
			factors == WithAKeyFile.ALONE ? null : password);

		assertEquals(html(OPENS_WITH_ITS_MASTER_ALONE), refused.getHtml());
	}

	static Stream<WithAKeyFile> everyWayWithAKeyFile()
	{
		return Stream.of(WithAKeyFile.values());
	}

	/**
	 * Before 8.2 a database of the password alone had no marker, and its first bytes are those of a
	 * cipher: nothing tells it from a file that is no database
	 */
	@ParameterizedTest(name = "a database {0} wrote with a password alone, opened with a key file alone: still no database")
	@ValueSource(strings = { "7.2", "7.3", "8", "8.1.1" })
	void aDatabaseWithoutTheMarker_openedWithAKeyFile_isStillNoDatabase(final String release)
		throws IOException
	{
		SignInRefusedException refused = refusalOf(
			copyOf("/compat/vaults/vault-" + release + ".mcrdb"), null);

		assertEquals(html(NO_DATABASE), refused.getHtml());
	}

	@ParameterizedTest(name = "a database {0} wrote with a password and a key file, opened with the key file alone")
	@ValueSource(strings = { "7.2", "7.3", "8", "8.1.1" })
	@DisplayName("a database of a release before 9.0 with a password and a key file, opened with the key file alone, says that it needs its master password")
	void aDatabaseOfBoth_openedWithTheKeyFileAlone_saysThatItNeedsItsPassword(final String release)
		throws IOException
	{
		SignInRefusedException refused = refusalOf(
			copyOf("/compat/vaults/vault-" + release + "-password-and-key-file.mcrdb"), null);

		assertEquals(html(NEEDS_ITS_MASTER_AS_WELL), refused.getHtml());
		assertInstanceOf(VaultNeedsItsPasswordException.class, refused.getCause());
	}

	@Test
	@DisplayName("a database this version wrote with a password and a key file, opened with the key file alone, says that it needs its master password")
	void aDatabaseOfBothOfTodaysWriter_openedWithTheKeyFileAlone_saysThatItNeedsItsPassword()
		throws IOException
	{
		File database = UnauthenticatedVaults.savedWithBoth(new File(directory, "both.mcrdb"),
			keyFile, TestPasswords.throwawayChars());

		SignInRefusedException refused = refusalOf(database, null);

		assertEquals(html(NEEDS_ITS_MASTER_AS_WELL), refused.getHtml());
		assertInstanceOf(VaultNeedsItsPasswordException.class, refused.getCause());
	}

	/** Neither an xml nor Base64: no release wrote it there, and a password does not open it */
	@ParameterizedTest(name = "\"{0}\" behind the key file is no password layer")
	@ValueSource(strings = { "", "   ", "no vault at all", "bm90=YQ" })
	void aTextThatIsNoPasswordLayer_isStillContentThatCannotBeRead(final String text)
		throws Exception
	{
		File database = UnauthenticatedVaults.writtenAsEightDidWithBoth(
			new File(directory, "text.mcrdb"), text,
			PrivateKeyExtensions.generatePublicKey(PrivateKeyReader.readPemPrivateKey(keyFile)));

		SignInRefusedException refused = refusalOf(database, null);

		assertInstanceOf(VaultContentUnreadableException.class, refused.getCause());
	}

	@Test
	@DisplayName("the text is in both bundles, in the German one with real umlauts")
	void theTextIsInBothBundles()
	{
		ResourceBundle english = ResourceBundle.getBundle("ui.messages", Locale.ENGLISH);
		ResourceBundle german = ResourceBundle.getBundle("ui.messages", Locale.GERMAN);

		assertEquals(OPENS_WITH_ITS_MASTER_ALONE,
			english.getString("dialog.vault.password.alone.message"));
		assertEquals("Database not opened", english.getString("dialog.vault.password.alone.title"));
		assertEquals(
			"Diese Datenbank öffnet sich mit ihrem Master-Passwort allein, ohne Schlüsseldatei. Sie wurde nicht geöffnet, die Datei ist unverändert.",
			german.getString("dialog.vault.password.alone.message"));
		assertEquals("Datenbank nicht geöffnet",
			german.getString("dialog.vault.password.alone.title"));
	}

	/** Opens the database with the key file, with a password as well unless it is null */
	private SignInRefusedException refusalOf(final File database, final char[] password)
		throws IOException
	{
		byte[] asItWas = Files.readAllBytes(database.toPath());
		MasterPwFileModelBean credentials = MasterPwFileModelBean.builder()
			.applicationFileInfo(FileInfo.toFileInfo(database))
			.selectedApplicationFilePath(database.getAbsolutePath())
			.keyFileInfo(FileInfo.toFileInfo(keyFile))
			.selectedKeyFilePath(keyFile.getAbsolutePath()).masterPw(password)
			.withMasterPw(password != null).withKeyFile(true).minPasswordLength(6).build();

		SignInRefusedException refused = assertThrows(SignInRefusedException.class,
			() -> ApplicationXmlFileReader.read(credentials));

		assertArrayEquals(asItWas, Files.readAllBytes(database.toPath()), "the file is unchanged");
		return refused;
	}

	private static String html(final String reason)
	{
		return "<html><body width='350'><h2>Database not opened</h2><p>" + reason;
	}

	private File copyOf(final String resource) throws IOException
	{
		File copy = new File(directory, new File(resource).getName());
		try (InputStream in = ADatabaseOpenedWithOtherFactorsSaysWhichTest.class
			.getResourceAsStream(resource))
		{
			assertNotNull(in, resource + " is on the class path");
			Files.copy(in, copy.toPath());
		}
		return copy;
	}
}
