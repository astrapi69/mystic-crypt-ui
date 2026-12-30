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
package io.github.astrapi69.mystic.crypt.lock;

import java.time.Duration;

/**
 * Tells {@link IdleLockWatchdog} what the user does and when to check. The watchdog itself knows no
 * window toolkit, so the lock works the same under another user interface (#1436).
 */
public interface UserActivity
{

	/**
	 * Starts to watch the user
	 *
	 * @param somethingWasDone
	 *            called each time the user does something in one of the application's windows
	 * @param interval
	 *            how long to wait between two checks, and before the first one
	 * @param check
	 *            called after each interval until {@link #stop()}; it can lock the workspace and
	 *            show a dialog, so it is called where the user interface may be changed. What it
	 *            causes is not something the user did
	 */
	void watch(Runnable somethingWasDone, Duration interval, Runnable check);

	/** Stops to watch: neither of the two is called again */
	void stop();
}
