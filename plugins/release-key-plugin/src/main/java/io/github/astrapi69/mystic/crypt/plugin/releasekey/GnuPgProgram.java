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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * The gpg of this computer, for the one thing it does here: it takes a file of keys, into a GnuPG
 * home made for a trial, or into the home the user named and after the user said so. It is given
 * the home, the file, and never a passphrase
 */
final class GnuPgProgram
{

	/** Longer than an import on a slow medium takes, and an end to waiting for one that hangs */
	private static final long TIMEOUT_SECONDS = 60;

	private final String gpg;

	private final String gpgconf;

	/** The programs as the path of the system finds them */
	GnuPgProgram()
	{
		this("gpg", "gpgconf");
	}

	/**
	 * The programs with the given names
	 *
	 * @param gpg
	 *            the program that imports
	 * @param gpgconf
	 *            the program that stops what an import started
	 */
	GnuPgProgram(final String gpg, final String gpgconf)
	{
		this.gpg = gpg;
		this.gpgconf = gpgconf;
	}

	/**
	 * What gpg said about an import
	 *
	 * @param taken
	 *            whether it took the file
	 * @param said
	 *            its own words
	 */
	record ImportAnswer(boolean taken, String said) {
	}

	/**
	 * Lets gpg import a file into a home, without a question to anybody
	 *
	 * @param home
	 *            the home
	 * @param file
	 *            the file with the keys
	 * @return what gpg said, or empty when there is no gpg on this computer
	 * @throws IOException
	 *             if gpg does not end or its answer cannot be read
	 */
	Optional<ImportAnswer> importInto(final Path home, final Path file) throws IOException
	{
		return run(List.of(gpg, "--homedir", home.toString(), "--batch", "--no-tty", "--import",
			file.toString()));
	}

	/**
	 * Stops the agent an import started for the home, which would go on running without it
	 *
	 * @param home
	 *            the home
	 * @throws IOException
	 *             if the program does not end
	 */
	void stopTheAgentOf(final Path home) throws IOException
	{
		run(List.of(gpgconf, "--homedir", home.toString(), "--kill", "gpg-agent"));
	}

	/**
	 * Runs a program with its words going into a file: the agent gpg starts keeps the streams of
	 * its parent open, so reading a pipe to its end would wait for the agent
	 */
	private static Optional<ImportAnswer> run(final List<String> command) throws IOException
	{
		Path words = Files.createTempFile("release-key-gpg-", ".txt");
		try
		{
			ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true)
				.redirectOutput(words.toFile());
			builder.environment().remove("GNUPGHOME");
			Process process;
			try
			{
				process = builder.start();
			}
			catch (IOException notThere)
			{
				return Optional.empty();
			}
			process.getOutputStream().close();
			return Optional.of(new ImportAnswer(exitCodeOf(process, command.getFirst()) == 0,
				new String(Files.readAllBytes(words), StandardCharsets.UTF_8).strip()));
		}
		finally
		{
			Files.deleteIfExists(words);
		}
	}

	private static int exitCodeOf(final Process process, final String program) throws IOException
	{
		try
		{
			if (process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS))
			{
				return process.exitValue();
			}
			throw new IOException(
				String.format(ReleaseKeyMessages.getString("releasekey.copy.trial.gpg.hangs",
					"%s did not end within %d seconds"), program, TIMEOUT_SECONDS));
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw (IOException)new InterruptedIOException(program + " was interrupted")
				.initCause(interrupted);
		}
		finally
		{
			process.destroyForcibly();
		}
	}
}
