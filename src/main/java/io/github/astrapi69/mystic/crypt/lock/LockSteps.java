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

import java.util.logging.Level;

import lombok.extern.java.Log;

/**
 * Runs the steps of a lock, each of them whatever became of the ones before it.
 * <p>
 * Locking calls code of others on its way: a plugin that drops what it holds, a window that is
 * closed. When that code fails, its failure is recorded and the lock goes on, because a lock that
 * stops half-way calls itself a lock and is none.
 */
@Log
public final class LockSteps
{

	private LockSteps()
	{
	}

	/**
	 * Runs every step in the given order. A step that fails is logged and the next one runs. Errors
	 * count as failures too: a window whose plugin is gone fails with a
	 * {@link NoClassDefFoundError}, which is no exception
	 *
	 * @param steps
	 *            the steps of the lock
	 */
	public static void runEach(final Runnable... steps)
	{
		for (Runnable step : steps)
		{
			try
			{
				step.run();
			}
			catch (RuntimeException | Error failed)
			{
				log.log(Level.SEVERE, "a step of the lock failed, the lock goes on", failed);
			}
		}
	}
}
