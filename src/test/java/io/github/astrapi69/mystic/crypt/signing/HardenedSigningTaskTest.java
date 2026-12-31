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
package io.github.astrapi69.mystic.crypt.signing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer;
import io.github.astrapi69.mystic.crypt.hardened.Hardening;

/**
 * What the hardened child is asked to do for a signing (mystic-crypt-ui#1447), and how its answer
 * reads as the answer of a signing
 */
class HardenedSigningTaskTest
{

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	@TempDir
	Path directory;

	private SigningRequest requestWith(final KeySource keySource)
	{
		return new SigningRequest(directory.resolve("notes.txt"), keySource, FINGERPRINT,
			directory.resolve("notes.txt.asc"));
	}

	@Test
	void theChildRunsSignOpenPgpWithThePassphraseOnStandardInput()
	{
		SigningRequest request = requestWith(
			KeySource.secretKeyFile(directory.resolve("key-secret.asc")));

		assertEquals(List.of("sign-openpgp", "--in", directory.resolve("notes.txt").toString(),
			"--secret-key", directory.resolve("key-secret.asc").toString(), "--key", FINGERPRINT,
			"--signature", directory.resolve("notes.txt.asc").toString(), "--passphrase-stdin"),
			HardenedSigning.taskFor(request).command());
	}

	@Test
	void aGnuPgHomeIsNamedWithItsOwnOption()
	{
		SigningRequest request = requestWith(KeySource.gnupgHome(directory.resolve("gnupg")));

		assertEquals(
			List.of("sign-openpgp", "--in", directory.resolve("notes.txt").toString(),
				"--gnupg-home", directory.resolve("gnupg").toString(), "--key", FINGERPRINT,
				"--signature", directory.resolve("notes.txt.asc").toString(), "--passphrase-stdin"),
			HardenedSigning.taskFor(request).command());
	}

	@Test
	void aLargeFileIsGivenMoreTimeThanASmallOne() throws IOException
	{
		SigningRequest request = requestWith(
			KeySource.secretKeyFile(directory.resolve("key-secret.asc")));

		assertEquals(Duration.ofMinutes(2), HardenedSigning.taskFor(request).limit());

		try (RandomAccessFile large = new RandomAccessFile(request.file().toFile(), "rw"))
		{
			large.setLength(100L * 1024 * 1024);
		}

		assertEquals(Duration.ofSeconds(140), HardenedSigning.taskFor(request).limit(),
			"one second more for every 5 MiB");
	}

	@ParameterizedTest(name = "{0} is {1}")
	@CsvSource({ "DONE, SIGNED", "REFUSED, REFUSED", "FAILED, FAILED",
			"NOT_HARDENED, NOT_HARDENED" })
	void theAnswerOfTheChildIsTheAnswerOfTheSigning(final ChildAnswer.Outcome ofTheChild,
		final SigningAnswer.Outcome ofTheSigning)
	{
		Optional<Hardening> hardening = Optional
			.of(new Hardening(true, true, true, true, true, true, false, 12));

		assertEquals(new SigningAnswer(ofTheSigning, "what the child says", hardening),
			HardenedSigning
				.answerOf(new ChildAnswer(ofTheChild, "what the child says", hardening)));
	}
}
