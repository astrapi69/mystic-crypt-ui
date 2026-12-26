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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The dialog that asks for the wallet's password, with the window that asks on a desktop as in the
 * application. Locking the workspace closes that window, and the dialog must not go on without it
 */
class PasswordQuestionTest
{

	private static final int TIMEOUT_SECONDS = 20;

	private final char[] password = ThrowawayPasswords.next();

	private JInternalFrame toolWindow;

	private JPanel panel;

	@BeforeEach
	void openTheToolWindow() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel = new JPanel();
			toolWindow = new JInternalFrame("Show a Balance", true, true);
			toolWindow.add(panel);
			toolWindow.setSize(300, 200);
			JDesktopPane desktop = new JDesktopPane();
			desktop.add(toolWindow);
			toolWindow.setVisible(true);
			JFrame application = new JFrame("the application");
			application.setContentPane(desktop);
			application.setSize(600, 400);
			application.setVisible(true);
		});
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> Stream.of(Window.getWindows()).forEach(Window::dispose));
	}

	@Test
	@DisplayName("Open the wallet gives what was typed and empties the field")
	void ask_givesWhatWasTyped() throws Exception
	{
		FutureTask<Optional<char[]>> asking = ask();
		JDialog dialog = shownDialog();
		JPasswordField field = type(dialog);

		SwingUtilities.invokeAndWait(
			() -> componentsOf(dialog, JButton.class).filter(JButton::isDefaultButton).findFirst()
				.orElseThrow(() -> new AssertionError("no default button")).doClick());

		assertArrayEquals(password, asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow());
		assertEquals(0, field.getDocument().getLength());
	}

	@Test
	@DisplayName("the dialog closes with the window that asks, gives nothing and empties the field")
	void ask_closesWithItsWindow() throws Exception
	{
		FutureTask<Optional<char[]>> asking = ask();
		JDialog dialog = shownDialog();
		JPasswordField field = type(dialog);

		SwingUtilities.invokeAndWait(toolWindow::dispose);

		SwingUtilities.invokeAndWait(() -> {
			assertFalse(dialog.isShowing(), "the dialog is still open without its window");
			assertEquals(0, field.getDocument().getLength(), "characters left in the field");
		});
		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}

	@Test
	@DisplayName("a closed window asks for no password")
	void ask_isNotAskedByAClosedWindow() throws Exception
	{
		SwingUtilities.invokeAndWait(toolWindow::dispose);

		assertTrue(ask().get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}

	private FutureTask<Optional<char[]>> ask()
	{
		return onTheEventThread(() -> PasswordQuestion.ASK.ask(panel, "to read its balance"));
	}

	private static <T> FutureTask<T> onTheEventThread(final Callable<T> question)
	{
		FutureTask<T> asking = new FutureTask<>(question);
		SwingUtilities.invokeLater(asking);
		return asking;
	}

	private JPasswordField type(final JDialog dialog) throws Exception
	{
		JPasswordField field = componentsOf(dialog, JPasswordField.class).findFirst().orElseThrow();
		SwingUtilities.invokeAndWait(() -> field.setText(new String(password)));
		return field;
	}

	private static <T extends Component> Stream<T> componentsOf(final Container container,
		final Class<T> type)
	{
		return Stream.of(container.getComponents())
			.flatMap(component -> Stream.concat(
				type.isInstance(component) ? Stream.of(type.cast(component)) : Stream.empty(),
				component instanceof Container inner ? componentsOf(inner, type) : Stream.empty()));
	}

	/** Waits until the dialog is on the screen */
	private static JDialog shownDialog() throws Exception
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
}
