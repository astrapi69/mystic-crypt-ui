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
package io.github.astrapi69.mystic.crypt.ui.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.ui.cli.CommandLineProcess.Run;

/**
 * The checksum and the hash the command line prints, checked from outside: the checksum of a real
 * file by the coreutils program of its algorithm, the hash of a password by a second run of the
 * command line that is given nothing but the printed text. Each run is a JVM of its own, started
 * the way a user starts the application. The program missing is a failure, not a skip: without it
 * the test cannot say what it is there to say.
 */
class CommandLineHashAndChecksumTest
{

	/** More than one block of either digest, and no multiple of a block */
	private static final int FILE_SIZE = 100_003;

	@TempDir
	Path directory;

	@ParameterizedTest(name = "{0}: {1} accepts the printed checksum, and refuses it once the file changed")
	@CsvSource({ "SHA-256,sha256sum", "SHA-512,sha512sum" })
	void theChecksumOfAFile_isTheOneTheCoreutilsProgramComputes(final String algorithm,
		final String program) throws Exception
	{
		Path file = directory.resolve("a file with a name.bin");
		Files.write(file, content());

		Run run = cli("", "checksum", "--algorithm=" + algorithm, file.toString());

		assertEquals(0, run.exitCode(), run.err());
		assertEquals(algorithm + " digest of " + file, run.out().strip().split("\\s+", 2)[1],
			"the line names the algorithm and the file");
		Path checksums = directory.resolve("checksums.txt");
		Files.writeString(checksums,
			run.out().split("\\s+", 2)[0] + "  " + file.getFileName() + "\n");
		assertEquals(0, exitCodeOfTheCheck(program, checksums),
			program + " refuses what the command line printed: " + run.out());

		Files.write(file, new byte[] { 1 }, StandardOpenOption.APPEND);
		assertEquals(1, exitCodeOfTheCheck(program, checksums),
			program + " accepts the checksum of another content, so the check above says nothing");
	}

	@Test
	@DisplayName("the hash of a password, handed to a second run, matches that password and no other")
	void theHashOfAPassword_matchesThatPasswordAndNoOther_inARunOfItsOwn() throws Exception
	{
		String password = TestPasswords.throwaway();

		Run hashed = cli(password + "\n", "hash", "--password-stdin");

		assertEquals(0, hashed.exitCode(), hashed.err());
		String encodedHash = hashed.out().strip();
		Run right = cli(password + "\n", "verify", "--hash=" + encodedHash, "--password-stdin");
		assertEquals(0, right.exitCode(), right.err());
		assertTrue(right.out().startsWith("matches"), right.out());
		Run wrong = cli(TestPasswords.throwaway() + "\n", "verify", "--hash=" + encodedHash,
			"--password-stdin");
		assertEquals(1, wrong.exitCode(), wrong.err());
		assertTrue(wrong.out().startsWith("does not match"), wrong.out());
	}

	private Run cli(final String standardInput, final String... arguments) throws Exception
	{
		return CommandLineProcess.run(directory, directory, false, standardInput,
			List.of(arguments));
	}

	/** What {@code <program> --check} ends with, 0 for a match and 1 for a mismatch */
	private int exitCodeOfTheCheck(final String program, final Path checksums) throws Exception
	{
		Process check = new ProcessBuilder(program, "--check", checksums.toString())
			.directory(directory.toFile()).redirectErrorStream(true)
			.redirectOutput(directory.resolve("check.txt").toFile()).start();
		assertTrue(check.waitFor(30, TimeUnit.SECONDS), program + " did not finish");
		return check.exitValue();
	}

	private static byte[] content()
	{
		return "0123456789abcdef".repeat(FILE_SIZE / 16 + 1).substring(0, FILE_SIZE)
			.getBytes(StandardCharsets.US_ASCII);
	}
}
