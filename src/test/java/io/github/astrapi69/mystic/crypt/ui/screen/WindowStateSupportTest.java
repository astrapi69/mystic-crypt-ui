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
package io.github.astrapi69.mystic.crypt.ui.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Frame;
import java.awt.Rectangle;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * What the Window items of the View menu do and where a restored window goes. The case behind it: a
 * window that is a normal window as big as the second screen, which a window manager cannot restore
 * to anything smaller
 */
class WindowStateSupportTest
{

	private static final Rectangle FIRST_SCREEN = new Rectangle(0, 0, 1920, 1040);

	private static final Rectangle SECOND_SCREEN = new Rectangle(1920, 30, 2560, 1410);

	@Test
	@DisplayName("a window that fills the second screen is restored to 80 percent of it, centred there")
	void aWindowFillingTheSecondScreen_isRestoredSmallerAndStaysOnThatScreen()
	{
		Rectangle restored = WindowStateSupport.restoredBounds(SECOND_SCREEN, SECOND_SCREEN);

		assertEquals(new Rectangle(1920 + 256, 30 + 141, 2048, 1128), restored);
	}

	@Test
	@DisplayName("a window of unknown bounds is restored to 80 percent of the screen, centred")
	void aWindowOfUnknownBounds_isRestoredToTheDefaultSize()
	{
		Rectangle restored = WindowStateSupport.restoredBounds(null, FIRST_SCREEN);

		assertEquals(new Rectangle(192, 104, 1536, 832), restored);
	}

