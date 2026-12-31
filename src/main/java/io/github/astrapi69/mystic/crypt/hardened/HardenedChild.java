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
package io.github.astrapi69.mystic.crypt.hardened;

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
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.ui.cli.HardenedCli;

/**
 * Runs a command of the mystic-crypt library that needs a passphrase in a hardened child process
 * (mystic-crypt-ui#1447), so the passphrase never stands in an argument, never reaches a JVM that
 * another process could attach to, and is sent only once the child has reported that it holds every
 * required protection
 */
public final class HardenedChild
{

	/** How long the child may take to start and report its protection */
	private static final Duration REPORT_TIMEOUT = Duration.ofMinutes(1);

	/**
	 * The smallest write to the child's standard input. The JDK's stream there is a
	 * BufferedOutputStream of 8192 bytes, which keeps a copy of a shorter write in a buffer nobody
	 * can overwrite, and writes a longer one straight through (measured on JDK 25: 8191 bytes left
	 * 8191 in the buffer, 8192 left none). The child reads one line for each passphrase, so the
	 * zeros after the last line break are never read as part of one
	 */
	private static final int SMALLEST_WRITE = 8192;

	/** What the library starts a remark with that does not keep a command from its work */
	private static final String REMARK = "warning: ";

	/**
	 * Starts the child, {@link HardenedChildCommand} in the application
	 */
	@FunctionalInterface
	interface ChildStart
	{

		/**
		 * Starts the child
		 *
		 * @param task
		 *            what the child is asked to do
		 * @param workDirectory
		 *            the private directory of this child
		 * @return the started child
		 * @throws IOException
		 *             if it could not be started
		 */
		Process start(ChildTask task, Path workDirectory) throws IOException;
	}

	private HardenedChild()
	{
	}

	/**
	 * Runs the command of the task
	 *
	 * @param task
	 *            what the child is asked to do
	 * @param passphrases
	 *            the passphrases the command reads, one line each and in this order, overwritten
	 *            with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the child could not be started or talked to
	 */
	public static ChildAnswer run(final ChildTask task, final char[]... passphrases)
		throws IOException
	{
		return run(task, List.of(passphrases),
			(given, workDirectory) -> HardenedChildCommand.forTask(given, workDirectory).start());
	}

