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

import java.awt.Component;
import java.awt.Window;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.MenuSelectionManager;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;

import io.github.astrapi69.mystic.crypt.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * The windows that stand open while the workspace is locked.
 * <p>
 * Locking takes the content of the vault off the screen, and a dialog that is open belongs to that
 * content. It is not closed, because what was typed into it is the user's work (#303): it is
 * covered, and it comes back as it was with the unlock. A covered window shows one line and the
 * button that asks for the master password, since a modal dialog blocks the menu of the main
 * window. Its own content is not only behind the cover but not showing at all, so neither the
 * keyboard nor the default button reaches it.
 * <p>
 * What was there before is kept at the root pane of each window, so this class holds no state of
 * its own and a window that is gone leaves nothing behind.
 */
public final class WindowsBehindTheLock
{

	/** The name of the panel that covers a window */
	static final String COVER = "pnlBehindTheLock";

	/** The name of the button on it */
	static final String UNLOCK = "btnUnlockFromTheCover";

	private static final String BEFORE_THE_LOCK = WindowsBehindTheLock.class.getName();

	private WindowsBehindTheLock()
	{
	}

	/**
	 * What a window looked like before it was covered
	 *
	 * @param glassPane
	 *            its glass pane
	 * @param glassPaneShown
	 *            whether that one was shown
	 * @param contentShown
	 *            whether its content was shown
	 * @param menuBarShown
	 *            whether its menu bar was shown, false for a window without one
	 * @param defaultButton
	 *            its default button, or {@code null}
	 * @param focused
	 *            the component that had the focus in it, or {@code null}
	 */
	private record BeforeTheLock(Component glassPane, boolean glassPaneShown, boolean contentShown,
		boolean menuBarShown, JButton defaultButton, Component focused) {
	}

	/**
	 * Covers every window that is open, except the given one, whose own content the lock takes
	 * away. An open menu is closed first: it lies over its window and would stay usable
	 *
	 * @param mainWindow
	 *            the window of the application
	 * @param unlock
	 *            what the button of the cover does
	 */
	public static void cover(final Window mainWindow, final Runnable unlock)
	{
		MenuSelectionManager.defaultManager().clearSelectedPath();
		for (Window window : Window.getWindows())
		{
			if (window == mainWindow || !window.isVisible())
			{
				continue;
			}
			if (window.getType() == Window.Type.POPUP)
			{
				window.setVisible(false);
			}
			else if (window instanceof RootPaneContainer container)
			{
				cover(container.getRootPane(), window.getMostRecentFocusOwner(), unlock);
			}
		}
	}

	private static void cover(final JRootPane rootPane, final Component focused,
		final Runnable unlock)
	{
		if (isCovered(rootPane))
		{
			return;
		}
		JMenuBar menuBar = rootPane.getJMenuBar();
		rootPane.putClientProperty(BEFORE_THE_LOCK,
			new BeforeTheLock(rootPane.getGlassPane(), rootPane.getGlassPane().isVisible(),
				rootPane.getContentPane().isVisible(), menuBar != null && menuBar.isVisible(),
				rootPane.getDefaultButton(), focused));
		JButton unlockButton = unlockButton(unlock);
		rootPane.setGlassPane(coverWith(unlockButton));
		rootPane.getGlassPane().setVisible(true);
		rootPane.getContentPane().setVisible(false);
		if (menuBar != null)
		{
			menuBar.setVisible(false);
		}
		rootPane.setDefaultButton(unlockButton);
		unlockButton.requestFocusInWindow();
	}

	private static JButton unlockButton(final Runnable unlock)
	{
		JButton button = new JButton(
			Messages.getString("unlock.from.the.cover.button", "Unlock..."));
		button.setName(UNLOCK);
		button.setToolTipText(Messages.getString("unlock.from.the.cover.tooltip",
			"unlock the workspace and go on in this window"));
		button.addActionListener(event -> unlock.run());
		return button;
	}

	private static JPanel coverWith(final JButton unlockButton)
	{
		JPanel cover = new JPanel(
			new MigLayout("wrap 1, insets 8, fill", "[center]", "push[]8[]push"));
		cover.setName(COVER);
		cover.setOpaque(true);
		cover.add(new JLabel(
			Messages.getString("unlock.from.the.cover.text", "The workspace is locked.")));
		cover.add(unlockButton);
		return cover;
	}

	/**
	 * Gives every covered window back as it was, the focus included
	 */
	public static void uncover()
	{
		for (Window window : Window.getWindows())
		{
			if (window instanceof RootPaneContainer container && isCovered(container.getRootPane()))
			{
				uncover(container.getRootPane());
			}
		}
	}

	private static void uncover(final JRootPane rootPane)
	{
		BeforeTheLock before = (BeforeTheLock)rootPane.getClientProperty(BEFORE_THE_LOCK);
		rootPane.putClientProperty(BEFORE_THE_LOCK, null);
		rootPane.getContentPane().setVisible(before.contentShown());
		if (rootPane.getJMenuBar() != null)
		{
			rootPane.getJMenuBar().setVisible(before.menuBarShown());
		}
		rootPane.setGlassPane(before.glassPane());
		before.glassPane().setVisible(before.glassPaneShown());
		rootPane.setDefaultButton(before.defaultButton());
		if (before.focused() != null)
		{
			before.focused().requestFocusInWindow();
		}
	}

	/**
	 * Closes the covered windows. For the moment a locked vault is closed: what they show belongs
	 * to a vault that is no longer open, and no unlock will come to give them back
	 */
	public static void close()
	{
		for (Window window : Window.getWindows())
		{
			if (window instanceof RootPaneContainer container && isCovered(container.getRootPane()))
			{
				window.dispose();
			}
		}
	}

	/**
	 * Whether the window the given component stands in is covered, or was when it was closed. An
	 * answer such a window gives is not one the user could have given
	 *
	 * @param component
	 *            a component of the window
	 * @return true if it is covered
	 */
	static boolean isCovered(final Component component)
	{
		JRootPane rootPane = SwingUtilities.getRootPane(component);
		return rootPane != null && rootPane.getClientProperty(BEFORE_THE_LOCK) != null;
	}
}