	@Test
	@DisplayName("bounds that do not fill the screen are kept")
	void boundsThatDoNotFillTheScreen_areKept()
	{
		Rectangle bounds = new Rectangle(300, 200, 1000, 700);

		assertEquals(bounds, WindowStateSupport.restoredBounds(bounds, FIRST_SCREEN));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("restored bounds always lie inside the usable area")
	@CsvSource(delimiter = '|', value = {
			"larger than the screen in width only | 3000 | 500 | 0 | 0 | 0 | 0 | 1920 | 500",
			"larger than the screen in height only | 800 | 2000 | 0 | 0 | 0 | 0 | 800 | 1040",
			"sticking out to the right | 1000 | 700 | 1500 | 100 | 920 | 100 | 1000 | 700",
			"sticking out at the bottom | 1000 | 700 | 100 | 900 | 100 | 340 | 1000 | 700",
			"left of the screen | 1000 | 700 | -400 | 100 | 0 | 100 | 1000 | 700",
			"above the screen | 1000 | 700 | 100 | -50 | 100 | 0 | 1000 | 700" })
	void restoredBounds_lieInsideTheUsableArea(final String description, final int width,
		final int height, final int x, final int y, final int expectedX, final int expectedY,
		final int expectedWidth, final int expectedHeight)
	{
		Rectangle restored = WindowStateSupport.restoredBounds(new Rectangle(x, y, width, height),
			FIRST_SCREEN);

		assertEquals(new Rectangle(expectedX, expectedY, expectedWidth, expectedHeight), restored,
			description);
		assertTrue(FIRST_SCREEN.contains(restored), description);
	}

	@ParameterizedTest(name = "{0} x {1} on a 1000 x 1000 screen fills it: {2}")
	@DisplayName("a window fills the usable area from 95 percent of both its width and its height")
	@CsvSource({ "1000, 1000, true", "950, 950, true", "949, 1000, false", "1000, 949, false",
			"1200, 1200, true", "0, 0, false" })
	void fillsUsableArea_decidesAtNinetyFivePercent(final int width, final int height,
		final boolean expected)
	{
		Rectangle screen = new Rectangle(0, 0, 1000, 1000);

		assertEquals(expected,
			WindowStateSupport.fillsUsableArea(new Rectangle(0, 0, width, height), screen));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a window moved to the other screen keeps its size and its distance from the corner, as far as that screen has room")
	@CsvSource(delimiter = '|', value = {
			"a window with room there | 100 | 80 | 900 | 700 | 2020 | 110 | 900 | 700",
			"a window that fills its own screen | 0 | 0 | 1920 | 1040 | 2176 | 171 | 2048 | 1128",
			"a window half off its own screen | -400 | 50 | 900 | 700 | 1920 | 80 | 900 | 700",
			"a window maximized on another screen before | 4000 | 50 | 900 | 700 | 3580 | 80 | 900 | 700" })
	void boundsOnTheOtherScreen_keepSizeAndPlace(final String description, final int x, final int y,
		final int width, final int height, final int expectedX, final int expectedY,
		final int expectedWidth, final int expectedHeight)
	{
		Rectangle moved = WindowStateSupport.boundsOnTheOtherScreen(
			new Rectangle(x, y, width, height), FIRST_SCREEN, SECOND_SCREEN);

		assertEquals(new Rectangle(expectedX, expectedY, expectedWidth, expectedHeight), moved,
			description);
		assertTrue(SECOND_SCREEN.contains(moved), description);
	}

	@Test
	@DisplayName("a window larger than the other screen is made to fit there")
	void aWindowLargerThanTheOtherScreen_isMadeToFit()
	{
		Rectangle moved = WindowStateSupport.boundsOnTheOtherScreen(
			new Rectangle(2000, 100, 1000, 1300), SECOND_SCREEN, FIRST_SCREEN);

		assertEquals(new Rectangle(80, 0, 1000, 1040), moved);
	}

	@Test
	@DisplayName("a window of unknown bounds gets 80 percent of the other screen, centred there")
	void aWindowOfUnknownBounds_getsTheDefaultSizeOnTheOtherScreen()
	{
		assertEquals(new Rectangle(2176, 171, 2048, 1128),
			WindowStateSupport.boundsOnTheOtherScreen(null, FIRST_SCREEN, SECOND_SCREEN));
	}

	@Test
	@DisplayName("no bounds do not fill the usable area")
	void noBounds_doNotFillTheUsableArea()
	{
		assertFalse(WindowStateSupport.fillsUsableArea(null, FIRST_SCREEN));
	}

	@ParameterizedTest(name = "state {0}: maximize {1}, minimize {2}")
	@DisplayName("Maximize and Minimize are offered only where they change something")
	@CsvSource({ "0, true, true", "1, true, false", "6, false, true", "7, false, false",
			"2, true, true", "4, true, true" })
	void maximizeAndMinimize_areOfferedWhereTheyChangeSomething(final int state,
		final boolean canMaximize, final boolean canMinimize)
	{
		assertEquals(canMaximize, WindowStateSupport.canMaximize(state));
		assertEquals(canMinimize, WindowStateSupport.canMinimize(state));
	}

	@ParameterizedTest(name = "state {0}, bounds fill the screen {1}: restore {2}")
	@DisplayName("Restore is offered for a maximized or iconified window and for one that fills its screen")
	@CsvSource({ "0, false, false", "0, true, true", "6, false, true", "1, false, true",
			"7, false, true", "2, false, false" })
	void restore_isOfferedForAWindowThatCanBeRestored(final int state, final boolean fills,
		final boolean expected)
	{
		Rectangle bounds = fills ? FIRST_SCREEN : new Rectangle(100, 100, 800, 600);

		assertEquals(expected, WindowStateSupport.canRestore(state, bounds, FIRST_SCREEN));
	}

	@Test
	@DisplayName("the states keep what else was set and drop what does not go with them")
	void theStates_keepWhatElseWasSet()
	{
		assertEquals(Frame.MAXIMIZED_BOTH, WindowStateSupport.maximizedState(Frame.NORMAL));
		assertEquals(Frame.MAXIMIZED_BOTH, WindowStateSupport.maximizedState(Frame.ICONIFIED),
			"maximizing leaves the iconified state");
		assertEquals(Frame.ICONIFIED, WindowStateSupport.iconifiedState(Frame.NORMAL));
		assertEquals(Frame.ICONIFIED | Frame.MAXIMIZED_BOTH,
			WindowStateSupport.iconifiedState(Frame.MAXIMIZED_BOTH),
			"a maximized window comes back maximized");
		assertEquals(Frame.NORMAL, WindowStateSupport.restoredState());
	}

}
