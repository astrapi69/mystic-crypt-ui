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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.keepass.KdbxRefusedFiles.Attempt;

/**
 * The algorithms an outer header names, read from files the library wrote and from files changed in
 * the one place the header names them
 */
class KdbxOuterHeaderTest
{

	@TempDir
	Path directory;

	static Stream<Arguments> writtenFiles()
	{
		return Stream.of(
			Arguments.of("a KDBX 4 file of the library: AES-256 and Argon2d", 4,
				KdbxRefusedFiles.AES256, KdbxRefusedFiles.ARGON2D),
			Arguments.of(
				"a KDBX 3.1 file of the library: AES-256 and AES-KDF, which it never names", 3,
				KdbxRefusedFiles.AES256, KdbxOuterHeader.AES_KDF));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("writtenFiles")
	@DisplayName("the header of a file of the library names its cipher and its key derivation")
	void aFileOfTheLibrary_namesItsAlgorithms(final String caseName, final int version,
		final UUID cipher, final UUID keyDerivation) throws Exception
	{
		File file = KdbxRefusedFiles.write(directory, version, TestPasswords.throwaway());

		Optional<KdbxOuterHeader> header = KdbxOuterHeader.read(file);

		assertEquals(
			Optional.of(new KdbxOuterHeader(Optional.of(cipher), Optional.of(keyDerivation))),
			header);
	}

	@Test
	@DisplayName("the identifiers that the library refuses are read as they stand in the header")
	void aFileWithIdentifiersTheLibraryRefuses_namesThem() throws Exception
	{
		Attempt twofish = KdbxRefusedFiles.withCipher(directory, 4, KdbxRefusedFiles.TWOFISH);
		Attempt argon2id = KdbxRefusedFiles.withKeyDerivation(directory, KdbxRefusedFiles.ARGON2ID);

		assertEquals(Optional.of(KdbxRefusedFiles.TWOFISH),
			KdbxOuterHeader.read(twofish.file()).orElseThrow().cipher());
		assertEquals(Optional.of(KdbxRefusedFiles.ARGON2ID),
			KdbxOuterHeader.read(argon2id.file()).orElseThrow().keyDerivation());
	}

	@Test
	@DisplayName("a file that is no KDBX file has no header to read")
	void aFileThatIsNoKdbxFile_hasNoHeader() throws Exception
	{
		File file = Files.write(directory.resolve("no-kdbx.kdbx"),
			new byte[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12 }).toFile();

		assertTrue(KdbxOuterHeader.read(file).isEmpty());
	}

	@Test
	@DisplayName("a header cut off inside a field, and a file that is not there, have no header to read")
	void aCutOffHeader_hasNoHeader() throws Exception
	{
		File whole = KdbxRefusedFiles.write(directory, 4, TestPasswords.throwaway());
		byte[] bytes = Files.readAllBytes(whole.toPath());
		File cut = Files.write(directory.resolve("cut.kdbx"), java.util.Arrays.copyOf(bytes, 40))
			.toFile();

		assertTrue(KdbxOuterHeader.read(cut).isEmpty());
		assertTrue(KdbxOuterHeader.read(directory.resolve("missing.kdbx").toFile()).isEmpty());
	}
}
