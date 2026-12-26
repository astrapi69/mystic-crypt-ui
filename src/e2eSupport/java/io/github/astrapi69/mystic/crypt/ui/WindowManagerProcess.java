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
package io.github.astrapi69.mystic.crypt.ui;

import static java.lang.foreign.ValueLayout.JAVA_INT;

import java.io.IOException;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * The fluxbox that manages the windows of this display, for a test that has to meet it at a certain
 * point of its work: it can be held there and told to go on
 */
final class WindowManagerProcess
{

	/** {@code SIGCONT} of {@code <signal.h>} on Linux */
	private static final int CONTINUE = 18;

	/** {@code SIGSTOP} of {@code <signal.h>} on Linux */
	private static final int STOP = 19;

	private static final String NAME = "fluxbox";

	private static final MethodHandle KILL = Linker.nativeLinker().downcallHandle(
		Linker.nativeLinker().defaultLookup().find("kill").orElseThrow(),
		FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT));

	private final int pid;

	private WindowManagerProcess(final long pid)
	{
		this.pid = Math.toIntExact(pid);
	}

	/**
	 * The window manager of the display that {@code DISPLAY} names
	 *
	 * @return its process
	 * @throws IllegalStateException
	 *             if none runs there
	 */
	static WindowManagerProcess ofThisDisplay()
	{
		return ProcessHandle.allProcesses().filter(WindowManagerProcess::isOfThisDisplay)
			.map(process -> new WindowManagerProcess(process.pid())).findFirst()
			.orElseThrow(() -> new IllegalStateException(
				"no " + NAME + " runs with DISPLAY=" + System.getenv("DISPLAY")));
	}

	private static boolean isOfThisDisplay(final ProcessHandle process)
	{
		Path entry = Path.of("/proc", String.valueOf(process.pid()));
		try
		{
			return NAME.equals(Files.readString(entry.resolve("comm")).strip())
				&& Arrays
					.asList(new String(Files.readAllBytes(entry.resolve("environ")),
						StandardCharsets.UTF_8).split("\0"))
					.contains("DISPLAY=" + System.getenv("DISPLAY"));
		}
		catch (IOException endedOrOfAnotherUser)
		{
			return false;
		}
	}

	/** Holds the window manager where it is, until {@link #goOn()} */
	void hold()
	{
		signal(STOP);
	}

	/** Lets the window manager go on */
	void goOn()
	{
		signal(CONTINUE);
	}

	private void signal(final int number)
	{
		int refused;
		try
		{
			refused = (int)KILL.invokeExact(pid, number);
		}
		catch (Throwable failed)
		{
			throw new IllegalStateException("kill could not be called", failed);
		}
		if (refused != 0)
		{
			throw new IllegalStateException(
				"signal " + number + " did not reach the " + NAME + " with the id " + pid);
		}
	}
}
