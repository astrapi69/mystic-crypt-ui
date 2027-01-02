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

import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowStateListener;
import java.text.MessageFormat;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.Messages;

/**
 * The "Window" submenu of the View menu: Maximize, Minimize and Restore for the main window, and
 * "Move to Screen" with an item for each screen.
 * <p>
 * Every decision is made by {@link WindowStateSupport}; this class only reads the frame, sets what
 * the support class says and keeps the items' enabled state in step when the submenu is opened. The
 * window is maximized on the screen it is on, because the window manager maximizes a window on its
 * own screen. Restoring gives a window that fills its screen a smaller size, centred on that same
 * screen (see {@link WindowStateSupport#restoredBounds}).
 * <p>
 * The window manager restores a maximized window asynchronously and may put back the bounds it
 * remembers, so the restored bounds are set once at once and again when the state change arrives.
 * With that they are done: a later restore, by the title bar for example, gives the window the size
 * the window manager remembers.
 * <p>
 * A window manager need not move a window as long as it is maximized, so "Move to Screen" goes the
 * same way: it restores the window to bounds on the other screen and maximizes it there when the
 * state change has arrived.
 */
public final class WindowStateMenu
{

	private final Frame frame;

	/**
	 * The last bounds the window had as a normal window that did not fill its screen, null until
	 * there were any. A window maximized from the full size the application opens with has none,
	 * and is then given the default restored size
	 */
	private Rectangle rememberedNormalBounds;

	/**
	 * The bounds a restore in progress is to end with, null when none is
	 */
	private Rectangle pendingRestoredBounds;

	/**
	 * Whether the restore in progress is the first half of moving a maximized window, which is to
	 * be maximized again on the screen it was moved to
	 */
	private boolean maximizeOnceRestored;

	private final JMenuItem maximizeItem;

	private final JMenuItem minimizeItem;

	private final JMenuItem restoreItem;

	private final JMenu moveToScreenMenu;

	private WindowStateMenu(final Frame frame)
	{
		this.frame = frame;
		this.maximizeItem = newItem(MenuId.VIEW_WINDOW_MAXIMIZE, "Maximize", KeyEvent.VK_X,
			this::maximize);
		this.minimizeItem = newItem(MenuId.VIEW_WINDOW_MINIMIZE, "Minimize", KeyEvent.VK_N,
			this::minimize);
		this.restoreItem = newItem(MenuId.VIEW_WINDOW_RESTORE, "Restore", KeyEvent.VK_R,
			this::restore);
		this.moveToScreenMenu = new JMenu(Messages
			.getString(MenuId.VIEW_WINDOW_MOVE_TO_SCREEN.propertiesKey(), "Move to Screen"));
		this.moveToScreenMenu.setName(MenuId.VIEW_WINDOW_MOVE_TO_SCREEN.propertiesKey());
		this.moveToScreenMenu.setMnemonic(KeyEvent.VK_M);
	}

	/**
	 * Builds the "Window" submenu for the given frame and starts following the frame's bounds
	 *
	 * @param frame
	 *            the main window the items act on
	 * @return the submenu, to be added to the View menu
	 */
	public static JMenu createFor(final Frame frame)
	{
		WindowStateMenu windowStateMenu = new WindowStateMenu(frame);
		windowStateMenu.followTheFrame();
		return windowStateMenu.toMenu();
	}

	private JMenu toMenu()
	{
		JMenu menu = new JMenu(Messages.getString(MenuId.VIEW_WINDOW_KEY, "Window"));
		menu.setName(MenuId.VIEW_WINDOW.propertiesKey());
		menu.setMnemonic(KeyEvent.VK_W);
		menu.add(maximizeItem);
		menu.add(minimizeItem);
		menu.add(restoreItem);
		menu.add(moveToScreenMenu);
		menu.addMenuListener(new MenuListener()
		{
			@Override
			public void menuSelected(final MenuEvent event)
			{
				refreshEnabledState();
				refreshTheScreens();
			}

			@Override
			public void menuDeselected(final MenuEvent event)
			{
			}

			@Override
			public void menuCanceled(final MenuEvent event)
			{
			}
		});
		refreshEnabledState();
		refreshTheScreens();
		return menu;
	}

	private static JMenuItem newItem(final MenuId id, final String defaultText, final int mnemonic,
		final Runnable action)
	{
		JMenuItem item = new JMenuItem(Messages.getString(id.propertiesKey(), defaultText));
		item.setName(id.propertiesKey());
		item.setMnemonic(mnemonic);
		item.addActionListener(event -> action.run());
		return item;
	}

