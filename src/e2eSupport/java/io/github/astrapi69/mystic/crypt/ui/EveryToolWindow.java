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
package io.github.astrapi69.mystic.crypt.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.swing.enumeration.FrameMode;

/**
 * Opens the window behind every item of the Plugins menu, one after another, and looks at each
 * (#1427)
 */
final class EveryToolWindow
{

	private static final long OPENING_MILLIS = 15_000;

	/** The main frame filling a screen of 1366x768 on which a panel takes 40 pixels */
	private static final Dimension SMALL_SCREEN = new Dimension(1366, 728);

	private EveryToolWindow()
	{
	}

	/**
	 * Gives the main frame the size it has on a screen of 1366x768
	 *
	 * @param robot
	 *            the robot of the test; the main frame is showing
	 */
	static void showOnASmallScreen(final Robot robot)
	{
		GuiActionRunner.execute(() -> {
			MysticCryptApplicationFrame.getInstance().setSize(SMALL_SCREEN);
			MysticCryptApplicationFrame.getInstance().validate();
		});
		robot.waitForIdle();
	}

	/**
	 * What each tool window does not show as it opens
	 *
	 * @param robot
	 *            the robot of the test; the main frame is showing
	 * @return by menu item, in menu order: the part of the window that lies outside the desktop,
	 *         and the defects of {@link CutOffContent}; an empty list where everything is within
	 *         reach
	 */
	static Map<String, List<String>> outOfReach(final Robot robot)
	{
		GuiActionRunner.execute(() -> {
			MysticCryptApplicationFrame frame = MysticCryptApplicationFrame.getInstance();
			if (!FrameMode.DESKTOP_PANE.equals(frame.getFrameMode()))
			{
				frame.switchToDesktopPane();
			}
		});
		robot.waitForIdle();
		Map<String, List<String>> defects = new LinkedHashMap<>();
		PluginMenuEntries.clickableItemsByPlugin()
			.forEach((plugin, items) -> items.forEach(item -> {
				Container window = open(item);
				robot.waitForIdle();
				defects.put(plugin + " > " + GuiActionRunner.execute(item::getText),
					outOfReach(window));
				close(window);
				robot.waitForIdle();
			}));
		return defects;
	}

	private static List<String> outOfReach(final Container window)
	{
		return window instanceof Window dialog
			? CutOffContent.onceLaidOut(dialog)
			: GuiActionRunner.execute(() -> outOfReachOnTheDesktop((JInternalFrame)window));
	}

	private static List<String> outOfReachOnTheDesktop(final JInternalFrame internalFrame)
	{
		List<String> defects = new ArrayList<>(CutOffContent.of(internalFrame));
		if (!new Rectangle(internalFrame.getParent().getSize()).contains(internalFrame.getBounds()))
		{
			defects
				.add("the window is " + internalFrame.getWidth() + "x" + internalFrame.getHeight()
					+ " on a desktop of " + internalFrame.getParent().getWidth() + "x"
					+ internalFrame.getParent().getHeight());
		}
		return defects;
	}

	private static Container open(final JMenuItem item)
	{
		List<Container> before = showing();
		SwingUtilities.invokeLater(item::doClick);
		List<Container> opened = new ArrayList<>();
		Pause.pause(new Condition("the item '" + item.getText() + "' has opened a window")
		{
			@Override
			public boolean test()
			{
				opened.clear();
				opened.addAll(showing());
				opened.removeAll(before);
				return !opened.isEmpty();
			}
		}, OPENING_MILLIS);
		return opened.get(0);
	}

	private static void close(final Container window)
	{
		if (window instanceof JInternalFrame internalFrame)
		{
			GuiActionRunner.execute(internalFrame::dispose);
			return;
		}
		OpenedWindows.dismissWhateverOpened();
	}

	private static List<Container> showing()
	{
		return GuiActionRunner.execute(() -> {
			List<Container> windows = new ArrayList<>();
			for (Window window : Window.getWindows())
			{
				if (window instanceof JDialog && window.isShowing())
				{
					windows.add(window);
				}
			}
			for (Component child : MysticCryptApplicationFrame.getInstance().getDesktopPanePanel()
				.getDesktopPane().getAllFrames())
			{
				windows.add((Container)child);
			}
			return windows;
		});
	}
}
