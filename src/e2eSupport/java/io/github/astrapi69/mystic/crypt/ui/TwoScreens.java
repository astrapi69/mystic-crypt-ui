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

import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Gives a test class a desk with two screens side by side (#1427).
 * <p>
 * The display of the tests is one Xvfb screen. RandR can declare parts of it as monitors, and that
 * is what the window system of the JDK reads: the left half becomes the first screen, the right
 * half the second one, and the second is lower than the first so that a window sized for the wrong
 * one shows. It is done before the JVM of the class loads its window system and taken back after
 * the class, because the next class gets the same display.
 * <p>
 * Only on a display of the build's own: on the desktop of a person this would tear their screens
 * apart, so a run that was asked to use it ({@code make test-e2e-demo}) leaves the class out and
 * says so.
 */
final class TwoScreens implements BeforeAllCallback, AfterAllCallback
{

	/** Declares that the class runs on two screens */
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.TYPE)
	@ExtendWith(TwoScreens.class)
	@interface OnTwoScreens {
	}

	private static final String FIRST = "first-screen";

	private static final String SECOND = "second-screen";

	/** The name of the one output an Xvfb has */
	private static final String XVFB_OUTPUT = "screen";

	/** How much lower than the first screen the second one is, in pixels */
	private static final int LOWER_BY = 200;

	/** The one monitor of an Xvfb as xrandr lists it: 0: +screen 1920/508x1200/317+0+0 screen */
	private static final Pattern THE_XVFB_SCREEN = Pattern
		.compile("0: \\+\\S+ (?<width>\\d+)/\\d+x(?<height>\\d+)/\\d+\\+0\\+0\\s+" + XVFB_OUTPUT);

	/** The bounds of the first screen, the default one */
	static Rectangle first()
	{
		return screens().get(0);
	}

	/** The bounds of the second screen, to the right of the first */
	static Rectangle second()
	{
		return screens().get(1);
	}

	@Override
	public void beforeAll(final ExtensionContext context) throws Exception
	{
		Assumptions.assumeFalse(isTheDesktopOfAPerson(),
			"the run uses the current display (E2E_USE_CURRENT_DISPLAY=1), whose screens are left alone");
		String monitors = xrandr("--listmonitors");
		if (!isOneXvfbScreen(monitors))
		{
			throw new AssertionError(
				"two screens are made only of the one screen of an Xvfb, and the display has:\n"
					+ monitors);
		}
		Matcher screen = THE_XVFB_SCREEN.matcher(monitors);
		screen.find();
		int width = Integer.parseInt(screen.group("width")) / 2;
		int height = Integer.parseInt(screen.group("height"));
		Rectangle first = new Rectangle(0, 0, width, height);
		Rectangle second = new Rectangle(width, 0, width, height - LOWER_BY);
		xrandr("--setmonitor", FIRST, geometry(first), XVFB_OUTPUT);
		xrandr("--setmonitor", SECOND, geometry(second), "none");
		tellTheWindowManager("--primary");
		if (!List.of(first, second).equals(screens()))
		{
			throw new AssertionError("the JDK sees the screens " + screens() + " and not " + first
				+ " and " + second + ":\n" + xrandr("--listmonitors"));
		}
	}

	@Override
	public void afterAll(final ExtensionContext context) throws Exception
	{
		if (isTheDesktopOfAPerson() || !xrandr("--listmonitors").contains(FIRST))
		{
			return;
		}
		xrandr("--delmonitor", SECOND);
		xrandr("--delmonitor", FIRST);
		tellTheWindowManager("--noprimary");
		String monitors = xrandr("--listmonitors");
		if (!isOneXvfbScreen(monitors))
		{
			throw new AssertionError(
				"the next class needs the one screen back, and the display has:\n" + monitors);
		}
	}

	/**
	 * A monitor that is declared or taken back sends no event the window manager listens to, so it
	 * would go on maximizing over both screens (measured with fluxbox 1.3.7). Making the output the
	 * primary one, or no longer, does send one, and fluxbox then reads the monitors again
	 */
	private static void tellTheWindowManager(final String primaryOption)
		throws IOException, InterruptedException
	{
		xrandr("--output", XVFB_OUTPUT, primaryOption);
	}

	private static boolean isOneXvfbScreen(final String monitors)
	{
		return monitors.lines().count() == 2 && THE_XVFB_SCREEN.matcher(monitors).find();
	}

	private static boolean isTheDesktopOfAPerson()
	{
		return "1".equals(System.getenv("E2E_USE_CURRENT_DISPLAY"))
			&& System.getenv("E2E_HARNESS_XVFB_PID") == null;
	}

	private static List<Rectangle> screens()
	{
		return Arrays.stream(GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
			.map(GraphicsDevice::getDefaultConfiguration).map(GraphicsConfiguration::getBounds)
			.toList();
	}

	/** Width, height and place the way xrandr takes them; the millimetres are of no account */
	private static String geometry(final Rectangle bounds)
	{
		return bounds.width + "/" + bounds.width / 4 + "x" + bounds.height + "/" + bounds.height / 4
			+ "+" + bounds.x + "+" + bounds.y;
	}

	private static Process start(final List<String> command)
	{
		try
		{
			return new ProcessBuilder(command).redirectErrorStream(true).start();
		}
		catch (IOException cannotStart)
		{
			throw new AssertionError(
				"xrandr does not start, and without it there is no second screen. On Debian and"
					+ " Ubuntu it is in the package x11-xserver-utils",
				cannotStart);
		}
	}

	private static String xrandr(final String... arguments) throws IOException, InterruptedException
	{
		List<String> command = new ArrayList<>(List.of("xrandr"));
		command.addAll(List.of(arguments));
		Process process = start(command);
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		if (process.waitFor() != 0)
		{
			throw new AssertionError(
				command + " ended with " + process.exitValue() + ": " + output);
		}
		return output;
	}
}
