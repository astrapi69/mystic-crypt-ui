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
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the X server holds at one moment, read with the tools the UI runners install (x11-utils,
 * wmctrl and xdotool): the window the window manager calls active, the ids of the windows the
 * window manager keeps in its lists on the root window, the same list with each window's place, the
 * windows directly under the root in the order the X server stacks them, and the window under the
 * pointer with what it is.
 * <p>
 * The click on a settings tab that was lost on 2026-12-11 (run 48754150222) landed on the tab of a
 * dialog that did not move, while no window of the application was active before or after it
 * (#962). Java sees only its own windows, so whether the window manager kept the focus elsewhere or
 * another X window stood over the dialog at the pointer is said only by the X server. A lost click
 * reports this scene right after the click and when the step gives up. In UI run 49770318335 a
 * window without a name, directly under the root, covered the pointer and was stacked above the
 * dialog; the root's list of windows says neither whether it was mapped nor what it belonged to,
 * which the part about the window under the pointer reads.
 */
final class XServerScene
{

	/** The commands whose output makes up the scene, each read with {@code DISPLAY} of the test */
	static final List<List<String>> COMMANDS = List.of(
		List.of("xprop", "-root", "_NET_ACTIVE_WINDOW"),
		List.of("xprop", "-root", "_NET_CLIENT_LIST", "_NET_CLIENT_LIST_STACKING"),
		List.of("wmctrl", "-l", "-G", "-p"), List.of("xwininfo", "-root", "-children"));

	/**
	 * The command that reads where the pointer is, as shell assignments; its {@code WINDOW} is the
	 * decimal id of the client window xdotool finds from the root's child that the X server reports
	 * under the pointer, searching that child's parents and then its children, or that child itself
	 * when it holds no client, or the root when the pointer is over no child
	 * ({@code xdo_get_mouse_location2} in xdotool's xdo.c)
	 */
	private static final List<String> POINTER = List.of("xdotool", "getmouselocation", "--shell");

	/** The line of {@link #POINTER}'s answer that names the window under the pointer */
	private static final Pattern WINDOW_LINE = Pattern.compile("^WINDOW=(\\d+)$",
		Pattern.MULTILINE);

	/** How long one command may take before the scene says it did not answer */
	private static final long SECONDS_PER_COMMAND = 5;

	/**
	 * How often a command is read at most while a window vanishes as it lists the windows: wmctrl
	 * lists the client windows and then reads each one's properties, and a window destroyed in
	 * between makes the X server answer BadWindow, which ends wmctrl through Xlib's default error
	 * handler (UI runs 48786185850 and 48793471549, both on a window of the 0x400000 client, whose
	 * slot each new test JVM takes over from the one before). In UI run 48802036741 all three
	 * reads, within 1.1 seconds, met such a window, the last one 0x4003e0. The scene then keeps
	 * wmctrl's last error, and the window manager's own lists of ids, which xprop reads from the
	 * root window without asking any other window, show whether it still listed a window that was
	 * gone.
	 */
	private static final int READS_WHILE_WINDOWS_VANISH = 3;

	/**
	 * The pause before a command is read again, so that the window manager has dropped a destroyed
	 * window from the list it keeps on the root window
	 */
	private static final long MILLISECONDS_BETWEEN_READS = 500;

	/** The X error a command meets when a window it listed is gone before it reads it */
	private static final String BAD_WINDOW = "BadWindow";

	private XServerScene()
	{
	}

	/**
	 * Reads the scene with the {@link #COMMANDS}, then the window under the pointer
	 *
	 * @return the output of every command, each under the command line; xwininfo lists the windows
	 *         under the root bottom-most first, the order XQueryTree gives
	 */
	static String read()
	{
		return read(COMMANDS) + "\n" + windowUnderThePointer();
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
			parts.add(partOf(command, outputOf(command)));
		}
		return String.join("\n", parts);
	}

	/**
	 * Reads where the pointer is and, when that names a window, what the window is: its place, its
	 * map state, its parent and children (xwininfo), and its class, name, type and process (xprop)
	 *
	 * @return the pointer's location under its command line, followed by the commands about the
	 *         window it names
	 */
	private static String windowUnderThePointer()
	{
		String location = outputOf(POINTER);
		String pointer = partOf(POINTER, location);
		return windowIn(location).map(window -> pointer + "\n" + read(commandsAbout(window)))
			.orElse(pointer);
	}

	/**
	 * The window an answer of {@link #POINTER} names
	 *
	 * @param location
	 *            the answer, or what kept the command from answering
	 * @return the decimal id of its {@code WINDOW} line, or nothing when it has none
	 */
	static Optional<String> windowIn(final String location)
	{
		Matcher window = WINDOW_LINE.matcher(location);
		return window.find() ? Optional.of(window.group(1)) : Optional.empty();
	}

	/**
	 * The commands that read what a window is
	 *
	 * @param window
	 *            the window's id
	 * @return xwininfo for its place, map state, parent and children, and xprop for its class,
	 *         name, type and process
	 */
	private static List<List<String>> commandsAbout(final String window)
	{
		return List.of(List.of("xwininfo", "-id", window, "-stats", "-tree"), List.of("xprop",
			"-id", window, "WM_CLASS", "WM_NAME", "_NET_WM_WINDOW_TYPE", "_NET_WM_PID"));
	}

	/**
	 * Reads one command once
	 *
	 * @param command
	 *            the program and its arguments
	 * @return its output, or what kept it from answering
	 */
	static String output(final List<String> command)
	{
		return answerOf(command).text();
	}

	private static String partOf(final List<String> command, final String output)
	{
		return "$ " + String.join(" ", command) + "\n" + output;
	}

	/**
	 * Reads a command, again while a window vanishes as it lists the windows, up to
	 * {@link #READS_WHILE_WINDOWS_VANISH} reads
	 *
	 * @param command
	 *            the program and its arguments
	 * @return the last answer, after a line that says how often the command was read when it was
	 *         read more than once
	 */
	private static String outputOf(final List<String> command)
	{
		Answer answer = answerOf(command);
		int reads = 1;
		while (answer.aWindowVanished() && reads < READS_WHILE_WINDOWS_VANISH
			&& pausedBeforeReadingAgain())
		{
			answer = answerOf(command);
			reads++;
		}
		return reads == 1
			? answer.text()
			: "read " + reads + " times, a window vanished while it was listed\n" + answer.text();
	}

	private static boolean pausedBeforeReadingAgain()
	{
		try
		{
			Thread.sleep(MILLISECONDS_BETWEEN_READS);
			return true;
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private static Answer answerOf(final List<String> command)
	{
		try
		{
			Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
			if (!process.waitFor(SECONDS_PER_COMMAND, TimeUnit.SECONDS))
			{
				process.destroyForcibly();
				return new Answer("no answer within " + SECONDS_PER_COMMAND + " seconds", false);
			}
			String output = new String(process.getInputStream().readAllBytes(),
				StandardCharsets.UTF_8).strip();
			if (process.exitValue() == 0)
			{
				return new Answer(output, false);
			}
			return new Answer("exit code " + process.exitValue() + ": " + output,
				output.contains(BAD_WINDOW));
		}
		catch (IOException notStarted)
		{
			return new Answer("could not run: " + notStarted.getMessage(), false);
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			return new Answer("interrupted while waiting", false);
		}
	}

	/**
	 * What one read of a command gave
	 *
	 * @param text
	 *            its output, or what kept it from answering
	 * @param aWindowVanished
	 *            whether it failed because a window it listed was gone before it read it
	 */
	private record Answer(String text, boolean aWindowVanished) {
	}
}
