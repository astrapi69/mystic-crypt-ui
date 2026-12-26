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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * A database that needs its key file, opened with the master password alone, through the sign-in's
 * password path (#1188, #1005). The fixtures are the ones 7.2, 7.3, 8 and 8.1.1 wrote with a key
 * file, alone and with a password; their outer layer is the key file's, a serialized envelope (from
 * mystic-crypt 14.0 on an envelope with a magic of its own) whose length is no multiple of the
 * cipher's block size, so the password path meets the block size before anything else. A database
 * whose length happens to be a multiple of it gets as far as the padding check, and is refused with
 * the same text.
 */
class KeyFileDatabaseOpenedWithThePasswordAloneTest
{

	private static final String NEEDS_ITS_KEY_FILE = "This database is protected with a key file. Choose its key file as well.";

	private static final String NOT_A_DATABASE = "This file is not a database this application can open. It was not opened, and the file is unchanged.";

	/** The block size of DES, the cipher of the password format before the marker */
	private static final int OLD_FORMAT_BLOCK_SIZE = 8;

	/** The first four bytes of a Java serialization stream */
	private static final byte[] STREAM_HEADER = { (byte)0xAC, (byte)0xED, 0x00, 0x05 };

	/** The first four bytes of the key envelope mystic-crypt writes from 14.0 on */
	private static final byte[] KEY_ENVELOPE_MAGIC = "MCKE".getBytes(StandardCharsets.US_ASCII);

	@ParameterizedTest(name = "{0}, opened with a password alone: refused as protected with a key file")
	@ValueSource(strings = { "7.2-key-file", "7.2-password-and-key-file", "7.3-key-file",
			"7.3-password-and-key-file", "8-key-file", "8-password-and-key-file", "8.1.1-key-file",
			"8.1.1-password-and-key-file" })
	@DisplayName("a database that needs its key file, opened with the password alone, is refused")
	void aKeyFileDatabase_openedWithThePasswordAlone_isRefused(final String fixture,
		@TempDir final File directory) throws IOException
	{
		File vault = copyOf(fixture, directory);
		byte[] before = Files.readAllBytes(vault.toPath());

		SignInRefusedException refused = SampleVaults.refusalOf(vault,
			TestPasswords.throwaway().toCharArray());

		assertRefusedAsNeedingItsKeyFile(refused);
		assertArrayEquals(before, Files.readAllBytes(vault.toPath()), "the file is unchanged");
	}

	@ParameterizedTest(name = "a vault of today''s writer, {0}: refused as protected with a key file")
	@ValueSource(strings = { "with a password and a key file", "with a key file alone" })
	@DisplayName("a key-file vault of today's writer starts with a header of a key file's layer and is refused the same way")
	void aKeyFileVaultOfTodaysWriter_openedWithThePasswordAlone_isRefused(final String kind,
		@TempDir final File directory) throws Exception
	{
		File keyFile = new File(directory, "key.pem");
		PrivateKeyWriter.writeInPemFormat(
			KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048).getPrivate(), keyFile);
		File vault = new File(directory, "today.mcrdb");
		char[] password = TestPasswords.throwaway().toCharArray();
		savedWithTodaysWriter(SampleVaults.aVaultWith(entry -> {
		}), vault, keyFile, password, kind.contains("password"));
		byte[] before = Files.readAllBytes(vault.toPath());

		byte[] header = Arrays.copyOf(before, STREAM_HEADER.length);
		assertTrue(
			Arrays.equals(STREAM_HEADER, header) || Arrays.equals(KEY_ENVELOPE_MAGIC, header),
			"the first bytes of today's key-file vault: " + Arrays.toString(header));
		SignInRefusedException refused = SampleVaults.refusalOf(vault, password);

