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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * The lines the scenarios write for the test outside the application's JVM, one per fact:
 * {@code SEEN} with the scenario and what it saw, {@code FAIL} with the scenario and why it could
 * not go on, and {@code END} with how the application is ended, as the last line before it is. Each
 * line is written at once, so a JVM that dies leaves every line before it. The agent reports what
 * it saw; whether that is right is the test's to judge.
 */
final class SmokeReport
{

	private final Path file;

	SmokeReport(final Path file)
	{
		this.file = file;
	}

	void seen(final String scenario, final String what)
	{
		write("SEEN " + scenario + " " + what);
	}

	void failed(final String scenario, final Throwable cause)
	{
		write("FAIL " + scenario + " " + cause.getClass().getName() + ": "
			+ String.valueOf(cause.getMessage()).replace('\n', ' '));
	}

	void end(final String how)
	{
		write("END " + how);
	}

	private void write(final String line)
	{
		try
		{
			Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.SYNC);
		}
		catch (IOException exception)
		{
			throw new UncheckedIOException("the release smoke could not write to " + file,
				exception);
		}
	}
}
