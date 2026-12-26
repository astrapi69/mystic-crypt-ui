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
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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

	/** How long the child may take to sign once it has the passphrase */
	private static final Duration SIGNING_TIMEOUT = Duration.ofMinutes(2);

	/**
	 * The smallest write to the child's standard input. The JDK's stream there is a
	 * BufferedOutputStream of 8192 bytes, which keeps a copy of a shorter write in a buffer nobody
	 * can overwrite, and writes a longer one straight through (measured on JDK 25: 8191 bytes left
	 * 8191 in the buffer, 8192 left none). The child reads the first line only, so the zeros after
	 * the line break are never read as part of the passphrase
	 */
	private static final int SMALLEST_WRITE = 8192;

	/** Where the work directory goes when there is a file system in memory */
	private static final Path SHARED_MEMORY = Path.of("/dev/shm");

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
			Path workDirectory = newWorkDirectory();
			try
			{
				return signInAChild(request, passphrase, workDirectory, childStart);
			}
			finally
			{
				delete(workDirectory);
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

	/**
	 * A directory only this user can enter, for the child's error output and a crash log, in memory
	 * where there is a file system for it, since a crash log can hold memory contents
	 */
	private static Path newWorkDirectory() throws IOException
	{
		String prefix = "mystic-crypt-signing-";
		if (Files.isDirectory(SHARED_MEMORY) && Files.isWritable(SHARED_MEMORY))
		{
			return Files.createTempDirectory(SHARED_MEMORY, prefix);
		}
		return Files.createTempDirectory(prefix);
	}

	private static void delete(final Path workDirectory) throws IOException
	{
		try (Stream<Path> paths = Files.walk(workDirectory))
		{
			for (Path path : paths.sorted(Comparator.reverseOrder()).toList())
			{
				Files.delete(path);
			}
		}
	}

	private static SigningAnswer signInAChild(final SigningRequest request, final char[] passphrase,
		final Path workDirectory, final ChildStart childStart)
		throws IOException, InterruptedException
	{
		Process child = childStart.start(request, workDirectory);
		try (BufferedReader output = new BufferedReader(
			new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8)))
		{
			Optional<Hardening> hardening = Hardening.parse(firstLine(child, output));
			if (hardening.isEmpty())
			{
				child.destroyForcibly();
				return new SigningAnswer(Outcome.FAILED, "the hardened child did not report its "
					+ "protection: " + errorsOf(workDirectory), Optional.empty());
			}
			Optional<String> missing = hardening.get().missingProtection();
			if (missing.isPresent())
			{
				child.getOutputStream().close();
				return new SigningAnswer(Outcome.NOT_HARDENED, missing.get(), hardening);
			}
			send(passphrase, child.getOutputStream());
			if (!child.waitFor(SIGNING_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS))
			{
				return new SigningAnswer(Outcome.FAILED, "the hardened child did not end within "
					+ SIGNING_TIMEOUT.toMinutes() + " minutes", hardening);
			}
			return answerOf(child.exitValue(), output.lines().collect(Collectors.joining("\n")),
				errorsOf(workDirectory), hardening);
		}
		finally
		{
			// waited for, so the child no longer holds a file of the work directory open when it
			// is deleted, which Windows would refuse
			child.destroyForcibly().waitFor(REPORT_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
		}
	}

	/**
	 * The first line the child writes, or null when it ends or takes longer than
	 * {@link #REPORT_TIMEOUT} without writing one; a child that takes longer is ended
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
		catch (ExecutionException failed)
		{
			throw new IOException("the report of the hardened child could not be read: "
				+ failed.getCause().getMessage(), failed.getCause());
		}
	}

	/**
	 * Writes the passphrase as one UTF-8 line and closes the child's standard input, with every
	 * byte array that held it overwritten with zeros
	 */
	private static void send(final char[] passphrase, final OutputStream standardInput)
		throws IOException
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
		}
		finally
		{
			Arrays.fill(line, (byte)0);
		}
	}

	private static String errorsOf(final Path workDirectory) throws IOException
	{
		Path errors = workDirectory.resolve(HardenedChildCommand.ERROR_OUTPUT);
		return Files.exists(errors) ? Files.readString(errors, StandardCharsets.UTF_8).strip() : "";
	}

	/**
	 * The answer for the exit code of {@code sign-openpgp}: 0 signed, 1 the key cannot sign, 2 an
	 * error before signing, {@value HardenedCli#NOT_HARDENED_EXIT_CODE} a protection missing
	 */
	private static SigningAnswer answerOf(final int exitCode, final String output,
		final String errors, final Optional<Hardening> hardening)
	{
		String reason = errors.isEmpty()
			? "sign-openpgp ended with exit code " + exitCode + " and gave no reason"
			: errors;
		return switch (exitCode)
		{
			case 0 -> new SigningAnswer(Outcome.SIGNED, output.strip(), hardening);
			case 1 -> new SigningAnswer(Outcome.REFUSED, reason, hardening);
			case HardenedCli.NOT_HARDENED_EXIT_CODE -> new SigningAnswer(Outcome.NOT_HARDENED,
				reason, hardening);
			default -> new SigningAnswer(Outcome.FAILED, reason, hardening);
		};
	}
}
