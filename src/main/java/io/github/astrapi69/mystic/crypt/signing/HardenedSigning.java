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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.signing.SigningAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.ui.cli.HardenedCli;

/**
 * Signs a file with OpenPGP in a hardened child process (mystic-crypt-ui#1447), so the passphrase
 * never stands in an argument, never reaches a JVM that another process could attach to, and is
 * sent only once the child has reported that it holds every required protection
 */
public final class HardenedSigning
{

	/** How long the child may take to start and report its protection */
	private static final Duration REPORT_TIMEOUT = Duration.ofMinutes(1);

	/** How long the child may take to sign a small file once it has the passphrase */
	private static final Duration SIGNING_TIMEOUT = Duration.ofMinutes(2);

	/**
	 * The child gets a second more for every 5 MiB of the file. A file of 3 GiB took it 49 seconds
	 * where no disk was involved, 62 MiB in a second, so a medium may be twelve times slower
	 */
	private static final long BYTES_PER_EXTRA_SECOND = 5L * 1024 * 1024;

	/**
	 * The smallest write to the child's standard input. The JDK's stream there is a
	 * BufferedOutputStream of 8192 bytes, which keeps a copy of a shorter write in a buffer nobody
	 * can overwrite, and writes a longer one straight through (measured on JDK 25: 8191 bytes left
	 * 8191 in the buffer, 8192 left none). The child reads the first line only, so the zeros after
	 * the line break are never read as part of the passphrase
	 */
	private static final int SMALLEST_WRITE = 8192;

	/**
	 * Starts the child that signs, {@link HardenedChildCommand} in the application
	 */
	@FunctionalInterface
	interface ChildStart
	{

