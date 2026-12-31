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

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer;
import io.github.astrapi69.mystic.crypt.hardened.ChildTask;
import io.github.astrapi69.mystic.crypt.hardened.HardenedChild;
import io.github.astrapi69.mystic.crypt.signing.SigningAnswer.Outcome;

/**
 * Signs a file with OpenPGP in the {@link HardenedChild} (mystic-crypt-ui#1447), which gets the
 * passphrase only once it has reported that it holds every required protection
 */
public final class HardenedSigning
{

	/** How long the child may take to sign a small file once it has the passphrase */
	private static final Duration SIGNING_TIMEOUT = Duration.ofMinutes(2);

	/**
	 * The child gets a second more for every 5 MiB of the file. A file of 3 GiB took it 49 seconds
	 * where no disk was involved, 62 MiB in a second, so a medium may be twelve times slower
	 */
	private static final long BYTES_PER_EXTRA_SECOND = 5L * 1024 * 1024;

	private HardenedSigning()
	{
	}

	/**
	 * Signs as the request says
	 *
	 * @param request
	 *            what to sign with which key
	 * @param passphrase
	 *            the passphrase of the key, overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the child could not be started or talked to
	 */
	public static SigningAnswer sign(final SigningRequest request, final char[] passphrase)
		throws IOException
	{
		return answerOf(HardenedChild.run(taskFor(request), passphrase));
	}

	/**
	 * What the child is asked to do for a request: {@code sign-openpgp}, which reads the passphrase
	 * from standard input
	 *
	 * @param request
	 *            what to sign with which key
	 * @return the task
	 */
	static ChildTask taskFor(final SigningRequest request)
	{
		return new ChildTask(List.of("sign-openpgp", "--in", request.file().toString(),
			request.keySource().kind().option(), request.keySource().path().toString(), "--key",
			request.fingerprint(), "--signature", request.signature().toString(),
			"--passphrase-stdin"), limitFor(request.file()));
	}

	/** A file that does not exist has the length 0, and the child says that it is missing */
	private static Duration limitFor(final Path file)
	{
		return SIGNING_TIMEOUT.plusSeconds(file.toFile().length() / BYTES_PER_EXTRA_SECOND);
	}

	/**
	 * The answer of the child in the words of a signing
	 *
	 * @param answer
	 *            how the task of the child ended
	 * @return how the signing ended
	 */
	static SigningAnswer answerOf(final ChildAnswer answer)
	{
		Outcome outcome = switch (answer.outcome())
		{
			case DONE -> Outcome.SIGNED;
			case REFUSED -> Outcome.REFUSED;
			case FAILED -> Outcome.FAILED;
			case NOT_HARDENED -> Outcome.NOT_HARDENED;
		};
		return new SigningAnswer(outcome, answer.detail(), answer.hardening());
	}
}
