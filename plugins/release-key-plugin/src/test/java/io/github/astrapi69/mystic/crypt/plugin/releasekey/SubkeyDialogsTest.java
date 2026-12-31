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
import static io.github.astrapi69.mystic.crypt.plugin.releasekey.OpenToolWindow.TIMEOUT_SECONDS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * The dialog that asks for the passphrase of the primary key. Locking the workspace closes the
 * window it belongs to, and it must not go on without it
 */
class SubkeyDialogsTest
{

	private static final String TITLE = "Key passphrase";

	private static final Path MEDIUM = Path.of("/medium/release-key-offline");

	/** Made up for this run */
	private final String typed = "throwaway-" + UUID.randomUUID();

	private OpenToolWindow window;

	@BeforeEach
	void openTheToolWindow() throws Exception
	{
		window = OpenToolWindow.open();
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		window.close();
	}

	private FutureTask<Optional<char[]>> askForThePassphrase()
	{
		return OpenToolWindow.asking(() -> new SubkeyDialogs().passphrase(window.panel(),
			new OpenPgpSubkeyRequest(MEDIUM.resolve("primary.asc"),
				"0123456789ABCDEF0123456789ABCDEF01234567", Algorithm.RSA4096,
				LocalDate.of(2028, 12, 31), MEDIUM.resolve("subkey.asc"))));
	}

	private JPasswordField typeInto(final JDialog dialog) throws Exception
	{
		JPasswordField field = named(dialog, "txtAskedPassphrase", JPasswordField.class);
		SwingUtilities.invokeAndWait(() -> field.setText(typed));
		return field;
	}

	@Test
	@DisplayName("the dialog says whose passphrase is asked for and what for, gives what was typed "
		+ "and empties the field")
	void passphrase_isWhatWasTyped() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = OpenToolWindow.shown(TITLE);
		JPasswordField field = typeInto(dialog);

		assertEquals(
			List.of(
				"Type the passphrase of the primary key "
					+ KeyRows.grouped("0123456789ABCDEF0123456789ABCDEF01234567"),
				"to make a signing subkey in " + MEDIUM.resolve("subkey.asc") + ".",
				"The subkey is protected with the same passphrase.",
				"It is used for this one step and not kept."),
			EventThread.get(() -> linesOf(dialog).toList()));
		OpenToolWindow.press(dialog, "Make the Subkey");

		assertArrayEquals(typed.toCharArray(),
			asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow());
		assertEquals(0, field.getDocument().getLength());
	}

	private static Stream<String> linesOf(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return Stream.ofNullable(label.getText()).filter(text -> !text.isBlank());
		}
		return component instanceof Container container
			? Stream.of(container.getComponents()).flatMap(SubkeyDialogsTest::linesOf)
			: Stream.empty();
	}

	@Test
	@DisplayName("Cancel gives nothing and empties the field")
	void passphrase_isEmptyWhenCancelled() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = OpenToolWindow.shown(TITLE);
		JPasswordField field = typeInto(dialog);

		OpenToolWindow.press(dialog, "Cancel");

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
		assertEquals(0, field.getDocument().getLength());
	}

	@Test
	@DisplayName("the dialog closes with its window, gives nothing and empties the field")
	void passphrase_closesWithItsWindow() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = OpenToolWindow.shown(TITLE);
		JPasswordField field = typeInto(dialog);

		window.closeTheToolWindow();

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
		assertFalse(EventThread.get(dialog::isShowing), "the dialog is gone with its window");
		assertEquals(0, field.getDocument().getLength(), "characters left in the field");
	}
}
