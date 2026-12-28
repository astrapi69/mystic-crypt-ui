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
import java.awt.Window;
import java.awt.event.HierarchyListener;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import io.github.astrapi69.mystic.crypt.ui.form.TextAsWritten;
import io.github.astrapi69.swing.dialog.DialogExtensions;
import io.github.astrapi69.swing.dialog.JOptionPaneExtensions;
import io.github.astrapi69.swing.listener.RequestFocusListener;

/**
 * Opens a dialog that belongs to the window of the component that asks for it, centred over that
 * window (#63).
 * <p>
 * A dialog without a parent belongs to Swing's shared, invisible owner frame and opens on the first
 * screen: with the application on a second monitor, every dialog of the database tree opened on the
 * first. This class finds the caller's window and hands it to swing-base-components as the parent,
 * so every caller gets the same owner from one place. The library builds the dialog on that parent,
 * centres it over it and disposes it after the answer since 5.3.1
 * (astrapi69/swing-base-components#29, astrapi69/swing-base-components#40); until then this class
 * built the dialog itself (#1091).
 * <p>
 * {@link SwingUtilities#getWindowAncestor(Component)} alone does not give the owner: it starts at
 * the component's parent, so for a caller that is a window, such as the main frame, it returns
 * {@code null}. {@link #ownerOf(Component)} answers the window itself there.
 */
public final class OwnedDialogs
{

	private OwnedDialogs()
	{
	}

	/**
	 * The window the given component is shown in: the component itself if it is a window
	 *
	 * @param caller
	 *            the component that asks for a dialog
	 * @return its window, or {@code null} if it is in none yet
	 */
	public static Window ownerOf(final Component caller)
	{
		if (caller == null)
		{
			return null;
		}
		if (caller instanceof Window window)
		{
			return window;
		}
		return SwingUtilities.getWindowAncestor(caller);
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
			ownerOf(caller), title, focusedComponent);
		return WindowsBehindTheLock.isCovered(panel) ? JOptionPane.CLOSED_OPTION : option;
	}

	/**
	 * Shows the option pane in a modal dialog over the component that asks, and closes it when that
	 * component is taken off the screen for good. Locking the workspace does that: it closes the
	 * windows on the desktop whether or not one of them is asking something, and an answer given
	 * afterwards would act for a window that is gone (#1447)
	 *
	 * @param caller
	 *            the component that asks
	 * @param pane
	 *            what the dialog shows
	 * @param title
	 *            the title of the dialog
	 * @param focusedComponent
	 *            the component of the pane that gets the focus
	 * @return the value the user chose, or {@code null} if the dialog was closed, if the component
	 *         went away meanwhile, or if it was gone before, in which case nothing is shown
	 */
	public static Object answer(final JComponent caller, final JOptionPane pane, final String title,
		final JComponent focusedComponent)
	{
		if (!caller.isDisplayable())
		{
			return null;
		}
		JDialog dialog = pane.createDialog(caller, title);
		dialog.addWindowFocusListener(new RequestFocusListener(focusedComponent));
		HierarchyListener closing = event -> {
			if (!caller.isDisplayable())
			{
				dialog.setVisible(false);
			}
		};
		caller.addHierarchyListener(closing);
		dialog.setVisible(true);
		caller.removeHierarchyListener(closing);
		dialog.dispose();
		return caller.isDisplayable() ? pane.getValue() : null;
	}

	/**
	 * Tells a message that names something from outside - a file, an entry, the message of an
	 * exception - in a dialog of the component's window. The message is shown as it is written
	 * ({@link TextAsWritten})
	 *
	 * @param caller
	 *            the component that tells it, or its window
	 * @param message
	 *            the message
	 * @param title
	 *            the title of the dialog
	 * @param messageType
	 *            the {@link JOptionPane} message type
	 */
	public static void tell(final Component caller, final String message, final String title,
		final int messageType)
	{
		ask(caller, message, title, JOptionPane.DEFAULT_OPTION, messageType, null, null);
	}

	/**
	 * Tells a message as {@link #tell(Component, String, String, int)} does and answers whether the
	 * user closed it. The lock covers a dialog that is open, and closing the locked vault closes
	 * it: then nobody closed it who could read it ({@link WindowsBehindTheLock})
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
		return !WindowsBehindTheLock.isCovered(
			answered(caller, message, title, JOptionPane.DEFAULT_OPTION, messageType, null, null));
	}

	/**
	 * Asks a question that names something from outside, in a dialog of the component's window. The
	 * question is shown as it is written ({@link TextAsWritten})
	 *
	 * @param caller
	 *            the component that asks, or its window
	 * @param question
	 *            the question
	 * @param title
	 *            the title of the dialog
	 * @param optionType
	 *            the {@link JOptionPane} option type
	 * @param messageType
	 *            the {@link JOptionPane} message type
	 * @param options
	 *            the answers offered, or {@code null} for those of the option type
	 * @param initialOption
	 *            the answer chosen at first, or {@code null}
	 * @return the option chosen, or its index in the answers offered; {@code -1} if the dialog was
	 *         closed
	 */
	public static int ask(final Component caller, final String question, final String title,
		final int optionType, final int messageType, final Object[] options,
		final Object initialOption)
	{
		JOptionPane pane = answered(caller, question, title, optionType, messageType, options,
			initialOption);
		return JOptionPaneExtensions.getSelectedOption(pane);
	}

	private static JOptionPane answered(final Component caller, final String message,
		final String title, final int optionType, final int messageType, final Object[] options,
		final Object initialOption)
	{
		JOptionPane pane = TextAsWritten
			.on(new JOptionPane(null, messageType, optionType, null, options, initialOption));
		pane.setMessage(message);
		JDialog dialog = pane.createDialog(caller, title);
		pane.selectInitialValue();
		dialog.setVisible(true);
		dialog.dispose();
		return pane;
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
		return DialogExtensions.showConfirmDialog(ownerOf(caller), title, message, optionType,
			messageType, null);
	}
}
