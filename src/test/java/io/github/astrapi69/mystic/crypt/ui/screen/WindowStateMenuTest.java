/**
 * The MIT License
 *
 * Copyright (C) 2027 Asterios Raptis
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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Frame;
import java.awt.Rectangle;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.stream.Stream;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.NeedsADisplay;

/**
 * What the items of the "Window" submenu do to a real window under a real window manager, on a
 * plain frame instead of the application's own, so that no database has to be opened for it
 */
@NeedsADisplay
class WindowStateMenuTest
{

	private static final Duration WAIT = Duration.ofSeconds(15);

	/** A window that kept its bounds for this long is not moving any more */
	private static final Duration STILL = Duration.ofMillis(500);

	/** How far a size may be off, for the frame the window manager draws */
	private static final int WINDOW_FRAME = 40;

	private static final Rectangle OWN_BOUNDS = new Rectangle(150, 120, 640, 480);

	private JFrame frame;

	private JMenu windowMenu;

	@AfterEach
	void disposeTheWindow() throws Exception
	{
		onEventThread(() -> {
			if (frame != null)
			{
				frame.dispose();
			}
			return null;
		});
	}

	@Test
	@DisplayName("a window restored by the menu, resized by hand and maximized goes back to the size of the menu when the window manager restores it")
	void aRestoreByTheWindowManager_givesTheSizeOfTheMenu_afterARestoreByTheMenu() throws Exception
	{
		showAMaximizedWindow();
		Rectangle sizeOfTheMenu = onEventThread(
			() -> WindowStateSupport.restoredBounds(null, usableBounds()));
		click(MenuId.VIEW_WINDOW_RESTORE);
		awaitState(Frame.NORMAL);
		awaitStill();

		resizeMaximizeAndRestoreWithoutTheMenu();

		assertHasSizeOf(sizeOfTheMenu, awaitStill());
	}

	private void resizeMaximizeAndRestoreWithoutTheMenu() throws Exception
	{
		onEventThread(() -> {
			frame.setBounds(OWN_BOUNDS);
			return null;
		});
		assertHasSizeOf(OWN_BOUNDS, awaitStill());
		setState(Frame.MAXIMIZED_BOTH);
		awaitStill();
		setState(Frame.NORMAL);
	}

	private void showAMaximizedWindow() throws Exception
	{
		onEventThread(() -> {
			frame = new JFrame("window state menu");
			windowMenu = WindowStateMenu.createFor(frame);
			JMenuBar menuBar = new JMenuBar();
			menuBar.add(windowMenu);
			frame.setJMenuBar(menuBar);
			ScreenPlacement.openMaximized(frame, null);
			frame.setVisible(true);
			return null;
		});
		awaitState(Frame.MAXIMIZED_BOTH);
		awaitStill();
	}

	/** Opens the menu, which is when its items are enabled by the state, and clicks one */
	private void click(final MenuId id) throws Exception
	{
		onEventThread(() -> {
			windowMenu.setSelected(true);
			JMenuItem item = Stream.of(windowMenu.getMenuComponents()).map(JMenuItem.class::cast)
				.filter(each -> id.propertiesKey().equals(each.getName())).findFirst()
				.orElseThrow();
			assertTrue(item.isEnabled(), id + " is enabled");
			item.doClick();
			windowMenu.setSelected(false);
			return null;
		});
	}

	private void setState(final int state) throws Exception
	{
		onEventThread(() -> {
			frame.setExtendedState(state);
			return null;
		});
		awaitState(state);
	}

	private void awaitState(final int expected) throws Exception
	{
		Instant end = Instant.now().plus(WAIT);
		while (onEventThread(frame::getExtendedState) != expected)
		{
			assertTrue(Instant.now().isBefore(end), "the window reaches the state " + expected
				+ " and is in " + onEventThread(frame::getExtendedState));
			Thread.sleep(50);
		}
	}

	/** Waits until the window keeps its bounds, and returns them */
	private Rectangle awaitStill() throws Exception
	{
		Instant end = Instant.now().plus(WAIT);
		Rectangle last = onEventThread(frame::getBounds);
		Instant since = Instant.now();
		while (Duration.between(since, Instant.now()).compareTo(STILL) < 0)
		{
			assertTrue(Instant.now().isBefore(end), "the window stands still, last at " + last);
			Thread.sleep(50);
			Rectangle now = onEventThread(frame::getBounds);
			if (!now.equals(last))
			{
				last = now;
				since = Instant.now();
			}
		}
		return last;
	}

	private Rectangle usableBounds()
	{
		return ScreenPlacement.usableBoundsOf(frame.getGraphicsConfiguration());
	}

	private static void assertHasSizeOf(final Rectangle expected, final Rectangle actual)
	{
		assertTrue(
			Math.abs(expected.width - actual.width) <= WINDOW_FRAME
				&& Math.abs(expected.height - actual.height) <= WINDOW_FRAME,
			"the window " + actual + " has the size of " + expected);
	}

	private static <T> T onEventThread(final Callable<T> work) throws Exception
	{
		FutureTask<T> task = new FutureTask<>(work);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

}
