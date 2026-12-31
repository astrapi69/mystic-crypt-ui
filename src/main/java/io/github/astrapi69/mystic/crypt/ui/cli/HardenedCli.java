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
package io.github.astrapi69.mystic.crypt.ui.cli;

import java.util.List;
import java.util.Optional;

import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.hardened.ProcessHardening;
import picocli.CommandLine;

/**
 * The command line of the hardened child (mystic-crypt-ui#1447): it hardens the process first,
 * writes what it measured as the first line of standard output, and refuses with
 * {@value #NOT_HARDENED_EXIT_CODE} before it reads anything when a required protection is missing.
 * Otherwise it runs the library's commands only, without loading a plugin, since a plugin is code
 * that would run next to the passphrase
 */
public final class HardenedCli
{

	/** The system property that makes {@code --cli} the hardened child's command line */
	public static final String HARDENED_PROPERTY = "mystic.crypt.ui.cli.hardened";

	/** The exit code of a child that refuses because a required protection is missing */
	public static final int NOT_HARDENED_EXIT_CODE = 3;

	private HardenedCli()
	{
	}

	/**
	 * Whether this JVM was started as the hardened child
	 *
	 * @return true if {@value #HARDENED_PROPERTY} is {@code true}
	 */
	public static boolean isRequested()
	{
		return Boolean.getBoolean(HARDENED_PROPERTY);
	}

	/**
	 * Hardens this process, reports it and runs the command when every required protection holds
	 *
	 * @param args
	 *            the command and its options
	 * @return the command's exit code, or {@value #NOT_HARDENED_EXIT_CODE} when a required
	 *         protection is missing
	 */
	public static int execute(final String... args)
	{
		Hardening hardening = ProcessHardening.applyToThisProcess();
		System.out.println(hardening.toReportLine());
		System.out.flush();
		Optional<String> missing = hardening.missingProtection();
		if (missing.isPresent())
		{
			System.err.println(
				"error: " + missing.get() + "; the command was not run and no passphrase was read");
			return NOT_HARDENED_EXIT_CODE;
		}
		return run(MysticCryptUiCli.newCommandLine(List.of()), args);
	}

	/**
	 * Runs the command. A JVM that runs out of memory ends as a failure with an error line: the
	 * error would otherwise end the JVM with 1, the answer of a refused passphrase
	 *
	 * @param commandLine
	 *            the command line to run
	 * @param args
	 *            the command and its options
	 * @return the command's exit code, or 2 when the memory was not enough
	 */
	static int run(final CommandLine commandLine, final String... args)
	{
		try
		{
			return commandLine.execute(args);
		}
		catch (OutOfMemoryError outOfMemory)
		{
			System.err.println("error: the hardened child ran out of memory ("
				+ outOfMemory.getMessage()
				+ "); a key protected with Argon2 needs as much memory as its protection names");
			return CommandLine.ExitCode.USAGE;
		}
	}
}
