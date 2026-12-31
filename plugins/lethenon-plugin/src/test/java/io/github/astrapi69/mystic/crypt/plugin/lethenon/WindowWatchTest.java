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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.beans.PropertyVetoException;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JInternalFrame;
import javax.swing.JLabel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link WindowWatch}: a window that reads the vault again each time it comes back to the front,
 * and lets go of it when it is closed
 */
class WindowWatchTest
{

	private final AtomicInteger told = new AtomicInteger();

	private final AtomicInteger closed = new AtomicInteger();

	private final WindowWatch windowWatch = new WindowWatch(told::incrementAndGet,
		closed::incrementAndGet);

	@Test
	@DisplayName("it tells each time the window comes back, and watches a restored window once, not once more")
	void aWindow_isWatchedOnce()
	{
		JInternalFrame window = new JInternalFrame();
		JLabel label = new JLabel();
		window.add(label);

		windowWatch.watchTheWindowOf(label);
		windowWatch.watchTheWindowOf(label);

		assertEquals(1,
			Arrays.stream(window.getInternalFrameListeners()).filter(windowWatch::equals).count());
		Windows.anotherWasInFrontOf(window);
		Windows.anotherWasInFrontOf(window);
		assertEquals(2, told.get());
	}

	@Test
	@DisplayName("it tells that the window was closed, which minimising it is not")
	void aWindowThatIsClosed_isTold() throws PropertyVetoException
	{
		JInternalFrame window = new JInternalFrame();
		JLabel label = new JLabel();
		window.add(label);
		windowWatch.watchTheWindowOf(label);

		window.setIcon(true);
		window.setIcon(false);
		assertEquals(0, closed.get());

		window.dispose();
		assertEquals(1, closed.get());
	}

	@Test
	@DisplayName("a component in no window is not watched")
	void aComponentInNoWindow_isNotWatched()
	{
		windowWatch.watchTheWindowOf(new JLabel());

		assertEquals(0, told.get());
	}
}
