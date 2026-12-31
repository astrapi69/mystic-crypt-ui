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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;
import io.github.astrapi69.mystic.crypt.pw.PassphraseEnvelope;

/**
 * A letter with an accent reaches the application as one character or as the letter followed by the
 * accent, depending on the keyboard, the system and where a password was pasted from. Format 9.0
 * takes the master password in Unicode NFC, so both open its databases (#866).
 * <p>
 * A database of 8.x with the password alone stays bound to the spelling it was made with: this
 * version saves it with the password as it was typed, so a database that opened with the other
 * spelling would have another password after the next save. One with a password and a key file
 * opens in both, since its password layer has always taken NFC.
 */
class TheMasterPasswordInAnotherSpellingTest
{

	/** The letter as one character, which is how NFC writes it */
	private static final String AS_ONE_CHARACTER = "\u00e9";

	/** The same letter followed by its accent */
	private static final String AS_TWO_CHARACTERS = "e\u0301";

	/** Where the envelope of the password names its iteration count: behind marker and salt */
	private static final int ITERATIONS_OFFSET = 22;

	@TempDir
	File directory;

	private final String start = TestPasswords.throwaway();

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@ParameterizedTest(name = "{0}, typed with {1}: a database of 9.0 opens")
	@CsvSource({ "the password alone, the letter as one character, false, false",
			"the password alone, the letter and its accent, false, true",
			"a password and a key file, the letter as one character, true, false",
			"a password and a key file, the letter and its accent, true, true" })
	void aDatabaseOfFormatNine_opensInBothSpellings(final String protection, final String typed,
		final boolean withAKeyFile, final boolean inTwoCharacters) throws Exception
	{
		File keyFile = new File(directory, "database.pem");
		File vault = ofFormatNine(keyFile, withAKeyFile);

		ApplicationModelBean opened = ApplicationXmlFileReader.read(credentials(vault,
			withAKeyFile ? keyFile : null, inTwoCharacters ? AS_TWO_CHARACTERS : AS_ONE_CHARACTER));

		assertEquals(1, SampleVaults.entriesOf(opened, "mykeys").size());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("spellings")
	@DisplayName("what NFC writes differently opens a database of 9.0, and nothing but NFC is applied")
	void aDatabaseOfFormatNine_takesNfcAndNothingMore(final String name, final String inNfc,
		final String typed) throws Exception
	{
		File vault = FormatNineVaults.withThePassword(new File(directory, "nine.mcrdb"),
			FormatNineVaults.containerOf(vaultWithOneEntry()), password(inNfc));

		ApplicationModelBean opened = ApplicationXmlFileReader
			.read(credentials(vault, null, typed));

		assertEquals(1, SampleVaults.entriesOf(opened, "mykeys").size());
	}

	static Stream<Arguments> spellings()
	{
		return Stream.of(arguments("a Greek letter and its accent", "\u03ae", "\u03b7\u0301"),
			arguments("a letter with two accents", "\u1ec7", "e\u0302\u0323"),
			arguments("a Korean syllable in its parts", "\ud55c", "\u1112\u1161\u11ab"),
			arguments("a ligature stays a ligature", "\ufb01\u00e9", "\ufb01e\u0301"),
			arguments("a no-break space stays one", "\u00a0\u00e9", "\u00a0e\u0301"));
	}

	@ParameterizedTest(name = "{0}: another password is a wrong password in either spelling")
	@CsvSource({ "the password alone, false", "a password and a key file, true" })
	void anotherPassword_isAWrongPassword(final String protection, final boolean withAKeyFile)
		throws Exception
	{
		File keyFile = new File(directory, "database.pem");
		File vault = ofFormatNine(keyFile, withAKeyFile);
		MasterPwFileModelBean credentials = credentials(vault, withAKeyFile ? keyFile : null,
			AS_TWO_CHARACTERS + "x");

		SignInRefusedException refused = assertThrows(SignInRefusedException.class,
			() -> ApplicationXmlFileReader.read(credentials));

		assertEquals(refusalOf(vault, withAKeyFile ? keyFile : null, "another"),
			refused.getMessage());
	}

	@ParameterizedTest(name = "{0}: both spellings get the same answer")
	@CsvSource({ "a file whose last byte was altered", "a file that ends in its header",
			"a file with an iteration count out of bounds" })
	void aDamagedDatabase_isRefusedTheSameWayInBothSpellings(final String damage) throws Exception
	{
		File vault = ofFormatNine(null, false);
		byte[] whole = Files.readAllBytes(vault.toPath());
		Files.write(vault.toPath(), switch (damage)
		{
			case "a file whose last byte was altered" -> withTheLastByteAltered(whole);
			case "a file that ends in its header" -> Arrays.copyOf(whole, ITERATIONS_OFFSET);
			default -> ByteBuffer.wrap(whole).putInt(ITERATIONS_OFFSET, Integer.MAX_VALUE).array();
		});

		assertEquals(refusalOf(vault, null, AS_ONE_CHARACTER),
			refusalOf(vault, null, AS_TWO_CHARACTERS));
	}

	@ParameterizedTest(name = "a database of 8.x made with {0} opens as it was typed, and the other spelling is a wrong password")
	@CsvSource({ "the letter as one character, false", "the letter and its accent, true" })
	void aDatabaseOfEight_opensInItsOwnSpellingOnly(final String made,
		final boolean inTwoCharacters) throws Exception
	{
		String its = inTwoCharacters ? AS_TWO_CHARACTERS : AS_ONE_CHARACTER;
		String theOther = inTwoCharacters ? AS_ONE_CHARACTER : AS_TWO_CHARACTERS;
		File vault = ofEight(null, its);

		assertEquals(1,
			SampleVaults
				.entriesOf(ApplicationXmlFileReader.read(credentials(vault, null, its)), "mykeys")
				.size());
		assertEquals(refusalOf(vault, null, "another"), refusalOf(vault, null, theOther));
	}

	@ParameterizedTest(name = "a database of 8.x with a key file, made with {0}, opens in both spellings, as it does in 8.20")
	@CsvSource({ "the letter as one character, false", "the letter and its accent, true" })
	void aDatabaseOfEightWithAKeyFile_opensInBothSpellings(final String made,
		final boolean inTwoCharacters) throws Exception
	{
		File keyFile = new File(directory, "database.pem");
		KeyPair key = KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048);
		PrivateKeyWriter.writeInPemFormat(key.getPrivate(), keyFile);
		File vault = ofEight(keyFile, inTwoCharacters ? AS_TWO_CHARACTERS : AS_ONE_CHARACTER);

		for (String typed : List.of(AS_ONE_CHARACTER, AS_TWO_CHARACTERS))
		{
			ApplicationModelBean opened = ApplicationXmlFileReader
				.read(credentials(vault, keyFile, typed));

			assertEquals(1, SampleVaults.entriesOf(opened, "mykeys").size());
		}
	}

