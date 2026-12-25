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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;

import picocli.CommandLine;

/**
 * How the hardened child's command line ends when its JVM runs out of memory (mystic-crypt-ui#1447)
 */
class HardenedCliTest
{

	/** A command that ends with the exit code it is given, or runs out of memory without one */
	@CommandLine.Command(name = "sign")
	static class SigningCommand implements Callable<Integer>
	{
		@CommandLine.Option(names = "--exit")
		Integer exitCode;

		@Override
		public Integer call()
		{
			if (exitCode == null)
			{
				throw new OutOfMemoryError("Java heap space");
			}
			return exitCode;
		}
	}

	@Test
	void aChildThatRunsOutOfMemoryFailsAndIsNotReadAsARefusedPassphrase()
	{
		ByteArrayOutputStream errors = new ByteArrayOutputStream();
		PrintStream originalErr = System.err;
		int exitCode;
		try
		{
			System.setErr(new PrintStream(errors, true, StandardCharsets.UTF_8));
			exitCode = HardenedCli.run(new CommandLine(new SigningCommand()));
		}
		finally
		{
			System.setErr(originalErr);
		}

		String error = errors.toString(StandardCharsets.UTF_8);
		assertEquals(2, exitCode, error);
		assertTrue(error.startsWith("error: ") && error.contains("out of memory"), error);
	}

	@Test
	void theExitCodeOfTheCommandIsPassedOn()
	{
		assertEquals(1, HardenedCli.run(new CommandLine(new SigningCommand()), "--exit", "1"));
	}
}
