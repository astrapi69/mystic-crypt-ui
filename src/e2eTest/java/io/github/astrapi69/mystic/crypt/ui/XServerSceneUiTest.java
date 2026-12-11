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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

/**
 * The X server's view a lost click reports (#962) is only worth something if its tools answer on
 * the display the UI tests run on; a scene of three "could not run" lines would read as a report
 * and say nothing. Read on the test's own display, every command answers.
 */
@EnabledOnOs(value = OS.LINUX, disabledReason = "the scene is read with X11 tools, which the Linux UI runners install")
class XServerSceneUiTest
{

	@Test
	@DisplayName("every tool of the X server scene answers on the test's display")
	void everyToolOfTheScene_answers()
	{
		String scene = XServerScene.read();

		assertEquals(XServerScene.COMMANDS.size(),
			scene.lines().filter(line -> line.startsWith("$ ")).count(),
			"one part per command: " + scene);
		for (String failure : List.of("could not run", "no answer within", "exit code ",
			"interrupted while waiting"))
		{
			assertFalse(scene.contains(failure), "a tool did not answer: " + scene);
		}
		assertTrue(scene.contains("_NET_ACTIVE_WINDOW"), "xprop names the active window: " + scene);
		assertTrue(scene.contains("Root window id"), "xwininfo lists the root's windows: " + scene);
	}

	@Test
	@DisplayName("a command that cannot be started is named in the scene instead of failing it")
	void aCommandThatCannotBeStarted_isNamed()
	{
		String scene = XServerScene.read(List.of(List.of("no-such-tool-962")));

		assertTrue(scene.startsWith("$ no-such-tool-962\ncould not run: "), scene);
	}
}
