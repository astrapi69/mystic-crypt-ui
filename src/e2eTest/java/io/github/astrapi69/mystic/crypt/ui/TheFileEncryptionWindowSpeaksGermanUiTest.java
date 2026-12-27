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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The window of the file encryption plugin, its menu item and what it answers, in a German run
 * (#150)
 */
class TheFileEncryptionWindowSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String PASSPHRASE = TestPasswords.throwaway();

	private static final String TOOL = "Verschlüsseln und Entschlüsseln";

	/** How long the key derivation may take on a loaded runner before the test gives up */
	private static final int ANSWER_TIMEOUT_MILLIS = 60_000;

	private JInternalFrameFixture tool;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void openTheTool() throws Exception
	{
		installPluginRequiringItBuilt(FILE_CRYPT_ZIP);
		File databaseFile = new File(tempHome, "german-file-crypt.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		tool = new JInternalFrameFixture(robot, application.openNewPluginTool(TOOL, TOOL));
	}

	@Test
	@DisplayName("both tabs have German labels and buttons that fit")
	void bothTabs_areShownInGerman()
	{
		JTabbedPane tabs = tool.tabbedPane("tabFileCrypt").target();
		assertEquals(List.of("Datei", "Text"), GuiActionRunner.execute(
			() -> IntStream.range(0, tabs.getTabCount()).mapToObj(tabs::getTitleAt).toList()));

		assertShown("Datei:", "Schreiben nach:", "Passphrase:", "Wiederholen (zum Verschlüsseln):",
			"Verschlüsseln", "Entschlüsseln", "Abbrechen", "Text:", "Verschlüsselt (Base64):");
		showTab(1);
		assertShown();
	}

	@Test
	@DisplayName("encrypting and decrypting a file are answered in German")
	void aFile_isAnsweredInGerman() throws Exception
	{
		press("btnEncryptFile");
		assertEquals("nicht verschlüsselt: eine Passphrase wird gebraucht", answer());

		File source = new File(tempHome, "brief.txt");
		Files.writeString(source.toPath(), "content");
		type("txtSourceFile", source.getAbsolutePath());
		secret("pwdFile", PASSPHRASE);
		press("btnEncryptFile");
		assertEquals("nicht verschlüsselt: die beiden Passphrasen sind nicht gleich", answer());

		secret("pwdFileRepeated", PASSPHRASE);
		press("btnEncryptFile");
		assertEquals("nach brief.txt.mcenc verschlüsselt", answer());

		type("txtSourceFile", new File(tempHome, "brief.txt.mcenc").getAbsolutePath());
		type("txtTargetFile", source.getAbsolutePath());
		press("btnDecryptFile");
		assertEquals(
			"nicht entschlüsselt: „" + source.getAbsolutePath()
				+ "“ gibt es schon - nimm einen anderen Namen oder entferne die Datei zuerst",
			answer());

		type("txtTargetFile", new File(tempHome, "zurück.txt").getAbsolutePath());
		secret("pwdFile", PASSPHRASE + "?");
		press("btnDecryptFile");
		assertEquals(
			"nicht entschlüsselt: die Passphrase ist falsch oder die Daten wurden verändert",
			answer());

		secret("pwdFile", PASSPHRASE);
		press("btnDecryptFile");
		assertEquals("nach zurück.txt entschlüsselt", answer());
		assertEquals("content", Files.readString(new File(tempHome, "zurück.txt").toPath()));
	}

	@Test
	@DisplayName("encrypting and decrypting a text are answered in German")
	void aText_isAnsweredInGerman()
	{
		showTab(1);
		type("txtPlainText", "zwölf Worte");
		secret("pwdText", PASSPHRASE);
		secret("pwdTextRepeated", PASSPHRASE);
		press("btnEncryptText");
		assertEquals("11 Zeichen verschlüsselt", answer());

		press("btnDecryptText");
		assertEquals("11 Zeichen entschlüsselt", answer());

		type("txtEncryptedText", "?");
		press("btnDecryptText");
		assertEquals(
			"nicht entschlüsselt: das hat dieses Werkzeug nicht verschlüsselt: es ist nicht"
				+ " einmal Base64",
			answer());
	}

	private void assertShown(final String... texts)
	{
		JInternalFrame window = tool.target();
		List<String> shown = GuiActionRunner.execute(() -> textsIn(window));
		assertEquals(List.of(),
			List.of(texts).stream().filter(text -> !shown.contains(text)).toList(),
			"missing among " + shown);
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));
	}

	private void showTab(final int index)
	{
		GuiActionRunner
			.execute(() -> tool.tabbedPane("tabFileCrypt").target().setSelectedIndex(index));
		robot.waitForIdle();
	}

	private void press(final String button)
	{
		GuiActionRunner.execute(() -> tool.button(button).target().doClick());
		// looked up in this window: one of an earlier case may still be in the hierarchy
		JButton cancel = robot.finder().findByName(tool.target(), "btnCancelFileCrypt",
			JButton.class, false);
		Pause.pause(new Condition("the file encryption window answers the press of " + button)
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(() -> !cancel.isShowing());
			}
		}, ANSWER_TIMEOUT_MILLIS);
		robot.waitForIdle();
	}

	private void type(final String field, final String text)
	{
		GuiActionRunner.execute(() -> tool.textBox(field).target().setText(text));
	}

	private void secret(final String field, final String text)
	{
		GuiActionRunner.execute(() -> robot.finder()
			.findByName(tool.target(), field, JPasswordField.class).setText(text));
	}

	private String answer()
	{
		return GuiActionRunner.execute(() -> tool.label("lblResult").target().getText());
	}

	private static List<String> textsIn(final Component component)
	{
		List<String> texts = new ArrayList<>();
		if (component instanceof JLabel label)
		{
			texts.add(label.getText());
		}
		if (component instanceof AbstractButton button)
		{
			texts.add(button.getText());
		}
		if (component instanceof Container container)
		{
			for (Component child : container.getComponents())
			{
				texts.addAll(textsIn(child));
			}
		}
		return texts;
	}
}
