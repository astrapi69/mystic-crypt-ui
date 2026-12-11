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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * What the X server holds at one moment, read with the tools the UI runners install (x11-utils and
 * wmctrl): the window the window manager calls active, the window manager's list of windows with
 * their places, and the windows directly under the root in the order the X server stacks them.
 * <p>
 * The click on a settings tab that was lost on 2026-12-11 (run 48754150222) landed on the tab of a
 * dialog that did not move, while no window of the application was active before or after it
 * (#962). Java sees only its own windows, so whether the window manager kept the focus elsewhere or
 * another X window stood over the dialog at the pointer is said only by the X server. A lost click
 * reports this scene right after the click and when the step gives up.
 */
final class XServerScene
{

	/** The commands whose output makes up the scene, each read with {@code DISPLAY} of the test */
	static final List<List<String>> COMMANDS = List.of(
		List.of("xprop", "-root", "_NET_ACTIVE_WINDOW"), List.of("wmctrl", "-l", "-G", "-p"),
		List.of("xwininfo", "-root", "-children"));

	/** How long one command may take before the scene says it did not answer */
	private static final long SECONDS_PER_COMMAND = 5;

	private XServerScene()
	{
	}

	/**
	 * Reads the scene with the {@link #COMMANDS}
	 *
	 * @return the output of every command, each under the command line; xwininfo lists the windows
	 *         under the root bottom-most first, the order XQueryTree gives
	 */
	static String read()
	{
		return read(COMMANDS);
	}

	/**
	 * Reads the scene with the given commands
	 *
	 * @param commands
	 *            the commands, each a program and its arguments
	 * @return the output of every command, each under the command line, or what kept it from
	 *         answering
	 */
	static String read(final List<List<String>> commands)
	{
		List<String> parts = new ArrayList<>();
		for (List<String> command : commands)
		{
			parts.add("$ " + String.join(" ", command) + "\n" + outputOf(command));
		}
		return String.join("\n", parts);
	}

	private static String outputOf(final List<String> command)
	{
		try
		{
			Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
			if (!process.waitFor(SECONDS_PER_COMMAND, TimeUnit.SECONDS))
			{
				process.destroyForcibly();
				return "no answer within " + SECONDS_PER_COMMAND + " seconds";
			}
			String output = new String(process.getInputStream().readAllBytes(),
				StandardCharsets.UTF_8).strip();
			return process.exitValue() == 0
				? output
				: "exit code " + process.exitValue() + ": " + output;
		}
		catch (IOException notStarted)
		{
			return "could not run: " + notStarted.getMessage();
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			return "interrupted while waiting";
		}
	}
}