		/**
		 * Starts the child
		 *
		 * @param request
		 *            what to sign with which key
		 * @param workDirectory
		 *            the private directory of this signing
		 * @return the started child
		 * @throws IOException
		 *             if it could not be started
		 */
		Process start(SigningRequest request, Path workDirectory) throws IOException;
	}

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
		return sign(request, passphrase, (signing, workDirectory) -> HardenedChildCommand
			.forSigning(signing, workDirectory).start());
	}

	/**
	 * Signs as the request says, in the child that is started here
	 *
	 * @param request
	 *            what to sign with which key
	 * @param passphrase
	 *            the passphrase of the key, overwritten with zeros before this returns
	 * @param childStart
	 *            starts the child
	 * @return how it ended
	 * @throws IOException
	 *             if the child could not be started or talked to
	 */
	static SigningAnswer sign(final SigningRequest request, final char[] passphrase,
		final ChildStart childStart) throws IOException
	{
		try
		{
			if (containsALineBreak(passphrase))
			{
				return new SigningAnswer(Outcome.FAILED,
					"the passphrase contains a line break, "
						+ "and sign-openpgp reads only the first line of its standard input; "
						+ "nothing was signed",
					Optional.empty());
			}
			try (SigningSession session = SigningSession.open())
			{
				return signInAChild(request, passphrase, session, childStart);
			}
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new InterruptedIOException("signing " + request.file() + " was interrupted");
		}
		finally
		{
			Arrays.fill(passphrase, '\0');
		}
	}

	private static boolean containsALineBreak(final char[] passphrase)
	{
		for (char character : passphrase)
		{
			if (character == '\n' || character == '\r')
			{
				return true;
			}
		}
		return false;
	}

	private static SigningAnswer signInAChild(final SigningRequest request, final char[] passphrase,
		final SigningSession session, final ChildStart childStart)
		throws IOException, InterruptedException
	{
		Process child = session.start(request, childStart);
		try (BufferedReader output = new BufferedReader(
			new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8)))
		{
			Optional<Hardening> hardening = Hardening.parse(firstLine(child, output));
			if (hardening.isEmpty())
			{
				child.destroyForcibly();
				return new SigningAnswer(Outcome.FAILED, "the hardened child did not report its "
					+ "protection: " + errorsOf(session.workDirectory()), Optional.empty());
			}
			Optional<String> missing = hardening.get().missingProtection();
			if (missing.isPresent())
			{
				child.getOutputStream().close();
				return new SigningAnswer(Outcome.NOT_HARDENED, missing.get(), hardening);
			}
			Optional<IOException> notTaken = send(passphrase, child.getOutputStream());
			Duration limit = limitFor(request.file());
			if (!child.waitFor(limit.toMillis(), TimeUnit.MILLISECONDS))
			{
				if (notTaken.isPresent())
				{
					throw notTaken.get();
				}
				return new SigningAnswer(Outcome.FAILED,
					"the hardened child did not end within " + limit.toSeconds() + " seconds",
					hardening);
			}
			return child.exitValue() == 0
				? new SigningAnswer(Outcome.SIGNED,
					output.lines().collect(Collectors.joining("\n")).strip(), hardening)
				: notSigned(child.exitValue(), errorsOf(session.workDirectory()), hardening);
		}
	}

	/** A file that does not exist has the length 0, and the child says that it is missing */
	private static Duration limitFor(final Path file)
	{
		return SIGNING_TIMEOUT.plusSeconds(file.toFile().length() / BYTES_PER_EXTRA_SECOND);
	}

	/**
	 * The first line the child writes, or null when it ends or takes longer than
	 * {@link #REPORT_TIMEOUT} without writing one. A child that takes longer is ended, and so is
	 * one whose parent is interrupted: as long as it is silent and runs, its output is being read
	 * and could not be closed
	 */
	private static String firstLine(final Process child, final BufferedReader output)
		throws IOException, InterruptedException
	{
		FutureTask<String> reading = new FutureTask<>(output::readLine);
		Thread.ofVirtual().name("hardened-child-report").start(reading);
		try
		{
			return reading.get(REPORT_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
		}
		catch (TimeoutException late)
		{
			child.destroyForcibly();
			return null;
		}
		catch (InterruptedException interrupted)
		{
			child.destroyForcibly();
			throw interrupted;
		}
		catch (ExecutionException failed)
		{
			throw new IOException("the report of the hardened child could not be read: "
				+ failed.getCause().getMessage(), failed.getCause());
		}
	}

	/**
	 * Writes the passphrase as one UTF-8 line and closes the child's standard input, with every
	 * byte array that held it overwritten with zeros
	 *
	 * @return why the child did not take it, which is no failure of its own: a child that finds the
	 *         file or the key missing ends without reading its input, and its answer says so
	 * @throws CharacterCodingException
	 *             if the passphrase has no UTF-8 bytes, in which case nothing is sent
	 */
	private static Optional<IOException> send(final char[] passphrase,
		final OutputStream standardInput) throws CharacterCodingException
	{
		CharsetEncoder encoder = StandardCharsets.UTF_8.newEncoder();
		byte[] line = new byte[Math.max(SMALLEST_WRITE,
			passphrase.length * (int)Math.ceil(encoder.maxBytesPerChar()) + 1)];
		try (standardInput)
		{
			ByteBuffer encoded = ByteBuffer.wrap(line);
			CoderResult coded = encoder.encode(CharBuffer.wrap(passphrase), encoded, true);
			if (coded.isError())
			{
				coded.throwException();
			}
			encoder.flush(encoded);
			encoded.put((byte)'\n');
			standardInput.write(line);
			return Optional.empty();
		}
		catch (CharacterCodingException noUtf8)
		{
			throw noUtf8;
		}
		catch (IOException closed)
		{
			return Optional.of(closed);
		}
		finally
		{
			Arrays.fill(line, (byte)0);
		}
	}

	/**
	 * What the child wrote to its error output, with a replacement character for what is not UTF-8:
	 * the JVM and the C library write there too, in the platform's encoding
	 */
	private static String errorsOf(final Path workDirectory) throws IOException
	{
		Path errors = workDirectory.resolve(HardenedChildCommand.ERROR_OUTPUT);
		return Files.exists(errors)
			? new String(Files.readAllBytes(errors), StandardCharsets.UTF_8).strip()
			: "";
	}

	/**
	 * The answer for an exit code of {@code sign-openpgp} that says nothing was signed: 1 the key
	 * cannot sign, 2 an error before signing, {@value HardenedCli#NOT_HARDENED_EXIT_CODE} a
	 * protection missing
	 */
	private static SigningAnswer notSigned(final int exitCode, final String errors,
		final Optional<Hardening> hardening)
	{
		String reason = errors.isEmpty()
			? "sign-openpgp ended with exit code " + exitCode + " and gave no reason"
			: errors;
		return switch (exitCode)
		{
			case 1 -> new SigningAnswer(Outcome.REFUSED, reason, hardening);
			case HardenedCli.NOT_HARDENED_EXIT_CODE -> new SigningAnswer(Outcome.NOT_HARDENED,
				reason, hardening);
			default -> new SigningAnswer(Outcome.FAILED, reason, hardening);
		};
	}
}
