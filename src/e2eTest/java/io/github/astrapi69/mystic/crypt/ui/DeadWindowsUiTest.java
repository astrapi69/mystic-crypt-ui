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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTException;
import java.awt.Robot;
import java.time.Duration;
import java.util.List;

import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.RegisterExtension;

/**
 * A test starts without the windows that ended and that the window manager still keeps (#962). An
 * extension runs before the preparation of {@link AbstractUiTest}, so each test here finds a dead
 * window on the list as a test JVM before it can leave one
 */
class DeadWindowsUiTest extends AbstractUiTest
{

	/**
	 * How many windows are shown at most until one is kept. Measured on 2026-12-26: 151 of 160
	 * were, and 48 of 80 with twice as many busy processes as processors
	 */
	private static final int WINDOWS = 50;

	private static final Duration LIMIT = Duration.ofSeconds(5);

	private static String kept;

	@RegisterExtension
	static final BeforeEachCallback A_WINDOW_IS_KEPT = context -> kept = keepADeadWindow();

	@Test
	@DisplayName("a test starts without a window that is gone and still on the window manager's list (#962)")
	void aTestStartsWithoutADeadWindowOnTheList()
	{
		assertEquals(List.of(), DeadWindows.listed(),
			"the window manager still keeps the window " + kept + ", which is gone");
	}

	@Test
	@DisplayName("a new window with the id of a window that is gone is put into a frame (#962)")
	void aWindowWithTheIdOfADeadOneIsFramed()
	{
		try (XConnection next = new XConnection())
		{
			String id = "0x" + Long.toHexString(next.showAWindow());
			assertEquals(kept, id, "the next connection gives its first window another id");
			assertTrue(isFramedInTime(id), "the window " + id + ", whose id a dead window had, "
				+ "stands directly under the root and is not shown");
		}
	}

	@Test
	@DisplayName("a window that is there stays on the window manager's list (#962)")
	void aWindowThatIsThereStaysOnTheList()
	{
		try (XConnection living = new XConnection())
		{
			String id = "0x" + Long.toHexString(living.showAWindow());
			assertTrue(isFramedInTime(id), "the window " + id + " is not put into a frame");

			assertEquals(List.of(), DeadWindows.takeOffTheList(), "no window is gone");

			assertTrue(WindowManagement.isFramed(id),
				"the window " + id + " is there and was taken out of its frame");
		}
	}

	@Test
	@DisplayName("a window manager that is held and that nobody lets go on frames a new window all the same (#962)")
	void aHeldWindowManagerGoesOnByItself()
	{
		WindowManagerProcess windowManager = WindowManagerProcess.ofThisDisplay();
		windowManager.hold();
		try (XConnection living = new XConnection())
		{
			String id = "0x" + Long.toHexString(living.showAWindow());

			assertTrue(isFramedInTime(id), "the window manager is still held after " + LIMIT
				+ ": the window " + id + " is not put into a frame");
		}
		finally
		{
			windowManager.goOn();
		}
	}

	private static boolean isFramedInTime(final String id)
	{
		long deadline = System.nanoTime() + LIMIT.toNanos();
		boolean framed = WindowManagement.isFramed(id);
		while (!framed && System.nanoTime() < deadline)
		{
			Pause.pause(50);
			framed = WindowManagement.isFramed(id);
		}
		return framed;
	}

	/**
	 * Ends windows while they are put into a frame, until the window manager keeps one. Swing opens
	 * its own two connections first, the second one for a Robot, so that they do not take over the
	 * range of ids this window came from
	 *
	 * @return the id of the window that is kept
	 * @throws AWTException
	 *             if Swing cannot connect to the display
	 */
	private static String keepADeadWindow() throws AWTException
	{
		new Robot();
		WindowManagerProcess windowManager = WindowManagerProcess.ofThisDisplay();
		List<String> dead = DeadWindows.listed();
		for (int shown = 0; dead.isEmpty() && shown < WINDOWS; shown++)
		{
			XConnection connection = new XConnection();
			connection.showAWindow();
			connection.closeWhileFramed(windowManager, LIMIT);
			// what the window manager still has to read about the end of the window
			Pause.pause(100);
			dead = DeadWindows.listed();
		}
		if (dead.isEmpty())
		{
			throw new AssertionError("the window manager kept none of " + WINDOWS
				+ " windows that ended while it framed them");
		}
		return dead.getFirst();
	}
}
