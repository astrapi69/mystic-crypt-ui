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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.api.obfuscation.rule.Operation;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyStringDecryptor;
import io.github.astrapi69.mystic.crypt.key.PublicKeyStringEncryptor;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCrypt;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.character.ObfuscationOperationRulePanel;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.character.OperationRulePanel;

/**
 * What the operated obfuscation window says when it cannot do what a button stands for. It used to
 * throw into the event thread or to write a line into the log, so the click did nothing, and an
 * empty rule table copied the text over as if it had been obfuscated.
 */
class OperatedWindowSaysWhatFailedTest
{

	private static final long DIALOG_TIMEOUT_MILLIS = 10_000;

	private static KeyPair keyOfThisVault;

	private static KeyPair keyOfAnotherVault;

	@TempDir
	Path directory;

	private OperationRulePanel window;

	/** What a dialog said */
	record Said(String title, String text) {
	}

	/** The vault's encryption with a real key pair, as the host does it with the key file */
	record KeyFile(KeyPair keyPair) implements VaultKeyCrypt {

		@Override
		public boolean isAvailable()
		{
			return true;
		}

		@Override
		public byte[] encrypt(final String plainText)
		{
			return call(() -> new PublicKeyStringEncryptor(keyPair.getPublic()).encrypt(plainText));
		}

		@Override
		public String decrypt(final byte[] encrypted)
		{
			return call(
				() -> new PrivateKeyStringDecryptor(keyPair.getPrivate()).decrypt(encrypted));
		}

		private static <T> T call(final Callable<T> operation)
		{
			try
			{
				return operation.call();
			}
			catch (Exception failure)
			{
				throw new IllegalStateException(failure);
			}
		}
	}

