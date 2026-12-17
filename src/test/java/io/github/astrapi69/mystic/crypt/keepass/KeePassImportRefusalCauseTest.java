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

import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.keepass.KdbxRefusedFiles.Attempt;
import io.github.astrapi69.mystic.crypt.keepass.KdbxRefusedFiles.Maker;

/**
 * What the dialog of a refused import says for each cause, measured on files the library really
 * refuses: the library's own refusal is read first, so the premise of each case is measured too
 */
class KeePassImportRefusalCauseTest
{

	/** The key of the words that every cause shares today */
	private static final String REFUSED_IMPORT = "keepass.import.failed.message";

	@TempDir
	Path directory;

	static Stream<Arguments> refusedFiles()
	{
		return Stream.of(
			Arguments.of("a wrong password on a KDBX 4 file",
				(Maker)dir -> KdbxRefusedFiles.wrongPassword(dir, 4), REFUSED_IMPORT),
			Arguments.of("a wrong password on a KDBX 3.1 file",
				(Maker)dir -> KdbxRefusedFiles.wrongPassword(dir, 3), REFUSED_IMPORT),
			Arguments.of("Argon2id as the key derivation of a KDBX 4 file",
				(Maker)dir -> KdbxRefusedFiles.withKeyDerivation(dir, KdbxRefusedFiles.ARGON2ID),
				REFUSED_IMPORT),
			Arguments.of("AES-KDF as KeePassXC writes it in KDBX 4",
				(Maker)dir -> KdbxRefusedFiles.withKeyDerivation(dir,
					KdbxRefusedFiles.AES_KDF_KDBX4),
				REFUSED_IMPORT),
			Arguments.of("Twofish as the cipher of a KDBX 4 file",
				(Maker)dir -> KdbxRefusedFiles.withCipher(dir, 4, KdbxRefusedFiles.TWOFISH),
				REFUSED_IMPORT),
			Arguments.of("Twofish as the cipher of a KDBX 3.1 file",
				(Maker)dir -> KdbxRefusedFiles.withCipher(dir, 3, KdbxRefusedFiles.TWOFISH),
				REFUSED_IMPORT),
			Arguments.of("an element in Meta that the library does not know",
				(Maker)dir -> KdbxRefusedFiles.withAnUnknownElement(dir,
					"UnknownElement" + UUID.randomUUID().toString().replace("-", "")),
				REFUSED_IMPORT));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusedFiles")
	@DisplayName("the dialog of a refused file shows the words of its cause")
	void aRefusedFile_isShownInTheWordsOfItsCause(final String caseName, final Maker maker,
		final String key) throws Exception
	{
		Attempt attempt = maker.make(directory);
		Exception refusal = KdbxRefusedFiles.refusalOf(attempt);

		String message = KeePassImportRefusal.messageFor(attempt.file(), attempt.credentials(),
			refusal);

		assertEquals(Messages.getString(key, ""), message);
	}

	@Test
	@DisplayName("a failure of the conversion after the file was read is shown in the words of any refusal")
	void aFailureOfTheConversion_isShownInTheWordsOfAnyRefusal() throws Exception
	{
		Attempt attempt = KdbxRefusedFiles.wrongPassword(directory, 4);

		String message = KeePassImportRefusal.messageFor(attempt.file(), attempt.credentials(),
			new NumberFormatException("a converter refused"));

		assertEquals(Messages.getString(REFUSED_IMPORT, ""), message);
	}
}
