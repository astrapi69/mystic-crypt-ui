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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JDesktopPane;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * A tool window on a desktop as in the application, for the tests of the dialogs that ask something
 * for it: the dialog is modal, so the question runs on the event thread while the test answers it
 */
final class AskingWindow
{

	static final int TIMEOUT_SECONDS = 20;

	private final JInternalFrame toolWindow = new JInternalFrame("a tool window", true, true);

	private final JPanel panel = new JPanel();

	private AskingWindow()
	{
	}

	/** Opens the window in a frame of its own */
	static AskingWindow open() throws Exception
	{
		return onTheEventThread(() -> {
			AskingWindow opened = new AskingWindow();
			opened.toolWindow.add(opened.panel);
			opened.toolWindow.setSize(300, 200);
			JDesktopPane desktop = new JDesktopPane();
			desktop.add(opened.toolWindow);
			opened.toolWindow.setVisible(true);
			JFrame application = new JFrame("the application");
			application.setContentPane(desktop);
			application.setSize(600, 400);
			application.setVisible(true);
			return opened;
		}).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
	}

	/** Closes every window the test left open */
	static void closeWhatIsOpen() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> Stream.of(Window.getWindows()).forEach(Window::dispose));
	}

	/** @return what the window shows, the caller of a question */
	JPanel panel()
	{
		return panel;
	}

	/** Closes the tool window as locking the workspace does */
	void close() throws Exception
	{
		SwingUtilities.invokeAndWait(toolWindow::dispose);
	}

	/** Asks on the event thread; the answer comes once the dialog is closed */
	static <T> FutureTask<T> onTheEventThread(final Callable<T> question)
	{
		FutureTask<T> asking = new FutureTask<>(question);
		SwingUtilities.invokeLater(asking);
		return asking;
	}

	/** Waits until the dialog is on the screen */
	static JDialog shownDialog() throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (System.nanoTime() < deadline)
		{
			Optional<JDialog> dialog = onTheEventThread(
				() -> Stream.of(Window.getWindows()).filter(JDialog.class::isInstance)
					.map(JDialog.class::cast).filter(Component::isShowing).findFirst())
						.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
			if (dialog.isPresent())
			{
				return dialog.get();
			}
			Thread.sleep(20);
		}
		throw new AssertionError("no dialog within " + TIMEOUT_SECONDS + " seconds");
	}

	/** Clicks the button that Enter would press */
	static void clickTheDefaultButton(final JDialog dialog) throws Exception
	{
		SwingUtilities.invokeAndWait(
			() -> componentsOf(dialog, JButton.class).filter(JButton::isDefaultButton).findFirst()
				.orElseThrow(() -> new AssertionError("no default button")).doClick());
	}

	/** @return the components of one type in a container, nested ones included */
	static <T extends Component> Stream<T> componentsOf(final Container container,
		final Class<T> type)
	{
		return Stream.of(container.getComponents())
			.flatMap(component -> Stream.concat(
				type.isInstance(component) ? Stream.of(type.cast(component)) : Stream.empty(),
				component instanceof Container inner ? componentsOf(inner, type) : Stream.empty()));
	}
}
