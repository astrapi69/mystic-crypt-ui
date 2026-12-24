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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The X server's view a lost click reports (#962) is only worth something if its tools answer on
 * the display the UI tests run on; a scene of three "could not run" lines would read as a report
 * and say nothing. Read on the test's own display, every command answers. An answer can be the X
 * server's BadWindow for a window the window manager still listed (UI run 48802036741): that is
 * part of the scene, which the window manager's own list beside it explains.
 */
@EnabledOnOs(value = OS.LINUX, disabledReason = "the scene is read with X11 tools, which the Linux UI runners install")
class XServerSceneUiTest
{

	/**
	 * The parts the window under the pointer adds to the scene: xdotool's pointer location, and
	 * xwininfo and xprop on the window it names
	 */
	private static final int PARTS_OF_THE_WINDOW_UNDER_THE_POINTER = 3;

	@Test
	@DisplayName("every tool of the X server scene answers on the test's display")
	void everyToolOfTheScene_answers()
	{
		String scene = XServerScene.read();

		List<String> parts = List.of(scene.split("\n(?=\\$ )"));
		assertEquals(XServerScene.COMMANDS.size() + PARTS_OF_THE_WINDOW_UNDER_THE_POINTER,
			parts.size(), "one part per command: " + scene);
		for (String part : parts)
		{
			for (String failure : List.of("could not run", "no answer within",
				"interrupted while waiting"))
			{
				assertFalse(part.contains(failure), "a tool did not answer: " + scene);
			}
			assertTrue(!part.contains("exit code ") || part.contains("BadWindow"),
				"a tool failed with another error than the X server's answer that a window it listed"
					+ " is gone: " + scene);
		}
		assertTrue(scene.contains("_NET_ACTIVE_WINDOW(WINDOW)"),
			"xprop names the active window: " + scene);
		assertTrue(scene.contains("_NET_CLIENT_LIST(WINDOW)"),
			"xprop names the window manager's list of windows: " + scene);
		assertTrue(scene.contains("Root window id"), "xwininfo lists the root's windows: " + scene);
		assertTrue(scene.contains("$ xdotool getmouselocation --shell\n"),
			"xdotool reads where the pointer is: " + scene);
		assertTrue(scene.contains("\nWINDOW="),
			"xdotool names the window under the pointer: " + scene);
		String windowInfo = partStartingWith(parts, "$ xwininfo -id ");
		assertTrue(windowInfo.contains("Map State:"),
			"xwininfo says whether the window under the pointer is mapped: " + scene);
		assertTrue(windowInfo.contains("Parent window id"),
			"xwininfo names the parent of the window under the pointer: " + scene);
		assertTrue(partStartingWith(parts, "$ xprop -id ").contains("WM_CLASS"),
			"xprop reads the class of the window under the pointer: " + scene);
	}

	private static String partStartingWith(final List<String> parts, final String commandLine)
	{
		return parts.stream().filter(part -> part.startsWith(commandLine)).findFirst().orElse("");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failingReads")
	@DisplayName("a command that met a vanishing window is read again, at most three times, and the scene says so")
	void aCommandThatMetAVanishingWindow_isReadAgain(final String failure, final int failingReads,
		final int exitCode, final String error, final int expectedReads,
		final String expectedAnswer, @TempDir final Path directory) throws IOException
	{
		Path reads = directory.resolve("reads");
		List<String> command = List.of("sh", "-c",
			"echo read >> \"$1\"; if [ $(wc -l < \"$1\") -le " + failingReads
				+ " ]; then echo \"$2\"; exit " + exitCode + "; fi; echo listed",
			"sh", reads.toString(), error);

		String scene = XServerScene.read(List.of(command));

		assertEquals(expectedReads, Files.readAllLines(reads).size(), scene);
		assertEquals("$ " + String.join(" ", command) + "\n" + expectedAnswer, scene);
	}

	private static Stream<Arguments> failingReads()
	{
		String badWindow = "X Error of failed request:  BadWindow (invalid Window parameter)";
		String noClientList = "Cannot get client list properties.";
		return Stream.of(
			Arguments.of("a window vanished during the first read", 1, 1, badWindow, 2,
				"read 2 times, a window vanished while it was listed\nlisted"),
			Arguments.of("a window vanished during every read", 9, 1, badWindow, 3,
				"read 3 times, a window vanished while it was listed\nexit code 1: " + badWindow),
			Arguments.of("another error is not read again", 9, 2, noClientList, 1,
				"exit code 2: " + noClientList));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("pointerLocations")
	@DisplayName("the window under the pointer is the decimal id of xdotool's WINDOW line, and nothing without one")
	void theWindowUnderThePointer_isTheWindowLine(final String answer, final String location,
		final Optional<String> expectedWindow)
	{
		assertEquals(expectedWindow, XServerScene.windowIn(location));
	}

	private static Stream<Arguments> pointerLocations()
	{
		return Stream.of(
			Arguments.of("an answer of one read", "X=884\nY=431\nSCREEN=0\nWINDOW=2254239",
				Optional.of("2254239")),
			Arguments.of("an answer read again while a window vanished",
				"read 2 times, a window vanished while it was listed\nX=884\nY=431\nSCREEN=0\nWINDOW=1308",
				Optional.of("1308")),
			Arguments.of("a WINDOW line without an id", "X=884\nY=431\nSCREEN=0\nWINDOW=",
				Optional.empty()),
			Arguments.of("an error of the X server",
				"exit code 1: X Error of failed request:  BadWindow (invalid Window parameter)",
				Optional.empty()),
			Arguments.of("xdotool is not installed",
				"could not run: Cannot run program \"xdotool\": error=2, No such file or directory",
				Optional.empty()));
	}

	@Test
	@DisplayName("a command that cannot be started is named in the scene instead of failing it")
	void aCommandThatCannotBeStarted_isNamed()
	{
		String scene = XServerScene.read(List.of(List.of("no-such-tool-962")));

		assertTrue(scene.startsWith("$ no-such-tool-962\ncould not run: "), scene);
	}
}
