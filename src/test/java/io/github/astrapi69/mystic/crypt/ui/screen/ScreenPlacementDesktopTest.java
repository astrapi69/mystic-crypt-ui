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

import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How {@link ScreenPlacement} tells a Wayland desktop from its environment; needs no display
 */
class ScreenPlacementDesktopTest
{

	static Stream<Arguments> environments()
	{
		return Stream.of(
			Arguments.of("GNOME on Wayland",
				Map.of("WAYLAND_DISPLAY", "wayland-0", "DISPLAY", ":0", "XDG_SESSION_TYPE",
					"wayland"),
				true),
			Arguments.of("a second Wayland display", Map.of("WAYLAND_DISPLAY", "wayland-1"), true),
			Arguments.of("an X11 desktop", Map.of("DISPLAY", ":0", "XDG_SESSION_TYPE", "x11"),
				false),
			Arguments.of("WAYLAND_DISPLAY empty", Map.of("WAYLAND_DISPLAY", "", "DISPLAY", ":0"),
				false),
			Arguments.of("WAYLAND_DISPLAY blank", Map.of("WAYLAND_DISPLAY", "  ", "DISPLAY", ":0"),
				false),
			Arguments.of("no desktop variables at all", Map.of(), false));
	}

	@ParameterizedTest(name = "{0}: under Wayland {2}")
	@MethodSource("environments")
	void runsUnderWayland_whenWaylandDisplayNamesADisplay(final String desktop,
		final Map<String, String> environment, final boolean expected)
	{
		assertEquals(expected, ScreenPlacement.runsUnderWayland(environment), desktop);
	}

}
