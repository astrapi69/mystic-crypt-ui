/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.awt.AWTException;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.UIManager;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.exception.WaitTimedOutError;

/**
 * What a window looks like on the screen (TC-0181 and TC-0182, #1427): the pixels of the X display
 * where the window stands, and the components in it the active look would draw with another class
 * than the one they have. Such a component was made before the look was switched and not told of
 * it, which is what a mixed look is.
 */
final class PaintedLook
{

	/** The classes a look makes for its own parts, such as the arrow of a combo box */
	private static final String PARTS_OF_A_LOOK = "javax.swing.plaf.";
	private static final int PERCENT = 100;
	private static final int HALF = 50;
	private static final int MIDDLE_OF_THE_BRIGHTNESS = 128;

	private PaintedLook()
	{
	}

	/** The share of each colour in a picture, the most frequent one and how much of it is dark */
	private record Painted(int mostFrequent, long percentOfIt, long percentDark) {
	}

	/**
	 * Reads a window from the screen once it is painted: once the background of the look's panels
	 * is the most frequent colour of the window and covers more than half of it, or after the wait
	 * of the smoke, whatever it shows by then
	 *
	 * @param window
	 *            the window, which is showing and covered by no other
	 * @return what was found, as one line
	 */
	static String of(final Window window)
	{
		int background = GuiActionRunner
			.execute(() -> UIManager.getColor("Panel.background").getRGB() & 0xffffff);
		Painted[] last = new Painted[1];
		try
		{
			SwingSteps.waitUntil("the window is painted in the background of its look", () -> {
				last[0] = read(window);
				return last[0].mostFrequent() == background && last[0].percentOfIt() > HALF;
			});
		}
		catch (WaitTimedOutError notPainted)
		{
			// the line says what the window shows instead, and the test compares it
		}
		return String.format(
			"painted %06x on %d percent, the look's background %06x, dark %d percent, "
				+ "components of another look %s",
			last[0].mostFrequent(), last[0].percentOfIt(), background, last[0].percentDark(),
			componentsOfAnotherLook(window));
	}

	private static Painted read(final Window window)
	{
		BufferedImage picture = pictureOf(GuiActionRunner.execute(() -> window.getBounds()));
		Map<Integer, Long> pixels = new HashMap<>();
		long dark = 0;
		for (int x = 0; x < picture.getWidth(); x++)
		{
			for (int y = 0; y < picture.getHeight(); y++)
			{
				Color colour = new Color(picture.getRGB(x, y));
				pixels.merge(colour.getRGB() & 0xffffff, 1L, Long::sum);
				dark += isDark(colour) ? 1 : 0;
			}
		}
		long all = (long)picture.getWidth() * picture.getHeight();
		Map.Entry<Integer, Long> mostFrequent = pixels.entrySet().stream()
			.max(Map.Entry.comparingByValue()).orElseThrow();
		return new Painted(mostFrequent.getKey(), mostFrequent.getValue() * PERCENT / all,
			dark * PERCENT / all);
	}

	private static BufferedImage pictureOf(final Rectangle bounds)
	{
		try
		{
			return new java.awt.Robot().createScreenCapture(bounds);
		}
		catch (AWTException noRobot)
		{
			throw new IllegalStateException("the screen could not be read", noRobot);
		}
	}

	/** Whether a colour is nearer to black than to white, by the brightness of ITU-R BT.601 */
	private static boolean isDark(final Color colour)
	{
		return (299 * colour.getRed() + 587 * colour.getGreen() + 114 * colour.getBlue())
			/ 1000 < MIDDLE_OF_THE_BRIGHTNESS;
	}

	private static String componentsOfAnotherLook(final Window window)
	{
		TreeSet<String> found = new TreeSet<>();
		int looked = GuiActionRunner.execute(() -> collect(window, found));
		return (found.isEmpty() ? "none" : String.join(", ", found)) + " of " + looked;
	}

	/** Every component under this one, the entries of the menus included, shown or not */
	private static int collect(final Component component, final TreeSet<String> found)
	{
		int looked = 0;
		if (component instanceof JComponent swing && swing.getUI() != null
			&& !swing.getClass().getName().startsWith(PARTS_OF_A_LOOK))
		{
			looked = 1;
			String has = swing.getUI().getClass().getName();
			String wouldHave = UIManager.getUI(swing).getClass().getName();
			if (!has.equals(wouldHave))
			{
				found.add(
					swing.getClass().getName() + " drawn by " + has + " and not by " + wouldHave);
			}
		}
		List<Component> children = component instanceof JMenu menu
			? List.of(menu.getMenuComponents())
			: component instanceof Container container
				? List.of(container.getComponents())
				: List.of();
		for (Component child : children)
		{
			looked += collect(child, found);
		}
		return looked;
	}
}
