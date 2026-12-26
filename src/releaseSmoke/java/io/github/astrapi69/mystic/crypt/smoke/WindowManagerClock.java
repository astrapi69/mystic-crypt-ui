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
package io.github.astrapi69.mystic.crypt.smoke;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the time current that fluxbox, the window manager of the test display, knows (#962).
 * <p>
 * Fluxbox asks a Java window to take the keyboard focus ({@code WM_TAKE_FOCUS}) with the time of
 * the last event that carried one, and Java passes that time on to the X server, as ICCCM 4.1.7
 * asks for. When the last window of an application closes, fluxbox moves the focus to the desktop
 * with the server's own time. A window that opens before another event with a time arrives is then
 * asked with a time from before that change, the X server ignores the request, and no window is
 * active: measured on 2026-12-26 with {@code xtrace} on fluxbox 1.3.7. A person who moves the mouse
 * makes such events all the time, a test display without a person makes none. So a property of the
 * root window is written again and again while the application runs, which is such an event.
 * <p>
 * It gives no window the focus and changes nothing the application reads.
 */
final class WindowManagerClock implements AutoCloseable
{

	private static final String PROPERTY = "_MYSTIC_CRYPT_UI_SMOKE_CLOCK";
	private static final List<String> TICK = List.of("xprop", "-root", "-format", PROPERTY, "32c",
		"-set", PROPERTY, "1");
	private static final long PAUSE_MILLIS = 20;
	private static final long TICK_SECONDS = 30;

	private final Thread ticking;
	private volatile boolean closed;
	private volatile IllegalStateException failure;

	private WindowManagerClock()
	{
		ticking = new Thread(this::tickUntilClosed, "window manager clock");
		ticking.setDaemon(true);
	}

	/**
	 * Writes the property once, so that a display without {@code xprop} fails here, and goes on
	 * writing it until the clock is closed
	 *
	 * @return the clock
	 * @throws IOException
	 *             when {@code xprop} cannot be started
	 * @throws InterruptedException
	 *             when the wait for {@code xprop} is interrupted
	 */
	static WindowManagerClock start() throws IOException, InterruptedException
	{
		tick();
		WindowManagerClock clock = new WindowManagerClock();
		clock.ticking.start();
		return clock;
	}

	private void tickUntilClosed()
	{
		try
		{
			while (!closed)
			{
				tick();
				Thread.sleep(PAUSE_MILLIS);
			}
		}
		catch (IOException | InterruptedException stopped)
		{
			failure = new IllegalStateException("the window manager clock stopped", stopped);
		}
		catch (IllegalStateException failed)
		{
			failure = failed;
		}
	}

	private static void tick() throws IOException, InterruptedException
	{
		Process xprop = new ProcessBuilder(TICK).redirectErrorStream(true).start();
		if (!xprop.waitFor(TICK_SECONDS, TimeUnit.SECONDS))
		{
			xprop.destroyForcibly();
			throw new IllegalStateException(
				"xprop did not end within " + TICK_SECONDS + " seconds");
		}
		if (xprop.exitValue() != 0)
		{
			throw new IllegalStateException(
				String.join(" ", TICK) + " exited with " + xprop.exitValue() + ": "
					+ new String(xprop.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
		}
	}

	/**
	 * Stops the clock
	 *
	 * @throws IllegalStateException
	 *             when it had stopped before, so that what ran meanwhile ran without it
	 */
	@Override
	public void close()
	{
		closed = true;
		try
		{
			ticking.join(TimeUnit.SECONDS.toMillis(TICK_SECONDS));
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
		}
		if (failure != null)
		{
			throw failure;
		}
	}
}