	/**
	 * Runs the command of the task in the child that is started here
	 *
	 * @param task
	 *            what the child is asked to do
	 * @param passphrases
	 *            the passphrases the command reads, one line each and in this order, overwritten
	 *            with zeros before this returns
	 * @param childStart
	 *            starts the child
	 * @return how it ended
	 * @throws IOException
	 *             if the child could not be started or talked to
	 */
	static ChildAnswer run(final ChildTask task, final List<char[]> passphrases,
		final ChildStart childStart) throws IOException
	{
		try
		{
			if (passphrases.stream().anyMatch(HardenedChild::containsALineBreak))
			{
				return new ChildAnswer(Outcome.FAILED,
					"the passphrase contains a line break, and " + task.name()
						+ " reads it as one line of its standard input; it was not started",
					Optional.empty());
			}
			try (HardenedChildSession session = HardenedChildSession.open())
			{
				return runInAChild(task, passphrases, session, childStart);
			}
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new InterruptedIOException(task.name() + " was interrupted");
		}
		finally
		{
			passphrases.forEach(passphrase -> Arrays.fill(passphrase, '\0'));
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

	private static ChildAnswer runInAChild(final ChildTask task, final List<char[]> passphrases,
		final HardenedChildSession session, final ChildStart childStart)
		throws IOException, InterruptedException
	{
		Process child = session.start(task, childStart);
		try (BufferedReader output = new BufferedReader(
			new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8)))
		{
			Optional<Hardening> hardening = Hardening.parse(firstLine(child, output));
			if (hardening.isEmpty())
			{
				child.destroyForcibly();
				return new ChildAnswer(Outcome.FAILED, "the hardened child did not report its "
					+ "protection: " + errorsOf(session.workDirectory()), Optional.empty());
			}
			Optional<String> missing = hardening.get().missingProtection();
			if (missing.isPresent())
			{
				child.getOutputStream().close();
				return new ChildAnswer(Outcome.NOT_HARDENED, missing.get(), hardening);
			}
			Optional<IOException> notTaken = send(passphrases, child.getOutputStream());
			if (!child.waitFor(task.limit().toMillis(), TimeUnit.MILLISECONDS))
			{
				if (notTaken.isPresent())
				{
					throw notTaken.get();
				}
				return new ChildAnswer(Outcome.FAILED, "the hardened child did not end within "
					+ task.limit().toSeconds() + " seconds", hardening);
			}
			return child.exitValue() == 0
				? new ChildAnswer(Outcome.DONE,
					output.lines().collect(Collectors.joining("\n")).strip(), hardening,
					remarksIn(errorsOf(session.workDirectory())))
				: notDone(task, child.exitValue(), errorsOf(session.workDirectory()), hardening);
		}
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
	 * Writes each passphrase as one UTF-8 line, all of them at once, and closes the child's
	 * standard input, with every byte array that held them overwritten with zeros
	 *
	 * @return why the child did not take them, which is no failure of its own: a child that finds
	 *         the file or the key missing ends without reading its input, and its answer says so
	 * @throws CharacterCodingException
	 *             if a passphrase has no UTF-8 bytes, in which case nothing is sent
	 */
	private static Optional<IOException> send(final List<char[]> passphrases,
		final OutputStream standardInput) throws CharacterCodingException
	{
		CharsetEncoder encoder = StandardCharsets.UTF_8.newEncoder();
		int bytesPerCharacter = (int)Math.ceil(encoder.maxBytesPerChar());
		byte[] lines = new byte[Math.max(SMALLEST_WRITE, passphrases.stream()
			.mapToInt(passphrase -> passphrase.length * bytesPerCharacter + 1).sum())];
		try (standardInput)
		{
			ByteBuffer encoded = ByteBuffer.wrap(lines);
			for (char[] passphrase : passphrases)
			{
				putLine(passphrase, encoder.reset(), encoded);
			}
			standardInput.write(lines);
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
			Arrays.fill(lines, (byte)0);
		}
	}

	private static void putLine(final char[] passphrase, final CharsetEncoder encoder,
		final ByteBuffer encoded) throws CharacterCodingException
	{
		CoderResult coded = encoder.encode(CharBuffer.wrap(passphrase), encoded, true);
		if (coded.isError())
		{
			coded.throwException();
		}
		encoder.flush(encoded);
		encoded.put((byte)'\n');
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

	/** The remarks of the command among what the JVM and the C library may have written as well */
	private static List<String> remarksIn(final String errors)
	{
		return errors.lines().filter(line -> line.startsWith(REMARK))
			.map(line -> line.substring(REMARK.length())).toList();
	}

	/**
	 * The answer for an exit code that says the command did not do what it was asked to, the same
	 * ones for every OpenPGP command of the library: 1 the key or its passphrase is refused, 2 an
	 * error, {@value HardenedCli#NOT_HARDENED_EXIT_CODE} a protection missing
	 */
	private static ChildAnswer notDone(final ChildTask task, final int exitCode,
		final String errors, final Optional<Hardening> hardening)
	{
		String reason = errors.isEmpty()
			? task.name() + " ended with exit code " + exitCode + " and gave no reason"
			: errors;
		return switch (exitCode)
		{
			case 1 -> new ChildAnswer(Outcome.REFUSED, reason, hardening);
			case HardenedCli.NOT_HARDENED_EXIT_CODE -> new ChildAnswer(Outcome.NOT_HARDENED, reason,
				hardening);
			default -> new ChildAnswer(Outcome.FAILED, reason, hardening);
		};
	}
}