	private void followTheFrame()
	{
		frame.addComponentListener(new ComponentAdapter()
		{
			@Override
			public void componentResized(final ComponentEvent event)
			{
				rememberNormalBounds();
			}

			@Override
			public void componentMoved(final ComponentEvent event)
			{
				rememberNormalBounds();
			}
		});
		frame.addWindowStateListener(new WindowStateListener()
		{
			@Override
			public void windowStateChanged(final WindowEvent event)
			{
				if (event.getNewState() == Frame.NORMAL)
				{
					SwingUtilities.invokeLater(WindowStateMenu.this::finishRestore);
				}
			}
		});
	}

	private void rememberNormalBounds()
	{
		Rectangle bounds = frame.getBounds();
		if (frame.getExtendedState() == Frame.NORMAL
			&& !WindowStateSupport.fillsUsableArea(bounds, usableBounds()))
		{
			rememberedNormalBounds = bounds;
		}
	}

	/** The bounds of the window as a normal window, null when it has not been one yet */
	private Rectangle normalBounds()
	{
		return frame.getExtendedState() == Frame.NORMAL
			? frame.getBounds()
			: rememberedNormalBounds;
	}

	private Rectangle usableBounds()
	{
		return ScreenPlacement.usableBoundsOf(frame.getGraphicsConfiguration());
	}

	private void refreshEnabledState()
	{
		int state = frame.getExtendedState();
		maximizeItem.setEnabled(WindowStateSupport.canMaximize(state));
		minimizeItem.setEnabled(WindowStateSupport.canMinimize(state));
		restoreItem
			.setEnabled(WindowStateSupport.canRestore(state, frame.getBounds(), usableBounds()));
	}

	/**
	 * Gives the submenu an item for each screen there is now, with the one the window is on greyed
	 * out. With a single screen there is nowhere to go, and the submenu itself is greyed out
	 */
	private void refreshTheScreens()
	{
		List<GraphicsConfiguration> screens = DesktopScreens.fromLeftToRight();
		Rectangle own = frame.getGraphicsConfiguration().getBounds();
		moveToScreenMenu.removeAll();
		for (int index = 0; index < screens.size(); index++)
		{
			JMenuItem screenItem = newScreenItem(index + 1, screens.get(index));
			screenItem.setEnabled(!screens.get(index).getBounds().equals(own));
			moveToScreenMenu.add(screenItem);
		}
		moveToScreenMenu.setEnabled(screens.size() > 1);
	}

	private JMenuItem newScreenItem(final int number, final GraphicsConfiguration screen)
	{
		Rectangle bounds = screen.getBounds();
		JMenuItem item = new JMenuItem(MessageFormat.format(
			Messages.getString("global.menu.view.window.move.to.screen.item",
				"Screen {0} ({1} x {2})"),
			String.valueOf(number), pixels(bounds.width, screen.getDefaultTransform().getScaleX()),
			pixels(bounds.height, screen.getDefaultTransform().getScaleY())));
		item.setName(MenuId.VIEW_WINDOW_MOVE_TO_SCREEN.propertiesKey() + "." + number);
		item.addActionListener(event -> moveTo(screen));
		return item;
	}

	/** The pixels the screen has, which its bounds are not where the desktop enlarges everything */
	private static String pixels(final int length, final double scale)
	{
		return String.valueOf(Math.round(length * scale));
	}

	private void moveTo(final GraphicsConfiguration screen)
	{
		Rectangle moved = WindowStateSupport.boundsOnTheOtherScreen(normalBounds(), usableBounds(),
			ScreenPlacement.usableBoundsOf(screen));
		maximizeOnceRestored = WindowStateSupport.isMaximized(frame.getExtendedState());
		restoreTo(moved);
	}

	private void maximize()
	{
		frame.setExtendedState(WindowStateSupport.maximizedState(frame.getExtendedState()));
	}

	private void minimize()
	{
		frame.setExtendedState(WindowStateSupport.iconifiedState(frame.getExtendedState()));
	}

	private void restore()
	{
		maximizeOnceRestored = false;
		restoreTo(WindowStateSupport.restoredBounds(normalBounds(), usableBounds()));
	}

	/**
	 * Makes the window a normal one with the given bounds
	 */
	private void restoreTo(final Rectangle bounds)
	{
		int state = frame.getExtendedState();
		pendingRestoredBounds = bounds;
		frame.setExtendedState(WindowStateSupport.restoredState());
		applyPendingRestoredBounds();
		if (state == Frame.NORMAL)
		{
			pendingRestoredBounds = null;
		}
	}

	private void finishRestore()
	{
		applyPendingRestoredBounds();
		pendingRestoredBounds = null;
		if (maximizeOnceRestored)
		{
			maximizeOnceRestored = false;
			maximize();
		}
	}

	private void applyPendingRestoredBounds()
	{
		if (pendingRestoredBounds != null && frame.getExtendedState() == Frame.NORMAL)
		{
			frame.setBounds(pendingRestoredBounds);
		}
	}

}
