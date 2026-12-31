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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.Wallet;

/**
 * The dialog that asks for the name of a recipient, with the window that asks on a desktop as in
 * the application (#1281)
 */
class ContactNameQuestionTest
{

	private final String address = AddressText.of(Wallet.create().address(), Chain.TEST_IDENTIFIER);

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
	@DisplayName("Save gives the typed name, and the dialog shows the address in its short form and its network")
	void ask_givesTheTypedName() throws Exception
	{
		FutureTask<Optional<String>> asking = ask(Locale.ENGLISH);
		JDialog dialog = shownDialog();
		JTextField field = componentsOf(dialog, JTextField.class).findFirst().orElseThrow();
		SwingUtilities.invokeAndWait(() -> field.setText("Anna"));

		List<String> texts = componentsOf(dialog, JLabel.class).map(JLabel::getText).toList();
		assertTrue(texts.contains("Under which name do you want to save this recipient?"),
			texts.toString());
		assertTrue(texts.contains(LongValues.shortened(address, Locale.ENGLISH) + ", "
			+ WalletNetwork.TESTNET.displayName(Locale.ENGLISH)), texts.toString());
		assertTrue(texts.contains("It becomes an entry of this vault; rename or delete it there."),
			texts.toString());
		clickTheDefaultButton(dialog);

		assertEquals(Optional.of("Anna"), asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("Cancel gives no name, whatever was typed")
	void cancel_givesNothing() throws Exception
	{
		FutureTask<Optional<String>> asking = ask(Locale.GERMAN);
		JDialog dialog = shownDialog();
		JTextField field = componentsOf(dialog, JTextField.class).findFirst().orElseThrow();
		SwingUtilities.invokeAndWait(() -> {
			field.setText("Anna");
			componentsOf(dialog, JButton.class)
				.filter(button -> "Abbrechen".equals(button.getText())).findFirst().orElseThrow()
				.doClick();
		});

		assertEquals(Optional.empty(), asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("the dialog closes with the window that asks and gives no name")
	void ask_closesWithItsWindow() throws Exception
	{
		FutureTask<Optional<String>> asking = ask(Locale.ENGLISH);
		JDialog dialog = shownDialog();

		window.close();

		assertEquals(Optional.empty(), asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
		SwingUtilities.invokeAndWait(() -> assertFalse(dialog.isShowing()));
	}

	private FutureTask<Optional<String>> ask(final Locale locale)
	{
		return AskingWindow.onTheEventThread(() -> ContactNameQuestion.ASK.ask(window.panel(),
			address, WalletNetwork.TESTNET, locale));
	}
}
