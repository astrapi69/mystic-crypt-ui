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

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.AskingWindow.TIMEOUT_SECONDS;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.AskingWindow.clickTheDefaultButton;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.AskingWindow.componentsOf;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.AskingWindow.shownDialog;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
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

	private final char[] password = ThrowawayPasswords.next();

	private AskingWindow window;

	@BeforeEach
	void openTheToolWindow() throws Exception
	{
		window = AskingWindow.open();
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		AskingWindow.closeWhatIsOpen();
	}

	@Test
	@DisplayName("Open the wallet gives what was typed and empties the field")
	void ask_givesWhatWasTyped() throws Exception
	{
		FutureTask<Optional<char[]>> asking = ask();
		JDialog dialog = shownDialog();
		JPasswordField field = type(dialog);

		clickTheDefaultButton(dialog);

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

		window.close();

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
		window.close();

		assertTrue(ask().get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}

	private FutureTask<Optional<char[]>> ask()
	{
		return AskingWindow.onTheEventThread(
			() -> PasswordQuestion.ASK.ask(window.panel(), "to read its balance"));
	}

	private JPasswordField type(final JDialog dialog) throws Exception
	{
		JPasswordField field = componentsOf(dialog, JPasswordField.class).findFirst().orElseThrow();
		SwingUtilities.invokeAndWait(() -> field.setText(new String(password)));
		return field;
	}
}
