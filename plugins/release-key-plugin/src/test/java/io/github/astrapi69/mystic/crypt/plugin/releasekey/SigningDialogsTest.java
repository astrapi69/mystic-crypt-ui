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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static io.github.astrapi69.mystic.crypt.plugin.releasekey.NamedComponents.named;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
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
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.signing.KeySource;
import io.github.astrapi69.mystic.crypt.signing.SigningRequest;

/**
 * The dialogs of a signing, with the window they belong to on a desktop as in the application.
 * Locking the workspace closes that window, and a dialog must not go on without it (#1447)
 */
class SigningDialogsTest
{

	private static final int TIMEOUT_SECONDS = 20;

	private static final String PASSPHRASE_DIALOG = "Key passphrase";

	private static final String REPLACE_DIALOG = "Replace the existing file?";

	@TempDir
	Path directory;

	/** Made up for this run */
	private final String typed = "throwaway-" + UUID.randomUUID();

	private final SigningDialogs dialogs = new SigningDialogs();

	private JFrame application;

	private JInternalFrame toolWindow;

	private JPanel panel;

	@BeforeEach
	void openTheToolWindow() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel = new JPanel();
			toolWindow = new JInternalFrame("Sign a File", true, true);
			toolWindow.add(panel);
			toolWindow.setSize(300, 200);
			JDesktopPane desktop = new JDesktopPane();
			desktop.add(toolWindow);
			toolWindow.setVisible(true);
			application = new JFrame("the application");
			application.setContentPane(desktop);
			application.setSize(600, 400);
			application.setVisible(true);
		});
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows())
			{
				window.dispose();
			}
		});
	}

	private SigningRequest request()
	{
		return new SigningRequest(directory.resolve("notes.txt"),
			KeySource.gnupgHome(directory.resolve("gnupg")),
			"0123456789ABCDEF0123456789ABCDEF01234567", directory.resolve("notes.txt.asc"));
	}

	private FutureTask<Optional<char[]>> askForThePassphrase()
	{
		return asking(() -> dialogs.passphrase(panel, request()));
	}

	private static <T> FutureTask<T> asking(final Callable<T> question)
	{
		FutureTask<T> asking = new FutureTask<>(question);
		SwingUtilities.invokeLater(asking);
		return asking;
	}

	@Test
	@DisplayName("Sign gives what was typed and empties the field")
	void passphrase_isWhatWasTyped() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = shown(PASSPHRASE_DIALOG);
		JPasswordField field = type(dialog);

		press(dialog, "Sign");

		assertArrayEquals(typed.toCharArray(),
			asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow());
		assertEquals(0, field.getDocument().getLength());
	}

	@Test
	@DisplayName("Cancel gives nothing and empties the field")
	void passphrase_isEmptyWhenCancelled() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = shown(PASSPHRASE_DIALOG);
		JPasswordField field = type(dialog);

		press(dialog, "Cancel");

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
		assertEquals(0, field.getDocument().getLength());
	}

	@Test
	@DisplayName("the dialog closes with its window, gives nothing and empties the field")
	void passphrase_closesWithItsWindow() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = shown(PASSPHRASE_DIALOG);
		JPasswordField field = type(dialog);

		SwingUtilities.invokeAndWait(toolWindow::dispose);
		SwingUtilities.invokeAndWait(() -> {
			assertFalse(dialog.isShowing(), "the dialog is still open without its window");
			assertEquals(0, field.getDocument().getLength(), "characters left in the field");
		});

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}

	@Test
	@DisplayName("a closed window asks for no passphrase")
	void passphrase_isNotAskedForByAClosedWindow() throws Exception
	{
		SwingUtilities.invokeAndWait(toolWindow::dispose);

		assertTrue(askForThePassphrase().get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}

	@Test
	@DisplayName("Yes replaces the signature")
	void mayReplace_whenTheUserSaysSo() throws Exception
	{
		Path signature = Files.writeString(directory.resolve("notes.txt.asc"), "an earlier one");
		FutureTask<Boolean> asking = asking(() -> dialogs.mayReplace(panel, signature));

		press(shown(REPLACE_DIALOG), "Yes");

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a Yes after the window was closed replaces nothing")
	void mayReplace_isNoOnceTheWindowIsClosed() throws Exception
	{
		Path signature = Files.writeString(directory.resolve("notes.txt.asc"), "an earlier one");
		FutureTask<Boolean> asking = asking(() -> dialogs.mayReplace(panel, signature));
		JDialog dialog = shown(REPLACE_DIALOG);

		SwingUtilities.invokeAndWait(toolWindow::dispose);
		press(dialog, "Yes");

		assertFalse(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	private JPasswordField type(final JDialog dialog) throws Exception
	{
		JPasswordField field = named(dialog, "txtAskedPassphrase", JPasswordField.class);
		SwingUtilities.invokeAndWait(() -> field.setText(typed));
		return field;
	}

	private static void press(final JDialog dialog, final String text) throws Exception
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
			? Stream.of(container.getComponents()).flatMap(SigningDialogsTest::buttonsOf)
			: Stream.empty();
	}

	/** Waits until the dialog with the title is on the screen */
	private static JDialog shown(final String title) throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (System.nanoTime() < deadline)
		{
			FutureTask<Optional<JDialog>> looking = asking(() -> Stream.of(Window.getWindows())
				.filter(JDialog.class::isInstance).map(JDialog.class::cast)
				.filter(dialog -> dialog.isShowing() && title.equals(dialog.getTitle()))
				.findFirst());
			Optional<JDialog> dialog = looking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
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
