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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JButton;
import javax.swing.SwingWorker;

/**
 * Work with a key off the event dispatch thread, for a window with a button that starts it. The
 * button is off until the answer is shown, and so are the others that start work in the window
 */
final class KeyWork extends SwingWorker<KeyReport, Void>
{

	private static final Logger LOGGER = Logger.getLogger(KeyWork.class.getName());

	/**
	 * The work itself, with what the window held at the click
	 */
	@FunctionalInterface
	interface KeyStep
	{

		/**
		 * Does the work, off the event dispatch thread
		 *
		 * @return what the window says
		 * @throws IOException
		 *             if the process that works with the key could not be started or talked to, or
		 *             a file could not be read or written
		 */
		KeyReport run() throws IOException;
	}

	private final List<JButton> buttons;

	private final KeyStep step;

	private final Function<String, KeyReport> notDone;

	private final Consumer<KeyReport> window;

	private KeyWork(final List<JButton> buttons, final KeyStep step,
		final Function<String, KeyReport> notDone, final Consumer<KeyReport> window)
	{
		this.buttons = List.copyOf(buttons);
		this.step = step;
		this.notDone = notDone;
		this.window = window;
	}

	/**
	 * Starts the work, on the event dispatch thread
	 *
	 * @param button
	 *            the button that starts it, off until the answer is shown
	 * @param goingOn
	 *            the line that says what is going on
	 * @param step
	 *            the work
	 * @param notDone
	 *            the report of a failure, made from its reason
	 * @param window
	 *            shows a report
	 */
	static void start(final JButton button, final String goingOn, final KeyStep step,
		final Function<String, KeyReport> notDone, final Consumer<KeyReport> window)
	{
		start(List.of(button), goingOn, step, notDone, window);
	}

	/**
	 * Starts the work, on the event dispatch thread, in a window with several buttons for work
	 *
	 * @param buttons
	 *            the buttons that start work, off until the answer is shown
	 * @param goingOn
	 *            the line that says what is going on
	 * @param step
	 *            the work
	 * @param notDone
	 *            the report of a failure, made from its reason
	 * @param window
	 *            shows a report
	 */
	static void start(final List<JButton> buttons, final String goingOn, final KeyStep step,
		final Function<String, KeyReport> notDone, final Consumer<KeyReport> window)
	{
		buttons.forEach(button -> button.setEnabled(false));
		window.accept(new KeyReport(false, goingOn, ""));
		new KeyWork(buttons, step, notDone, window).execute();
	}

	@Override
	protected KeyReport doInBackground() throws IOException
	{
		return step.run();
	}

	@Override
	protected void done()
	{
		try
		{
			window.accept(get());
		}
		catch (ExecutionException failed)
		{
			showFailure(failed.getCause());
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			showFailure(interrupted);
		}
		finally
		{
			buttons.forEach(button -> button.setEnabled(true));
		}
	}

	private void showFailure(final Throwable failure)
	{
		if (!(failure instanceof IOException))
		{
			LOGGER.log(Level.WARNING, "work with a key failed unexpectedly", failure);
		}
		window.accept(notDone.apply(KeyAnswerText.reasonOf(failure)));
	}
}
