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

import java.awt.Component;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.swing.dialog.DialogExtensions;
import io.github.astrapi69.swing.dialog.JOptionPaneExtensions;

/**
 * The dialogs only the application itself opens, beside those of {@link OwnedDialogs} it shares
 * with its plugins: they know the lock of the workspace, or show a message in markup. Each belongs
 * to the window of the component that asks for it, which swing-base-components takes as the parent.
 */
public final class HostDialogs
{

	private HostDialogs()
	{
	}

	/**
	 * Shows the panel in a modal option dialog that belongs to the caller's window, centred over
	 * it, and returns the option the user chose
	 *
	 * @param caller
	 *            the component that asks, whose window owns the dialog
	 * @param panel
	 *            what the dialog shows
	 * @param messageType
	 *            the {@link JOptionPane} message type
	 * @param optionType
	 *            the {@link JOptionPane} option type
	 * @param title
	 *            the title of the dialog
	 * @param focusedComponent
	 *            the component of the panel that gets the focus, or {@code null}
	 * @return the option chosen, {@code -1} if the dialog was closed or was covered by the lock
	 *         when it ended ({@link WindowsBehindTheLock})
	 */
	public static int selectedOption(final Component caller, final JPanel panel,
		final int messageType, final int optionType, final String title,
		final JComponent focusedComponent)
	{
		int option = JOptionPaneExtensions.getSelectedOption(panel, messageType, optionType,
			OwnedDialogs.ownerOf(caller), title, focusedComponent);
		return WindowsBehindTheLock.isCovered(panel) ? JOptionPane.CLOSED_OPTION : option;
	}

	/**
	 * Tells a message as {@link OwnedDialogs#tell(Component, String, String, int)} does and answers
	 * whether the user closed it. The lock covers a dialog that is open, and closing the locked
	 * vault closes it: then nobody closed it who could read it ({@link WindowsBehindTheLock})
	 *
	 * @param caller
	 *            the component that tells it, or its window
	 * @param message
	 *            the message
	 * @param title
	 *            the title of the dialog
	 * @param messageType
	 *            the {@link JOptionPane} message type
	 * @return false if the dialog was covered by the lock when it ended
	 */
	public static boolean tellAndAwaitTheUser(final Component caller, final String message,
		final String title, final int messageType)
	{
		JOptionPane pane = TextAsWritten.on(new JOptionPane(null, messageType));
		pane.setMessage(message);
		JDialog dialog = pane.createDialog(caller, title);
		dialog.setVisible(true);
		dialog.dispose();
		return !WindowsBehindTheLock.isCovered(pane);
	}

	/**
	 * Asks a confirmation in a dialog that belongs to the caller's window, centred over it
	 *
	 * @param caller
	 *            the component that asks, whose window owns the dialog
	 * @param title
	 *            the title of the dialog
	 * @param message
	 *            the message, HTML without the html and body tags
	 * @param optionType
	 *            the {@link JOptionPane} option type
	 * @param messageType
	 *            the {@link JOptionPane} message type
	 * @return the option chosen
	 */
	public static int confirm(final Component caller, final String title, final String message,
		final int optionType, final int messageType)
	{
		return DialogExtensions.showConfirmDialog(OwnedDialogs.ownerOf(caller), title, message,
			optionType, messageType, null);
	}
}
