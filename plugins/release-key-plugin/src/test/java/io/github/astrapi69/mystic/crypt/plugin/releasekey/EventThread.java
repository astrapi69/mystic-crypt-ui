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

import static io.github.astrapi69.mystic.crypt.plugin.releasekey.NamedComponents.named;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Container;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Reads and drives a window on the thread Swing wants it on
 */
final class EventThread
{

	/** A step in the hardened process starts a JVM, which takes seconds on a busy machine */
	private static final long TIMEOUT_SECONDS = 120;

	private EventThread()
	{
	}

	static <T> T get(final Supplier<T> supplier) throws Exception
	{
		AtomicReference<T> value = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> value.set(supplier.get()));
		return value.get();
	}

	static void type(final Container window, final String name, final String text) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> named(window, name, JTextField.class).setText(text));
	}

	static void press(final Container window, final String name) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> named(window, name, JButton.class).doClick());
	}

	static boolean isEnabled(final Container window, final String name) throws Exception
	{
		return get(() -> named(window, name, JButton.class).isEnabled());
	}

	/** Waits until a button is on again, which it is once the answer is shown */
	static void awaitEnabled(final Container window, final String name) throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (!isEnabled(window, name))
		{
			assertTrue(System.nanoTime() < deadline,
				"no answer within " + TIMEOUT_SECONDS + " seconds");
			Thread.sleep(50);
		}
	}

	static String textOf(final Container window, final String name) throws Exception
	{
		return get(() -> switch (named(window, name, JComponent.class))
		{
			case JLabel label -> label.getText();
			case JTextField field -> field.getText();
			case JTextArea area -> area.getText();
			case JComponent other -> throw new AssertionError("no text in " + other);
		});
	}
}
