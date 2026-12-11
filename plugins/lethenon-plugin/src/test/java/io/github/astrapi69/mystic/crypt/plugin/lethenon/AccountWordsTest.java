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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.lethenon.SignatureSuite;

/**
 * The tool windows name an account without its signature scheme and a recipient without the word
 * "key" (A3 of #804, option 2, decided on 2026-12-10): "your account" for Ed25519, "your
 * quantum-safe account" for ML-DSA-65, "an account (seen on the chain)" and "an address (paid
 * privately)" for the two kinds of recipient, in English and in German
 */
class AccountWordsTest
{

	/** The words a person needs to know signature schemes or keys for, in both bundles */
	private static final List<String> TECHNICAL_WORDS = List.of("Ed25519", "ML-DSA", "account key",
		"Kontoschlüssel", "published address", "veröffentlichte Adresse");

	@ParameterizedTest(name = "{0}: {1} pays as \"{2}\"")
	@CsvSource(delimiter = '|', value = { "en|ED25519|your account",
			"en|ML_DSA_65|your quantum-safe account", "de|ED25519|deinem Konto",
			"de|ML_DSA_65|deinem quantensicheren Konto" })
	void theSendWindow_namesThePayingAccountWithoutItsScheme(final String language,
		final SignatureSuite suite, final String expected)
	{
		LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK,
			LethenonVault.current(), SendConfirmation.ASK, Locale.of(language));

		assertEquals(expected, shownIn(namedIn(panel, "cbxSuite"), suite));
	}

	@ParameterizedTest(name = "{0}: {1} is \"{2}\"")
	@CsvSource(delimiter = '|', value = { "en|ACCOUNT_KEY|an account (seen on the chain)",
			"en|PUBLISHED_ADDRESS|an address (paid privately)",
			"de|ACCOUNT_KEY|ein Konto (in der Kette sichtbar)",
			"de|PUBLISHED_ADDRESS|eine Adresse (privat bezahlt)" })
	void theSendWindow_namesTheKindOfRecipientByWhatTheChainShows(final String language,
		final RecipientKind kind, final String expected)
	{
		LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK,
			LethenonVault.current(), SendConfirmation.ASK, Locale.of(language));

		assertEquals(expected, shownIn(namedIn(panel, "cbxRecipientKind"), kind));
	}

	@ParameterizedTest(name = "{0}: \"{1}\" and \"{2}\"")
	@CsvSource(delimiter = '|', value = { "en|Your account:|Your quantum-safe account:",
			"de|Dein Konto:|Dein quantensicheres Konto:" })
	void theBalanceWindow_labelsBothAccountsWithoutTheirScheme(final String language,
		final String first, final String second)
	{
		Locale before = Locale.getDefault();
		Locale.setDefault(Locale.of(language));
		try
		{
			List<String> labels = labelsIn(new LethenonBalancePanel());

			assertEquals(
				List.of(first, second), labels.stream()
					.filter(label -> label.equals(first) || label.equals(second)).toList(),
				"the Ed25519 account first, then the ML-DSA-65 account: " + labels);
		}
		finally
		{
			Locale.setDefault(before);
		}
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/lethenon/messages.properties", "/lethenon/messages_de.properties" })
	void noTextOfThePlugin_namesASignatureSchemeOrAKey(final String bundle) throws IOException
	{
		Properties texts = new Properties();
		try (InputStream stream = AccountWordsTest.class.getResourceAsStream(bundle))
		{
			assertNotNull(stream, bundle);
			texts.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
		}
		List<String> technical = texts.stringPropertyNames().stream().sorted().filter(
			key -> TECHNICAL_WORDS.stream().anyMatch(word -> texts.getProperty(key).contains(word)))
			.toList();

		assertTrue(texts.size() > 100, "the bundle was read: " + texts.size() + " texts");
		assertTrue(technical.isEmpty(), "texts naming a scheme or a key: " + technical);
	}

	private static String shownIn(final JComboBox<?> comboBox, final Object value)
	{
		@SuppressWarnings({ "unchecked", "rawtypes" })
		Component rendered = ((JComboBox)comboBox).getRenderer()
			.getListCellRendererComponent(new JList<>(), value, 0, false, false);
		return ((JLabel)rendered).getText();
	}

	private static JComboBox<?> namedIn(final Container container, final String name)
	{
		JComboBox<?> found = comboBoxNamed(container, name);
		if (found == null)
		{
			throw new IllegalStateException("no combo box named " + name);
		}
		return found;
	}

	private static JComboBox<?> comboBoxNamed(final Container container, final String name)
	{
		for (Component child : container.getComponents())
		{
			if (name.equals(child.getName()) && child instanceof JComboBox<?> comboBox)
			{
				return comboBox;
			}
			JComboBox<?> inner = child instanceof Container nested
				? comboBoxNamed(nested, name)
				: null;
			if (inner != null)
			{
				return inner;
			}
		}
		return null;
	}

	private static List<String> labelsIn(final Container container)
	{
		List<String> labels = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel label && label.getText() != null)
			{
				labels.add(label.getText());
			}
			if (child instanceof Container inner)
			{
				labels.addAll(labelsIn(inner));
			}
		}
		return labels;
	}
}