		assertRefusedAsNeedingItsKeyFile(refused);
		assertArrayEquals(before, Files.readAllBytes(vault.toPath()), "the file is unchanged");
	}

	@Test
	@DisplayName("a key-file vault whose length is a multiple of the old password format's block size is refused the same way")
	void aKeyFileVaultOfAFullNumberOfBlocks_openedWithThePasswordAlone_isRefused(
		@TempDir final File directory) throws Exception
	{
		File keyFile = new File(directory, "key.pem");
		PrivateKeyWriter.writeInPemFormat(
			KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048).getPrivate(), keyFile);
		File vault = new File(directory, "blocks.mcrdb");
		char[] password = TestPasswords.throwaway().toCharArray();
		saveUntilItsLengthIsAFullNumberOfBlocks(vault, keyFile, password);

		SignInRefusedException refused = SampleVaults.refusalOf(vault, password);

		assertRefusedAsNeedingItsKeyFile(refused);
	}

	/** Saves the vault with notes one character longer each time until its length fits */
	private static void saveUntilItsLengthIsAFullNumberOfBlocks(final File vault,
		final File keyFile, final char[] password)
	{
		List<Long> lengths = new ArrayList<>();
		for (int noteLength = 1; noteLength <= 8 * OLD_FORMAT_BLOCK_SIZE; noteLength++)
		{
			char[] notes = "n".repeat(noteLength).toCharArray();
			savedWithTodaysWriter(SampleVaults.aVaultWith(entry -> entry.setNotes(notes)), vault,
				keyFile, password, false);
			if (vault.length() % OLD_FORMAT_BLOCK_SIZE == 0)
			{
				return;
			}
			lengths.add(vault.length());
		}
		throw new AssertionError(
			"no vault had a multiple of " + OLD_FORMAT_BLOCK_SIZE + " bytes: " + lengths);
	}

	static Stream<Arguments> headersOfAKeyFilesLayer()
	{
		return Stream.of(Arguments.of("a serialization header", STREAM_HEADER),
			Arguments.of("the magic of the key envelope", KEY_ENVELOPE_MAGIC));
	}

	static Stream<Arguments> headersAndFullNumbersOfBlocks()
	{
		return headersOfAKeyFilesLayer().flatMap(header -> IntStream.of(8, 40, 48, 4096)
			.mapToObj(length -> Arguments.of(header.get()[0], length, header.get()[1])));
	}

	@ParameterizedTest(name = "{0}, {1} bytes: refused as protected with a key file")
	@MethodSource("headersAndFullNumbersOfBlocks")
	@DisplayName("a file with a header of a key file's layer is refused the same way whatever a multiple of the block size it has")
	void aFileWithAHeaderOfAKeyFilesLayer_ofAFullNumberOfBlocks_isRefusedAsNeedingItsKeyFile(
		final String headerName, final int length, final byte[] header,
		@TempDir final File directory) throws IOException
	{
		File file = new File(directory, "blocks.mcrdb");
		Files.write(file.toPath(), Arrays.copyOf(header, length));

		assertRefusedAsNeedingItsKeyFile(
			SampleVaults.refusalOf(file, TestPasswords.throwaway().toCharArray()));
	}

	@ParameterizedTest(name = "{0}: refused as protected with a key file")
	@MethodSource("headersOfAKeyFilesLayer")
	@DisplayName("a file that starts with a header of a key file's layer and is no vault gets the same text, which is accepted")
	void aFileWithAHeaderOfAKeyFilesLayer_thatIsNoVault_isRefusedAsNeedingItsKeyFile(
		final String headerName, final byte[] header, @TempDir final File directory)
		throws IOException
	{
		byte[] bytes = Arrays.copyOf(header, 37);
		File file = new File(directory, "no-vault.mcrdb");
		Files.write(file.toPath(), bytes);

		SignInRefusedException refused = SampleVaults.refusalOf(file,
			TestPasswords.throwaway().toCharArray());

		assertRefusedAsNeedingItsKeyFile(refused);
		assertArrayEquals(bytes, Files.readAllBytes(file.toPath()), "the file is unchanged");
	}

	@Test
	@DisplayName("a file of a block size no password database has, without the header, is still no database")
	void aFileOfAnotherBlockSizeWithoutTheHeader_isStillNoDatabase(@TempDir final File directory)
		throws IOException
	{
		File file = new File(directory, "text.mcrdb");
		Files.write(file.toPath(), "thirty-six bytes of plain text here".getBytes());

		SignInRefusedException refused = SampleVaults.refusalOf(file,
			TestPasswords.throwaway().toCharArray());

		assertTrue(refused.getMessage().endsWith("<p>" + NOT_A_DATABASE), refused.getMessage());
	}

	@Test
	@DisplayName("the text is in both bundles, in the German one with real umlauts")
	void theTextIsInBothBundles()
	{
		ResourceBundle english = ResourceBundle.getBundle("ui.messages", Locale.ENGLISH);
		ResourceBundle german = ResourceBundle.getBundle("ui.messages", Locale.GERMAN);

		assertEquals(NEEDS_ITS_KEY_FILE, english.getString("dialog.vault.needs.key.file.message"));
		assertEquals(
			"Diese Datenbank ist mit einer Schlüsseldatei geschützt. Wähle zusätzlich ihre Schlüsseldatei.",
			german.getString("dialog.vault.needs.key.file.message"));
		assertEquals("Database not opened", english.getString("dialog.vault.needs.key.file.title"));
		assertEquals("Datenbank nicht geöffnet",
			german.getString("dialog.vault.needs.key.file.title"));
	}

	private static void assertRefusedAsNeedingItsKeyFile(final SignInRefusedException refused)
	{
		assertTrue(refused.getCause() instanceof VaultNeedsItsKeyFileException,
			"a cause of its own, which tells it from a wrong password: " + refused.getCause());
		assertNotNull(refused.getCause());
		assertTrue(refused.getMessage().endsWith("<p>" + NEEDS_ITS_KEY_FILE), refused.getMessage());
		assertFalse(refused.getMessage().contains("Wrong master"), refused.getMessage());
	}

	private static void savedWithTodaysWriter(final ApplicationModelBean model, final File vault,
		final File keyFile, final char[] password, final boolean withPassword)
	{
		model.setMasterPwFileModelBean(
			MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
				.selectedApplicationFilePath(vault.getAbsolutePath())
				.keyFileInfo(FileInfo.toFileInfo(keyFile)).masterPw(password.clone())
				.withMasterPw(withPassword).withKeyFile(true).minPasswordLength(6).build());
		if (withPassword)
		{
			ApplicationXmlFileStoreWorker.saveToFileWithPasswordAndPrivateKey(model);
		}
		else
		{
			ApplicationXmlFileStoreWorker.saveToFileWithPrivateKey(model);
		}
	}

	private static File copyOf(final String fixture, final File directory) throws IOException
	{
		File copy = new File(directory, "vault-" + fixture + ".mcrdb");
		try (InputStream in = KeyFileDatabaseOpenedWithThePasswordAloneTest.class
			.getResourceAsStream("/compat/vaults/vault-" + fixture + ".mcrdb"))
		{
			assertTrue(in != null, "the fixture " + fixture + " is on the class path");
			Files.copy(in, copy.toPath());
		}
		return copy;
	}
}
