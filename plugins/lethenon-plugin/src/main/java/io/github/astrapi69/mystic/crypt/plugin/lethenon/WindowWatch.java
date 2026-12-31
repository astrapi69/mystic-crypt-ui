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

import java.awt.Component;
import java.util.Arrays;

import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;

/**
 * Tells when a window comes back to the front after another one was there, in which the person may
 * have changed what this one shows (#921), and when it is closed, which minimising it is not
 */
final class WindowWatch extends InternalFrameAdapter
{

	private final Runnable whenItIsBack;

	private final Runnable whenItIsClosed;

	private boolean wasBehind;

	/**
	 * Instantiates a new {@link WindowWatch}
	 *
	 * @param whenItIsBack
	 *            told each time the window comes back
	 */
	WindowWatch(final Runnable whenItIsBack)
	{
		this(whenItIsBack, () -> {
		});
	}

	/**
	 * Instantiates a new {@link WindowWatch}
	 *
	 * @param whenItIsBack
	 *            told each time the window comes back
	 * @param whenItIsClosed
	 *            told when the window is closed
	 */
	WindowWatch(final Runnable whenItIsBack, final Runnable whenItIsClosed)
	{
		this.whenItIsBack = whenItIsBack;
		this.whenItIsClosed = whenItIsClosed;
	}

	/**
	 * Watches the window a component is in. Asked again for the same window, as each time it is
	 * restored after it was minimised, it goes on watching it once
	 *
	 * @param component
	 *            the component; nothing is watched while it is in no window
	 */
	void watchTheWindowOf(final Component component)
	{
		JInternalFrame window = (JInternalFrame)SwingUtilities
			.getAncestorOfClass(JInternalFrame.class, component);
		if (window != null
			&& Arrays.stream(window.getInternalFrameListeners()).noneMatch(this::equals))
		{
			window.addInternalFrameListener(this);
		}
	}

	@Override
	public void internalFrameDeactivated(final InternalFrameEvent event)
	{
		wasBehind = true;
	}

	@Override
	public void internalFrameActivated(final InternalFrameEvent event)
	{
		if (wasBehind)
		{
			wasBehind = false;
			whenItIsBack.run();
		}
	}

	@Override
	public void internalFrameClosed(final InternalFrameEvent event)
	{
		whenItIsClosed.run();
	}
}
