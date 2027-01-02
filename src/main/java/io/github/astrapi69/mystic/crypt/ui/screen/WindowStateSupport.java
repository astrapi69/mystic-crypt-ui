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
import java.awt.Rectangle;

/**
 * The decisions behind the Window items of the View menu: what each of them may do in the state the
 * main window is in, and where a window goes when it is restored.
 * <p>
 * The application opens its main window maximized, with the smaller size set before
 * ({@link ScreenPlacement#openMaximized}). Restoring does not trust the bounds the window had all
 * the same: a normal window can be as big as its screen too, by hand or where the desktop cannot
 * maximize, and a window manager has nothing to restore there. A window that fills (nearly) its
 * screen is therefore given a smaller size, centred on that screen.
 * <p>
 * Plain integers and rectangles only, so it is checked without a display.
 */
public final class WindowStateSupport
{

	/**
	 * A window whose width and height both reach this share of the usable area counts as filling
	 * it: a window manager's frame or a rounding of a pixel or two must not make a window that
	 * fills the screen look like one that does not
	 */
	static final double FILLING_SHARE = 0.95;

	/**
	 * The share of the usable area, in width and in height, a window that fills the screen is given
	 * when it is restored
	 */
	static final double RESTORED_SHARE = 0.8;

	private WindowStateSupport()
	{
	}

	/**
	 * Whether the Maximize item makes sense: it does not while the window is maximized already
	 *
	 * @param extendedState
	 *            the extended state of the frame, see {@link Frame#getExtendedState()}
	 * @return true if maximizing changes something
	 */
	public static boolean canMaximize(final int extendedState)
	{
		return !isMaximized(extendedState);
	}

	/**
	 * Whether the Minimize item makes sense: it does not while the window is iconified already
	 *
	 * @param extendedState
	 *            the extended state of the frame
	 * @return true if minimizing changes something
	 */
	public static boolean canMinimize(final int extendedState)
	{
		return (extendedState & Frame.ICONIFIED) == 0;
	}

	/**
	 * Whether the Restore item makes sense: it does while the window is maximized or iconified, and
	 * also while it is a normal window that fills its screen, which is how the application opens
	 *
	 * @param extendedState
	 *            the extended state of the frame
	 * @param bounds
	 *            the bounds of the frame
	 * @param usableBounds
	 *            the usable area of the screen the frame is on
	 * @return true if restoring changes something
	 */
	public static boolean canRestore(final int extendedState, final Rectangle bounds,
		final Rectangle usableBounds)
	{
		return isMaximized(extendedState) || (extendedState & Frame.ICONIFIED) != 0
			|| fillsUsableArea(bounds, usableBounds);
	}

	/**
	 * The extended state that maximizes the window and keeps whatever else was set
	 *
	 * @param extendedState
	 *            the current extended state of the frame
	 * @return the state to set
	 */
	public static int maximizedState(final int extendedState)
	{
		return (extendedState & ~Frame.ICONIFIED) | Frame.MAXIMIZED_BOTH;
	}

	/**
	 * The extended state that iconifies the window and keeps whatever else was set, so it comes
	 * back maximized if it was maximized
	 *
	 * @param extendedState
	 *            the current extended state of the frame
	 * @return the state to set
	 */
	public static int iconifiedState(final int extendedState)
	{
		return extendedState | Frame.ICONIFIED;
	}

	/**
	 * The extended state of a restored window: neither maximized nor iconified
	 *
	 * @return the state to set
	 */
	public static int restoredState()
	{
		return Frame.NORMAL;
	}

	/**
	 * Whether the given bounds fill the usable area: both width and height reach
	 * {@value #FILLING_SHARE} of it
	 *
	 * @param bounds
	 *            the bounds of a window, may be null
	 * @param usableBounds
	 *            the usable area of its screen
	 * @return true if the window fills the area, false for null bounds
	 */
	public static boolean fillsUsableArea(final Rectangle bounds, final Rectangle usableBounds)
	{
		if (bounds == null)
		{
			return false;
		}
		return bounds.width >= usableBounds.width * FILLING_SHARE
			&& bounds.height >= usableBounds.height * FILLING_SHARE;
	}

	/**
	 * Where a window goes when it is restored.
	 * <p>
	 * The rule: bounds that fill the usable area (see {@link #fillsUsableArea}), and no bounds at
	 * all, give a window of {@value #RESTORED_SHARE} of the usable width and height, centred in the
	 * usable area. Any other bounds are kept as they are, except that a window larger than the
	 * usable area is cut to it and one that sticks out of it is moved in, so its title bar stays
	 * reachable.
	 *
	 * @param normalBounds
	 *            the bounds of the window as a normal window, may be null if they are not known
	 * @param usableBounds
	 *            the usable area of the screen the window is on
	 * @return the bounds to give the window, never null
	 */
	public static Rectangle restoredBounds(final Rectangle normalBounds,
		final Rectangle usableBounds)
	{
		if (normalBounds == null || fillsUsableArea(normalBounds, usableBounds))
		{
			int width = (int)Math.round(usableBounds.width * RESTORED_SHARE);
			int height = (int)Math.round(usableBounds.height * RESTORED_SHARE);
			return new Rectangle(usableBounds.x + (usableBounds.width - width) / 2,
				usableBounds.y + (usableBounds.height - height) / 2, width, height);
		}
		int width = Math.min(normalBounds.width, usableBounds.width);
		int height = Math.min(normalBounds.height, usableBounds.height);
		int x = Math.max(usableBounds.x,
			Math.min(normalBounds.x, usableBounds.x + usableBounds.width - width));
		int y = Math.max(usableBounds.y,
			Math.min(normalBounds.y, usableBounds.y + usableBounds.height - height));
		return new Rectangle(x, y, width, height);
	}

	/**
	 * Where a window goes when it is moved to another screen: as far from the upper left corner of
	 * that screen as it was from that of its own, with the size it has. What does not fit there is
	 * put right by the rule of {@link #restoredBounds}, so the window always lies on the new
	 * screen.
	 *
	 * @param normalBounds
	 *            the bounds of the window as a normal window, may be null if they are not known
	 * @param usableBounds
	 *            the usable area of the screen the window is on
	 * @param usableBoundsOfTheOther
	 *            the usable area of the screen it goes to
	 * @return the bounds to give the window, never null
	 */
	public static Rectangle boundsOnTheOtherScreen(final Rectangle normalBounds,
		final Rectangle usableBounds, final Rectangle usableBoundsOfTheOther)
	{
		if (normalBounds == null || fillsUsableArea(normalBounds, usableBounds))
		{
			return restoredBounds(null, usableBoundsOfTheOther);
		}
		Rectangle moved = new Rectangle(normalBounds);
		moved.translate(usableBoundsOfTheOther.x - usableBounds.x,
			usableBoundsOfTheOther.y - usableBounds.y);
		return restoredBounds(moved, usableBoundsOfTheOther);
	}

	/**
	 * Whether the given extended state is that of a window maximized in both directions
	 *
	 * @param extendedState
	 *            the extended state of the frame
	 * @return true if the window is maximized
	 */
	static boolean isMaximized(final int extendedState)
	{
		return (extendedState & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
	}

}
