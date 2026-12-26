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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.util.Map;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.NeedsADisplay;

/**
 * Where {@link ScreenPlacement#centerOverOwner} puts a dialog: over its owner when the owner is
 * showing, and otherwise, at the start before the main window is shown, on the screen the user is
 * looking at
 */
@NeedsADisplay
class ScreenPlacementOwnerTest
{

	/** The environment of a program a Wayland desktop starts, under XWayland */
	private static final Map<String, String> WAYLAND = Map.of("WAYLAND_DISPLAY", "wayland-0",
		"DISPLAY", ":0", "XDG_SESSION_TYPE", "wayland");

	/** The environment of a program an X11 desktop starts */
	private static final Map<String, String> X11 = Map.of("DISPLAY", ":0", "XDG_SESSION_TYPE",
		"x11");

	private JFrame owner;

	private JDialog dialog;

	@AfterEach
	void disposeTheWindows() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			if (dialog != null)
			{
				dialog.dispose();
			}
			if (owner != null)
			{
				owner.dispose();
			}
		});
	}

	private void aSignInDialogOfAMainWindowNotShownYet()
	{
		owner = new JFrame("main window");
		dialog = new JDialog(owner, "sign in", true);
		dialog.setSize(400, 200);
	}

	@Test
	@DisplayName("on a Wayland desktop, a dialog whose owner is not showing yet is left to the desktop, which puts it on the screen with the pointer")
	void onWayland_theDesktopPlacesTheDialog_whenTheOwnerIsNotShowing() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			aSignInDialogOfAMainWindowNotShownYet();
			ScreenPlacement.centerOverOwner(dialog, WAYLAND);
		});

		assertTrue(dialog.isLocationByPlatform(),
			"the application placed the dialog itself, from a pointer position XWayland does not follow");
	}

	@Test
	@DisplayName("on an X11 desktop, the application places a dialog whose owner is not showing yet on the screen under the pointer")
	void onX11_theApplicationPlacesTheDialog_whenTheOwnerIsNotShowing() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			aSignInDialogOfAMainWindowNotShownYet();
			ScreenPlacement.centerOverOwner(dialog, X11);
		});

		assertFalse(dialog.isLocationByPlatform(),
			"on X11 the pointer can be read, so the application places the dialog itself");
	}

	@Test
	@DisplayName("on a Wayland desktop, a dialog whose owner is showing is centred over the owner")
	void onWayland_theDialogIsCentredOverItsOwner_whenTheOwnerIsShowing() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			aSignInDialogOfAMainWindowNotShownYet();
			// the frame a window manager puts around a window moves the window while it appears,
			// and
			// the dialog is placed over where it was in that moment
			owner.setUndecorated(true);
			owner.setBounds(100, 100, 800, 600);
			owner.setVisible(true);
		});
		Point[] centres = new Point[2];
		SwingUtilities.invokeAndWait(() -> {
			ScreenPlacement.centerOverOwner(dialog, WAYLAND);
			centres[0] = new Point(owner.getX() + owner.getWidth() / 2,
				owner.getY() + owner.getHeight() / 2);
			centres[1] = new Point(dialog.getX() + dialog.getWidth() / 2,
				dialog.getY() + dialog.getHeight() / 2);
		});

		assertFalse(dialog.isLocationByPlatform(),
			"a dialog over a showing owner is placed by the application");
		assertEquals(centres[0], centres[1], "the dialog is not centred over its owner");
	}

}
