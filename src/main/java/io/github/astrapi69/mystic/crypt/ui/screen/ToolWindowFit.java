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
package io.github.astrapi69.mystic.crypt.ui.screen;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.FocusEvent;
import java.util.function.Predicate;

import javax.swing.BorderFactory;
import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Keeps every tool window within the desktop it opens on (#1427). A tool window is packed, so it is
 * as large as its content wants to be, and on a small screen its lower part, buttons included, lay
 * outside the application's window. Here a window that is larger than the desktop gets the size of
 * the desktop, and content that has less room than it needs gets scroll bars.
 * <p>
 * It is done where a window arrives on the desktop, so it holds for every plugin without the plugin
 * doing anything.
 */
public final class ToolWindowFit extends ContainerAdapter
{

	/** One for all desktops: the toolkit keeps a listener it already has only once */
	private static final AWTEventListener TAB_KEY = ToolWindowFit::showWhatTheTabKeyReached;

	/** The windows that are left as they are */
	private final Predicate<JInternalFrame> leftAlone;

	private ToolWindowFit(final Predicate<JInternalFrame> leftAlone)
	{
		this.leftAlone = leftAlone;
	}

	/**
	 * Fits every window that arrives on the desktop from now on. A second call for the same desktop
	 * changes nothing.
	 *
	 * @param desktop
	 *            the desktop
	 * @param leftAlone
	 *            says which windows are left as they are
	 */
	public static void installOn(final JDesktopPane desktop,
		final Predicate<JInternalFrame> leftAlone)
	{
		for (Object listener : desktop.getContainerListeners())
		{
			if (listener instanceof ToolWindowFit)
			{
				return;
			}
		}
		desktop.addContainerListener(new ToolWindowFit(leftAlone));
		Toolkit.getDefaultToolkit().addAWTEventListener(TAB_KEY, AWTEvent.FOCUS_EVENT_MASK);
	}

	@Override
	public void componentAdded(final ContainerEvent event)
	{
		if (event.getChild()instanceof JInternalFrame window && !leftAlone.test(window))
		{
			fit(window, event.getContainer());
		}
	}

	private static void fit(final JInternalFrame window, final Container desktop)
	{
		JScrollPane scrollPane = scrolling(window);
		if (SwingUtilities.getWindowAncestor(desktop) != null)
		{
			SwingUtilities.getWindowAncestor(desktop).validate();
		}
		if (desktop.getWidth() == 0 || desktop.getHeight() == 0)
		{
			return;
		}
		window.setBounds(boundsWithin(desktop.getSize(), window.getBounds(),
			new Dimension(scrollPane.getVerticalScrollBar().getPreferredSize().width,
				scrollPane.getHorizontalScrollBar().getPreferredSize().height)));
	}

	/**
	 * The place and size of a window on a desktop: as wanted where it fits, otherwise moved and
	 * then cut to the desktop. A window that is cut in one direction gets the thickness of the
	 * scroll bar it now shows in the other one, so that a single scroll bar does not bring the
	 * second along.
	 *
	 * @param desktop
	 *            the size of the desktop
	 * @param wanted
	 *            the place and size the window asks for
	 * @param scrollBars
	 *            the width of a vertical and the height of a horizontal scroll bar
	 * @return the place and size, within the desktop
	 */
	static Rectangle boundsWithin(final Dimension desktop, final Rectangle wanted,
		final Dimension scrollBars)
	{
		int width = wanted.width + (desktop.height < wanted.height ? scrollBars.width : 0);
		int height = wanted.height + (desktop.width < wanted.width ? scrollBars.height : 0);
		width = Math.min(width, desktop.width);
		height = Math.min(height, desktop.height);
		return new Rectangle(Math.clamp(wanted.x, 0, desktop.width - width),
			Math.clamp(wanted.y, 0, desktop.height - height), width, height);
	}

	/** Puts the content of the window into a scroll pane, once */
	private static JScrollPane scrolling(final JInternalFrame window)
	{
		if (window.getContentPane()instanceof ScrollingContent already)
		{
			return already.scrollPane;
		}
		ScrollingContent content = new ScrollingContent(window.getContentPane());
		window.setContentPane(content);
		return content.scrollPane;
	}

	/**
	 * Scrolls to the control the tab key moved to. A click needs none of this, its target is
	 * visible, and scrolling between press and release would move the target away from the mouse.
	 */
	static void showWhatTheTabKeyReached(final AWTEvent event)
	{
		if (!(event instanceof FocusEvent focus) || focus.getID() != FocusEvent.FOCUS_GAINED
			|| !isTraversal(focus.getCause()))
		{
			return;
		}
		Component target = focus.getComponent();
		for (Component each = target; each != null; each = each.getParent())
		{
			if (each instanceof JScrollPane)
			{
				if (each.getParent() instanceof ScrollingContent)
				{
					break;
				}
				target = each;
			}
		}
		if (SwingUtilities.getAncestorOfClass(RoomForContent.class,
			target)instanceof RoomForContent room)
		{
			room.scrollRectToVisible(
				SwingUtilities.convertRectangle(target.getParent(), target.getBounds(), room));
		}
	}

	private static boolean isTraversal(final FocusEvent.Cause cause)
	{
		return switch (cause)
		{
			case TRAVERSAL, TRAVERSAL_UP, TRAVERSAL_DOWN, TRAVERSAL_FORWARD, TRAVERSAL_BACKWARD -> true;
			default -> false;
		};
	}

	/** The content pane of a fitted window: a scroll pane around the content pane it had before */
	private static final class ScrollingContent extends JPanel
	{

		private static final long serialVersionUID = 1L;

		private final JScrollPane scrollPane;

		private ScrollingContent(final Container content)
		{
			super(new BorderLayout());
			scrollPane = new JScrollPane(new RoomForContent(content));
			scrollPane.setBorder(BorderFactory.createEmptyBorder());
			add(scrollPane, BorderLayout.CENTER);
		}
	}

	/**
	 * Gives the content the room of the window while that is at least what the content needs, and
	 * what it needs otherwise
	 */
	private static final class RoomForContent extends JPanel implements Scrollable
	{

		private static final long serialVersionUID = 1L;

		private static final int UNIT = 16;

		private RoomForContent(final Container content)
		{
			super(new BorderLayout());
			add(content, BorderLayout.CENTER);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(final Rectangle visible, final int orientation,
			final int direction)
		{
			return UNIT;
		}

		@Override
		public int getScrollableBlockIncrement(final Rectangle visible, final int orientation,
			final int direction)
		{
			return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return getParent()instanceof JViewport viewport
				&& getMinimumSize().width <= viewport.getWidth();
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return getParent()instanceof JViewport viewport
				&& getMinimumSize().height <= viewport.getHeight();
		}
	}
}
