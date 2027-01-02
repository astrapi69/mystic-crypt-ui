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
package io.github.astrapi69.mystic.crypt.plugin.keygen;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Predicate;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;

/** Finds the dialogs the key generator shows, and presses their buttons */
final class ShownDialogs
{

	private ShownDialogs()
	{
	}

	/**
	 * Dialogs with a title
	 *
	 * @param title
	 *            the title
	 * @return what accepts a dialog with exactly this title
	 */
	static Predicate<Dialog> titled(final String title)
	{
		return dialog -> title.equals(dialog.getTitle());
	}

	/**
	 * Waits until a dialog is showing
	 *
	 * @param wanted
	 *            which dialog
	 * @return the dialog
	 * @throws Exception
	 *             if looking for it on the event thread fails
	 */
	static Dialog awaitDialog(final Predicate<Dialog> wanted) throws Exception
	{
		final long deadline = System.currentTimeMillis() + 15_000;
		while (System.currentTimeMillis() < deadline)
		{
			final Optional<Dialog> found = onEventThread(() -> {
				for (Window window : Window.getWindows())
				{
					if (window instanceof Dialog && window.isShowing()
						&& wanted.test((Dialog)window))
					{
						return Optional.of((Dialog)window);
					}
				}
				return Optional.<Dialog> empty();
			});
			if (found.isPresent())
			{
				return found.get();
			}
			Thread.sleep(50);
		}
		throw new AssertionError("the dialog did not appear within 15 seconds");
	}

	/**
	 * Presses a button on the event thread, and returns once everything it does is done
	 *
	 * @param root
	 *            what holds the button
	 * @param text
	 *            the text of the button
	 * @throws Exception
	 *             if what the button does fails
	 */
	static void clickButton(final Container root, final String text) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			final Component button = find(root, component -> component instanceof AbstractButton
				&& text.equals(((AbstractButton)component).getText()));
			assertNotNull(button, "no button " + text);
			((AbstractButton)button).doClick();
		});
	}

	/**
	 * Looks for a component, at any depth
	 *
	 * @param root
	 *            where to look
	 * @param wanted
	 *            which component
	 * @return the first one, null when there is none
	 */
	static Component find(final Container root, final Predicate<Component> wanted)
	{
		for (Component child : root.getComponents())
		{
			if (wanted.test(child))
			{
				return child;
			}
			if (child instanceof Container)
			{
				final Component inside = find((Container)child, wanted);
				if (inside != null)
				{
					return inside;
				}
			}
		}
		return null;
	}

	/**
	 * Runs a task on the event thread and waits for it
	 *
	 * @param task
	 *            what to run
	 * @return what it returns
	 * @throws Exception
	 *             if it fails
	 */
	static <T> T onEventThread(final Callable<T> task) throws Exception
	{
		final Object[] holder = new Object[1];
		SwingUtilities.invokeAndWait(() -> {
			try
			{
				holder[0] = task.call();
			}
			catch (final Exception e)
			{
				throw new IllegalStateException(e);
			}
		});
		@SuppressWarnings("unchecked")
		final T value = (T)holder[0];
		return value;
	}
}
