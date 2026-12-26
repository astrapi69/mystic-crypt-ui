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

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.assertj.swing.timing.Pause;

/**
 * Windows that are gone and that the window manager still keeps (#962).
 * <p>
 * While fluxbox 1.3.7 moves a new window into its frame it listens to nothing about that window
 * ({@code FbWinFrame::setClientWindow}). A window that ends in that moment, a file dialog that
 * lives for some milliseconds or the last window of a test JVM, stays in its list for good, with an
 * empty frame. The next test JVM gives its windows the same ids. When one of them has the id of a
 * kept window, fluxbox brings the old frame to the front and leaves the new window directly under
 * the root, where it is never shown; hiding and showing it changes nothing. Measured on 2026-12-26:
 * of 47 windows with the id of a kept one, none was shown.
 */
final class DeadWindows
{

	private static final Pattern WINDOW_ID = Pattern.compile("0x[0-9a-f]+");

	private static final int MILLIS_TO_READ_THE_END = 200;

	private static final int MILLIS_BETWEEN_READS = 20;

	private static final long OFF_TIMEOUT_MILLIS = 5000;

	private DeadWindows()
	{
	}

	/**
	 * The windows the window manager lists and the X server does not know
	 *
	 * @return their ids, as {@code _NET_CLIENT_LIST} names them
	 */
	static List<String> listed()
	{
		List<String> dead = new ArrayList<>();
		Matcher id = WINDOW_ID
			.matcher(XServerScene.output(List.of("xprop", "-root", "_NET_CLIENT_LIST")));
		while (id.find())
		{
			if (XServerScene.output(List.of("xprop", "-id", id.group(), "WM_STATE"))
				.contains("BadWindow"))
			{
				dead.add(id.group());
			}
		}
		return dead;
	}

	/**
	 * Takes the windows that are gone off the window manager's list, with the event it missed, and
	 * writes how many there were to the test output
	 *
	 * @return the ids of the windows taken off
	 * @throws AssertionError
	 *             if the window manager still keeps one of them afterwards
	 */
	static List<String> takeOffTheList()
	{
		if (listed().isEmpty())
		{
			return List.of();
		}
		// a window that ended just now is gone before the window manager has read that
		Pause.pause(MILLIS_TO_READ_THE_END);
		List<String> dead = listed();
		if (!dead.isEmpty())
		{
			try (XConnection connection = new XConnection())
			{
				dead.forEach(id -> connection.sayThatItIsGone(Long.decode(id)));
			}
			requireOff(dead);
			System.out.println("[962 dead windows] " + dead
				+ " were gone and still on the window manager's list; they are off it now");
		}
		return dead;
	}

	private static void requireOff(final List<String> dead)
	{
		long deadline = System.currentTimeMillis() + OFF_TIMEOUT_MILLIS;
		List<String> kept = listed();
		while (kept.stream().anyMatch(dead::contains) && System.currentTimeMillis() < deadline)
		{
			Pause.pause(MILLIS_BETWEEN_READS);
			kept = listed();
		}
		if (kept.stream().anyMatch(dead::contains))
		{
			throw new AssertionError("the window manager keeps the windows " + kept
				+ ", which are gone, after it was told so (#962)");
		}
	}
}
