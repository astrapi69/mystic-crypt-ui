/**
 * The MIT License
 *
 * Copyright (C) 2027 Asterios Raptis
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

import java.awt.Rectangle;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The order in which "Move to Screen" numbers the screens
 */
class DesktopScreensTest
{

	private static final Rectangle LEFT = new Rectangle(-1920, 0, 1920, 1080);

	private static final Rectangle MIDDLE = new Rectangle(0, 0, 2560, 1440);

	private static final Rectangle BELOW_MIDDLE = new Rectangle(0, 1440, 1920, 1080);

	private static final Rectangle RIGHT = new Rectangle(2560, 200, 1680, 1050);

	static Stream<Arguments> desks()
	{
		return Stream.of(Arguments.of("one screen", List.of(MIDDLE), List.of(MIDDLE)),
			Arguments.of("the main screen first, one to its left", List.of(MIDDLE, LEFT),
				List.of(LEFT, MIDDLE)),
			Arguments.of("three screens, the right one first", List.of(RIGHT, MIDDLE, LEFT),
				List.of(LEFT, MIDDLE, RIGHT)),
			Arguments.of("one below the other", List.of(BELOW_MIDDLE, MIDDLE),
				List.of(MIDDLE, BELOW_MIDDLE)),
			Arguments.of("a projector that shows the picture of the main screen",
				List.of(MIDDLE, new Rectangle(MIDDLE), RIGHT), List.of(MIDDLE, RIGHT)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("desks")
	void screens_areNumberedFromLeftToRight(final String desk, final List<Rectangle> screens,
		final List<Rectangle> expected)
	{
		assertEquals(expected, DesktopScreens.fromLeftToRight(screens, Function.identity()), desk);
	}

}