	/** A file the import cannot take, and what is said about it */
	record Unusable(String name, byte[] content, String said) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	@BeforeAll
	static void makeTheKeys() throws Exception
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
		keyOfThisVault = KeyPairFactory.newKeyPair("RSA");
		keyOfAnotherVault = KeyPairFactory.newKeyPair("RSA");
	}

	@BeforeEach
	void openTheWindow()
	{
		ObfuscationVaultKey.current().connect(new KeyFile(keyOfThisVault));
		window = new OperationRulePanel();
	}

	@AfterEach
	void takeTheKeyBack()
	{
		ObfuscationVaultKey.current().connect(null);
	}

	@ParameterizedTest(name = "\"{0}\" is {1}")
	@CsvSource(delimiter = '|', value = { "0,4 | 0 4", "0;4 | 0 4", "4,,0; | 0 4",
			"2147483647 | 2147483647", "'' | ''", "',;' | ''" })
	@DisplayName("the indexes may be separated by commas or semicolons, the two signs the field takes")
	void bothSeparatorsTheFieldTakes_separate(final String typed, final String positions)
	{
		type("a", "x", typed);

		window.getSimpleRulePanel().getBtnAdd().doClick();

		assertEquals(positions, String.join(" ", rules().get(0).getValue().getIndexes().stream()
			.sorted().map(String::valueOf).toList()));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "2147483648", "0,99999999999", "7;99999999999,1" })
	@DisplayName("a number no text has a position for is named, and what was typed stays")
	void anIndexNoTextHas_isNamed_andNothingIsAdded(final String typed) throws Exception
	{
		type("a", "x", typed);

		Said said = whatIsSaidAfter(window.getSimpleRulePanel().getBtnAdd());

		assertEquals("Index is not a position", said.title());
		assertTrue(
			said.text().contains(
				typed.contains("99999999999") ? "99999999999 is not" : "2147483648 is not"),
			said.text());
		assertTrue(rules().isEmpty(), "nothing was added");
		assertEquals("a", window.getSimpleRulePanel().getTxtOriginalChar().getText());
		assertEquals("x", window.getSimpleRulePanel().getTxtRelpaceWith().getText());
		assertEquals(typed, window.getSimpleRulePanel().getTxtIndexes().getText());
	}

	@Test
	@DisplayName("an edited rule keeps its values when the new indexes are refused")
	void anEditedRule_keepsItsValues_whenItsIndexesAreRefused() throws Exception
	{
		type("a", "x", "0,3");
		window.getSimpleRulePanel().getBtnAdd().doClick();
		ObfuscationOperationRule<Character, Character> rule = rules().get(0).getValue();
		window.getSimpleRulePanel().onEditObfuscationOperationRule(rule);
		type("a", "y", "99999999999");

		Said said = whatIsSaidAfter(window.getSimpleRulePanel().getBtnAdd());

		assertEquals("Index is not a position", said.title());
		assertEquals('x', rule.getReplaceWith());
		assertEquals(Set.of(0, 3), rule.getIndexes());
	}

	static Stream<Unusable> filesTheImportCannotTake() throws Exception
	{
		String table = ObfuscationRuleTableXml.toXml(new ArrayList<>());
		byte[] damaged = new KeyFile(keyOfThisVault).encrypt(table);
		damaged[damaged.length / 2] ^= 1;
		return Stream.of(
			new Unusable("exported in another database",
				new KeyFile(keyOfAnotherVault).encrypt(table), "could not be decrypted"),
			new Unusable("damaged", damaged, "could not be decrypted"),
			new Unusable("not encrypted", "a=x".getBytes(StandardCharsets.UTF_8),
				"could not be decrypted"),
			new Unusable("empty", new byte[0], "could not be decrypted"),
			new Unusable("a text and no rule table",
				new KeyFile(keyOfThisVault).encrypt("not a rule table"), "holds no rule table"),
			new Unusable("a character and no rule table",
				new KeyFile(keyOfThisVault).encrypt("<char>a</char>"), "holds no rule table"),
			new Unusable("not there", null, "could not be read"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("filesTheImportCannotTake")
	@DisplayName("a file that cannot be imported is refused with the reason, and the table stays")
	void aFileThatCannotBeImported_isRefusedWithTheReason(final Unusable unusable) throws Exception
	{
		type("a", "x", "");
		window.getSimpleRulePanel().getBtnAdd().doClick();
		File file = directory.resolve("rules.obf").toFile();
		if (unusable.content() != null)
		{
			Files.write(file.toPath(), unusable.content());
		}

		Said said = whatIsSaidAfterChoosing(file, window.getSimpleRuleTablePanel().getBtnImport());

		assertEquals("Rule table not imported", said.title());
		assertTrue(said.text().contains(unusable.said()), said.text());
		assertTrue(said.text().contains("rules.obf"), said.text());
		assertFalse(said.text().contains("null"), said.text());
		assertEquals(1, rules().size(), "the table stays as it was");
	}

	@Test
	@DisplayName("a table that cannot be written is said with the reason")
	void aTableThatCannotBeWritten_isSaidWithTheReason() throws Exception
	{
		File file = directory.resolve("not-there").resolve("rules.obf").toFile();

		Said said = whatIsSaidAfterChoosing(file, window.getSimpleRuleTablePanel().getBtnExport());

		assertEquals("Rule table not exported", said.title());
		assertTrue(said.text().contains("rules.obf"), said.text());
		assertFalse(said.text().contains("null"), said.text());
		assertFalse(file.exists());
	}

	@Test
	@DisplayName("Obfuscate and Disentangle say that there is no rule, and the text stays where it is")
	void anEmptyRuleTable_isSaid_andTheTextStays() throws Exception
	{
		JTextArea left = window.getEnDecryptPanel().getTxtToEncrypt();
		JTextArea right = window.getEnDecryptPanel().getTxtEncrypted();
		left.setText("cab");

		Said obfuscate = whatIsSaidAfter(window.getEnDecryptPanel().getBtnEncrypt());

		assertEquals("No obfuscation rules", obfuscate.title());
		assertEquals("cab", left.getText());
		assertEquals("", right.getText());

		left.setText("");
		right.setText("cxb");

		Said disentangle = whatIsSaidAfter(window.getEnDecryptPanel().getBtnDecrypt());

		assertEquals("No obfuscation rules", disentangle.title());
		assertEquals("", left.getText());
		assertEquals("cxb", right.getText());
	}

	private void type(final String original, final String replacement, final String indexes)
	{
		ObfuscationOperationRulePanel form = window.getSimpleRulePanel();
		form.getTxtOriginalChar().setText(original);
		form.getTxtRelpaceWith().setText(replacement);
		form.getTxtIndexes().setText(indexes);
		form.getCmbOperation().setSelectedItem(Operation.UPPERCASE);
	}

	private List<RuleTableRow<Character, ObfuscationOperationRule<Character, Character>>> rules()
	{
		return window.getModelObject().getTableModel().getData();
	}

	/** Presses the button, reads the message that opens and closes it */
	private static Said whatIsSaidAfter(final AbstractButton button) throws Exception
	{
		// not waited for: the click blocks the event thread until the dialog is closed
		SwingUtilities.invokeLater(button::doClick);
		return first("message", OperatedWindowSaysWhatFailedTest::readAndCloseTheMessage);
	}

	private static Said whatIsSaidAfterChoosing(final File file, final AbstractButton button)
		throws Exception
	{
		SwingUtilities.invokeLater(button::doClick);
		JFileChooser chooser = first("file dialog", () -> inAnOpenDialog(JFileChooser.class));
		// not waited for either: the message opens while the choice is still being handled
		SwingUtilities.invokeLater(() -> {
			chooser.setSelectedFile(file);
			chooser.approveSelection();
		});
		return first("message", OperatedWindowSaysWhatFailedTest::readAndCloseTheMessage);
	}

	/** What the look answers first, asked on the event thread until it answers something */
	private static <T> T first(final String what, final Supplier<T> look) throws Exception
	{
		long deadline = System.currentTimeMillis() + DIALOG_TIMEOUT_MILLIS;
		AtomicReference<T> seen = new AtomicReference<>();
		while (seen.get() == null && System.currentTimeMillis() < deadline)
		{
			SwingUtilities.invokeAndWait(() -> seen.set(look.get()));
			Thread.sleep(50);
		}
		if (seen.get() == null)
		{
			throw new AssertionError(
				"no " + what + " opened within " + DIALOG_TIMEOUT_MILLIS + " ms");
		}
		return seen.get();
	}

	private static Said readAndCloseTheMessage()
	{
		JOptionPane message = inAnOpenDialog(JOptionPane.class);
		if (message == null)
		{
			return null;
		}
		JDialog dialog = (JDialog)SwingUtilities.getWindowAncestor(message);
		Said said = new Said(dialog.getTitle(), String.valueOf(message.getMessage()));
		dialog.dispose();
		return said;
	}

	private static <T extends Component> T inAnOpenDialog(final Class<T> type)
	{
		for (Window candidate : Window.getWindows())
		{
			if (candidate instanceof JDialog dialog && dialog.isShowing())
			{
				T found = in(dialog, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static <T extends Component> T in(final Container container, final Class<T> type)
	{
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child))
			{
				return type.cast(child);
			}
			T found = child instanceof Container inner ? in(inner, type) : null;
			if (found != null)
			{
				return found;
			}
		}
		return null;
	}
}
