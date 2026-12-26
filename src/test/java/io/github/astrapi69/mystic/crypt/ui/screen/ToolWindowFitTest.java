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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;

import javax.swing.JButton;
import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A tool window stays within the desktop it opens on, and what does not fit is reached by scrolling
 * (#1427)
 */
class ToolWindowFitTest
{

	private static final Dimension DESKTOP = new Dimension(1364, 638);

	@ParameterizedTest(name = "{0}")
	@CsvSource({ //
			"smaller than the desktop, 20, 10, 600, 400, 20, 10, 600, 400",
			"as large as the desktop, 0, 0, 1364, 638, 0, 0, 1364, 638",
			"one pixel too high, 0, 0, 600, 639, 0, 0, 610, 638",
			"one pixel too wide, 0, 0, 1365, 400, 0, 0, 1364, 412",
			"too high and nearly as wide, 0, 0, 1360, 900, 0, 0, 1364, 638",
			"too high and too wide, 0, 0, 2000, 2000, 0, 0, 1364, 638",
			"placed so that it hangs out, 1000, 500, 600, 400, 764, 238, 600, 400",
			"placed above and left of the desktop, -5, -7, 600, 400, 0, 0, 600, 400" })
	@DisplayName("a window gets a place and a size within the desktop")
	void boundsWithin_staysInTheDesktop(String window, int x, int y, int width, int height,
		int fittedX, int fittedY, int fittedWidth, int fittedHeight)
	{
		assertEquals(new Rectangle(fittedX, fittedY, fittedWidth, fittedHeight), ToolWindowFit
			.boundsWithin(DESKTOP, new Rectangle(x, y, width, height), new Dimension(10, 12)));
	}

	@Test
	@DisplayName("a window higher than the desktop gets the desktop's height and scrolls to the rest")
	void aWindowTooHigh_scrolls_whenItArrivesOnTheDesktop() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			JButton last = new JButton("last");
			JInternalFrame window = packed(needing(500, 900, last));

			desktop.add(window);
			layOut(desktop);

			assertEquals(DESKTOP.height, window.getHeight());
			JScrollPane scrollPane = scrollPaneOf(window);
			assertTrue(scrollPane.getVerticalScrollBar().isVisible(), "no vertical scroll bar");
			assertFalse(scrollPane.getHorizontalScrollBar().isVisible(),
				"the vertical scroll bar brought a horizontal one along");
			assertEquals(900, scrollPane.getViewport().getView().getHeight());
			assertFalse(isInView(last), "the last button is below the visible part");
		});
	}

	@Test
	@DisplayName("a window that fits keeps its place and size, and its content fills it")
	void aWindowThatFits_isNotChanged() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			JPanel content = needing(300, 200, new JButton("last"));
			JInternalFrame window = packed(content);
			window.setLocation(40, 30);
			Rectangle before = window.getBounds();

			desktop.add(window);
			layOut(desktop);

			assertEquals(before, window.getBounds());
			assertEquals(new Dimension(300, 200), content.getSize());
			window.setSize(before.width + 100, before.height + 50);
			layOut(desktop);
			assertEquals(new Dimension(400, 250), content.getSize());
		});
	}

	@Test
	@DisplayName("a window made smaller than its content afterwards scrolls")
	void aWindowThatFits_scrolls_whenItIsMadeSmaller() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			JInternalFrame window = packed(needing(300, 200, new JButton("last")));
			desktop.add(window);

			window.setSize(200, 150);
			layOut(desktop);

			assertTrue(scrollPaneOf(window).getVerticalScrollBar().isVisible());
			assertTrue(scrollPaneOf(window).getHorizontalScrollBar().isVisible());
		});
	}

	@Test
	@DisplayName("a window the desktop is told to leave alone keeps its content pane and size")
	void aWindowLeftAlone_isNotChanged() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			JInternalFrame window = packed(needing(500, 900, new JButton("last")));
			window.setTitle("left alone");
			Container content = window.getContentPane();
			Dimension size = window.getSize();

			desktop.add(window);

			assertSame(content, window.getContentPane());
			assertEquals(size, window.getSize());
		});
	}

	@Test
	@DisplayName("a window that leaves the desktop and comes back has one scroll pane")
	void aWindowThatComesBack_isNotWrappedAgain() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			ToolWindowFit.installOn(desktop, window -> false);
			JInternalFrame window = packed(needing(500, 900, new JButton("last")));
			desktop.add(window);
			Container content = window.getContentPane();
			Rectangle bounds = window.getBounds();

			desktop.remove(window);
			desktop.add(window);

			assertSame(content, window.getContentPane());
			assertEquals(bounds, window.getBounds());
			assertEquals(1, desktop.getContainerListeners().length, "installed twice");
		});
	}

	@Test
	@DisplayName("a window on a desktop that has no size yet keeps its own")
	void aWindow_keepsItsSize_whenTheDesktopHasNone() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			desktop.setSize(0, 0);
			JInternalFrame window = packed(needing(500, 900, new JButton("last")));
			Dimension size = window.getSize();

			desktop.add(window);

			assertEquals(size, window.getSize());
		});
	}

	@ParameterizedTest
	@CsvSource({ "TRAVERSAL_FORWARD, true", "TRAVERSAL_BACKWARD, true", "MOUSE_EVENT, false",
			"ACTIVATION, false" })
	@DisplayName("the tab key brings a control into view, a click moves nothing")
	void focus_scrolls_whenItCameByTheTabKey(FocusEvent.Cause cause, boolean scrolls)
		throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			JButton last = new JButton("last");
			JInternalFrame window = packed(needing(500, 900, last));
			desktop.add(window);
			layOut(desktop);

			ToolWindowFit.showWhatTheTabKeyReached(
				new FocusEvent(last, FocusEvent.FOCUS_GAINED, false, null, cause));

			assertEquals(scrolls, isInView(last));
		});
	}

	@Test
	@DisplayName("the tab key brings the scroll pane of a text area into view, not its first line only")
	void focus_showsTheWholeScrollPane_whenTheControlIsInsideOne() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JDesktopPane desktop = desktop();
			JPanel longText = new JPanel();
			longText.setPreferredSize(new Dimension(100, 3000));
			JScrollPane inner = new JScrollPane(longText);
			inner.setPreferredSize(new Dimension(300, 120));
			JInternalFrame window = packed(needing(500, 900, inner));
			desktop.add(window);
			layOut(desktop);

			ToolWindowFit.showWhatTheTabKeyReached(new FocusEvent(longText, FocusEvent.FOCUS_GAINED,
				false, null, FocusEvent.Cause.TRAVERSAL_FORWARD));

			assertEquals(new Rectangle(inner.getSize()), inner.getVisibleRect());
		});
	}

	private static JDesktopPane desktop()
	{
		JDesktopPane desktop = new JDesktopPane();
		desktop.setSize(DESKTOP);
		ToolWindowFit.installOn(desktop, window -> "left alone".equals(window.getTitle()));
		return desktop;
	}

	private static JInternalFrame packed(final Component content)
	{
		JInternalFrame window = new JInternalFrame("tool", true, true, true, true);
		window.add(content, BorderLayout.CENTER);
		window.pack();
		window.setVisible(true);
		return window;
	}

	/** Content that needs the given room, with the given control at its lower edge */
	private static JPanel needing(final int width, final int height, final Component last)
	{
		JPanel content = new JPanel(new BorderLayout());
		content.setMinimumSize(new Dimension(width, height));
		content.setPreferredSize(new Dimension(width, height));
		content.add(last, BorderLayout.SOUTH);
		return content;
	}

	private static void layOut(final Container container)
	{
		container.doLayout();
		for (Component child : container.getComponents())
		{
			if (child instanceof Container nested)
			{
				layOut(nested);
			}
		}
	}

	private static JScrollPane scrollPaneOf(final JInternalFrame window)
	{
		return (JScrollPane)window.getContentPane().getComponent(0);
	}

	private static boolean isInView(final Component control)
	{
		return ((javax.swing.JComponent)control).getVisibleRect()
			.equals(new Rectangle(control.getSize()));
	}
}
