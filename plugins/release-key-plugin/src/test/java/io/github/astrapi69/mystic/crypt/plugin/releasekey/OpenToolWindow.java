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

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JDesktopPane;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * A tool window on a desktop as in the application, for the dialogs that belong to one, and what a
 * test does with such a dialog
 */
final class OpenToolWindow implements AutoCloseable
{

	static final int TIMEOUT_SECONDS = 20;

	private JInternalFrame toolWindow;

	private JPanel panel;

	private OpenToolWindow()
	{
	}

	static OpenToolWindow open() throws Exception
	{
		OpenToolWindow window = new OpenToolWindow();
		SwingUtilities.invokeAndWait(window::show);
		return window;
	}

	private void show()
	{
		panel = new JPanel();
		toolWindow = new JInternalFrame("the tool window", true, true);
		toolWindow.add(panel);
		toolWindow.setSize(300, 200);
		JDesktopPane desktop = new JDesktopPane();
		desktop.add(toolWindow);
		toolWindow.setVisible(true);
		JFrame application = new JFrame("the application");
		application.setContentPane(desktop);
		application.setSize(600, 400);
		application.setVisible(true);
	}

	JPanel panel()
	{
		return panel;
	}

	/** Closes the tool window alone, as locking the workspace does */
	void closeTheToolWindow() throws Exception
	{
		SwingUtilities.invokeAndWait(toolWindow::dispose);
	}

	@Override
	public void close() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows())
			{
				window.dispose();
			}
		});
	}

	static <T> FutureTask<T> asking(final Callable<T> question)
	{
		FutureTask<T> asking = new FutureTask<>(question);
		SwingUtilities.invokeLater(asking);
		return asking;
	}

	static void press(final JDialog dialog, final String text) throws Exception
	{
		SwingUtilities
			.invokeAndWait(() -> buttonsOf(dialog).filter(button -> text.equals(button.getText()))
				.findFirst().orElseThrow(() -> new AssertionError("no button " + text)).doClick());
	}

	private static Stream<AbstractButton> buttonsOf(final Component component)
	{
		if (component instanceof AbstractButton button)
		{
			return Stream.of(button);
		}
		return component instanceof Container container
			? Stream.of(container.getComponents()).flatMap(OpenToolWindow::buttonsOf)
			: Stream.empty();
	}

	/** The text of every label in a dialog, in the order it is shown */
	static Stream<String> linesOf(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return Stream.ofNullable(label.getText()).filter(text -> !text.isBlank());
		}
		return component instanceof Container container
			? Stream.of(container.getComponents()).flatMap(OpenToolWindow::linesOf)
			: Stream.empty();
	}

	/** Waits until the dialog with the title is on the screen */
	static JDialog shown(final String title) throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (System.nanoTime() < deadline)
		{
			Optional<JDialog> dialog = asking(() -> Stream.of(Window.getWindows())
				.filter(JDialog.class::isInstance).map(JDialog.class::cast)
				.filter(window -> window.isShowing() && title.equals(window.getTitle()))
				.findFirst()).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
			if (dialog.isPresent())
			{
				return dialog.get();
			}
			Thread.sleep(20);
		}
		throw new AssertionError(
			"no dialog '" + title + "' within " + TIMEOUT_SECONDS + " seconds");
	}
}