	@Test
	@DisplayName("a save by this version takes the password as it was typed, so the releases before it still open the database")
	void aSave_takesThePasswordAsTyped() throws Exception
	{
		File vault = ofEight(null, AS_TWO_CHARACTERS);
		ApplicationModelBean opened = ApplicationXmlFileReader
			.read(credentials(vault, null, AS_TWO_CHARACTERS));

		ApplicationXmlFileStoreWorker.storeApplicationFile(opened);

		String xml = new String(
			PassphraseEnvelope.decrypt(PasswordVaultFormat.MAGIC,
				Files.readAllBytes(vault.toPath()), password(AS_TWO_CHARACTERS)),
			StandardCharsets.UTF_8);
		assertEquals("<", xml.substring(0, 1), "8.20 reads this as the xml of a database");
	}

	@Test
	@DisplayName("the password somebody typed is not changed by the attempt in the other spelling")
	void theTypedPassword_staysAsItIs() throws Exception
	{
		File vault = ofFormatNine(null, false);
		MasterPwFileModelBean credentials = credentials(vault, null, AS_TWO_CHARACTERS);

		ApplicationXmlFileReader.read(credentials);

		assertArrayEquals(password(AS_TWO_CHARACTERS), credentials.getMasterPw());
	}

	private String refusalOf(final File vault, final File keyFile, final String typed)
	{
		return assertThrows(SignInRefusedException.class,
			() -> ApplicationXmlFileReader.read(credentials(vault, keyFile, typed))).getMessage();
	}

	private static byte[] withTheLastByteAltered(final byte[] whole)
	{
		byte[] altered = whole.clone();
		altered[altered.length - 1] ^= 1;
		return altered;
	}

	/** A database of 9.0, which takes the password in NFC: the letter as one character */
	private File ofFormatNine(final File keyFile, final boolean withAKeyFile) throws Exception
	{
		byte[] container = FormatNineVaults.containerOf(vaultWithOneEntry());
		File vault = new File(directory, "nine.mcrdb");
		if (!withAKeyFile)
		{
			return FormatNineVaults.withThePassword(vault, container, password(AS_ONE_CHARACTER));
		}
		KeyPair key = KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048);
		PrivateKeyWriter.writeInPemFormat(key.getPrivate(), keyFile);
		return FormatNineVaults.withBoth(vault, container, password(AS_ONE_CHARACTER),
			key.getPublic());
	}

	/** A database as this version and 8.20 write it */
	private File ofEight(final File keyFile, final String lastLetter)
	{
		File vault = new File(directory, "eight.mcrdb");
		ApplicationModelBean model = vaultWithOneEntry();
		model.setMasterPwFileModelBean(credentials(vault, keyFile, lastLetter));
		ApplicationXmlFileStoreWorker.storeApplicationFile(model);
		return vault;
	}

	private static ApplicationModelBean vaultWithOneEntry()
	{
		return SampleVaults.aVaultWith(entry -> {
		});
	}

	private MasterPwFileModelBean credentials(final File vault, final File keyFile,
		final String lastLetter)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
			.selectedApplicationFilePath(vault.getAbsolutePath())
			.keyFileInfo(keyFile == null ? null : FileInfo.toFileInfo(keyFile))
			.selectedKeyFilePath(keyFile == null ? null : keyFile.getAbsolutePath())
			.masterPw(password(lastLetter)).withMasterPw(true).withKeyFile(keyFile != null)
			.minPasswordLength(6).build();
	}

	private char[] password(final String lastLetter)
	{
		return (start + lastLetter).toCharArray();
	}
}
