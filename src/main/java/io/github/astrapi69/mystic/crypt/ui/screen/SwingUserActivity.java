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

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.time.Duration;

import javax.swing.Timer;

import io.github.astrapi69.mystic.crypt.lock.UserActivity;

/**
 * What the user does in the Swing windows of this application.
 * <p>
 * WHAT COUNTS AS ACTIVITY is defined here and read from one place, rather than per panel: a key
 * press, a mouse button, a mouse wheel or a mouse move anywhere in this application's windows,
 * observed on the shared event queue. A panel that forgets to report itself cannot make the
 * application think its user has left, and a panel added later needs no wiring at all.
 * <p>
 * Deliberately NOT counted: the timer's own ticks and the repaints they cause. A clock that resets
 * the clock never fires - which is the failure mode that makes an idle timeout look like it works
 * while it protects nothing.
 */
public final class SwingUserActivity implements UserActivity
{

	private static final long ACTIVITY_EVENT_MASK = AWTEvent.KEY_EVENT_MASK
		| AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK
		| AWTEvent.MOUSE_WHEEL_EVENT_MASK;

	/** Kept so {@link #stop()} can take it off the shared toolkit again */
	private AWTEventListener listener;

	private Timer timer;

	/** Watches nothing until {@link #watch(Runnable, Duration, Runnable)} */
	public SwingUserActivity()
	{
	}

	@Override
	public void watch(final Runnable somethingWasDone, final Duration interval,
		final Runnable check)
	{
		stop();
		listener = event -> somethingWasDone.run();
		Toolkit.getDefaultToolkit().addAWTEventListener(listener, ACTIVITY_EVENT_MASK);
		timer = new Timer(Math.toIntExact(interval.toMillis()), event -> check.run());
		timer.start();
	}

	@Override
	public void stop()
	{
		if (timer != null)
		{
			timer.stop();
			timer = null;
		}
		Toolkit.getDefaultToolkit().removeAWTEventListener(listener);
		listener = null;
	}
}
