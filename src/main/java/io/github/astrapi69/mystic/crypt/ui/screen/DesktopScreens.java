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

import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The screens of the desk in the order a menu numbers them: from left to right, and from top to
 * bottom where two begin at the same edge. The order of the JDK is that of the graphics card, which
 * says nothing to somebody who looks at the desk.
 */
final class DesktopScreens
{

	private DesktopScreens()
	{
	}

	/**
	 * The screens there are now; one plugged in or taken away later changes the answer
	 *
	 * @return the screens, never empty
	 */
	static List<GraphicsConfiguration> fromLeftToRight()
	{
		List<GraphicsConfiguration> screens = Arrays
			.stream(GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
			.map(GraphicsDevice::getDefaultConfiguration).toList();
		return fromLeftToRight(screens, GraphicsConfiguration::getBounds);
	}

	/**
	 * Puts the given screens into the order of the menu. Screens that show the same picture have
	 * the same bounds, and a window cannot be moved from the one to the other, so they count once.
	 *
	 * @param <T>
	 *            the type of a screen
	 * @param screens
	 *            the screens in any order
	 * @param boundsOf
	 *            gives the bounds of a screen on the desk
	 * @return the screens from left to right
	 */
	static <T> List<T> fromLeftToRight(final Collection<T> screens,
		final Function<T, Rectangle> boundsOf)
	{
		Map<Rectangle, T> oneForEachPicture = new LinkedHashMap<>();
		screens.forEach(screen -> oneForEachPicture.putIfAbsent(boundsOf.apply(screen), screen));
		return oneForEachPicture
			.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator
				.comparingInt((Rectangle bounds) -> bounds.x).thenComparingInt(bounds -> bounds.y)))
			.map(Map.Entry::getValue).toList();
	}

}
