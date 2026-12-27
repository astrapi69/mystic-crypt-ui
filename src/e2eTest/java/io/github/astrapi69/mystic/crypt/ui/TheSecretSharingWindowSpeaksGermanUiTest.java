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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPasswordField;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The window of the secret sharing plugin, its menu item and what it answers, in a German run
 * (#150)
 */
class TheSecretSharingWindowSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String TOOL = "Teilen und Zusammensetzen";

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
		installPluginRequiringItBuilt(SECRET_SHARING_ZIP);
		File databaseFile = new File(tempHome, "german-sharing.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		tool = new JInternalFrameFixture(robot, application.openNewPluginTool(TOOL, TOOL));
	}

	@Test
	@DisplayName("the window has German labels and buttons that fit")
	void theWindow_isShownInGerman()
	{
		JInternalFrame window = tool.target();

		List<String> shown = GuiActionRunner.execute(() -> textsIn(window));
		assertEquals(List.of(),
			List.of("Geheimnis:", "oder Datei:", "die Datei statt des Geheimnisses oben teilen",
				"Nötige Anteile:", "Erzeugte Anteile:", "Teilen", "Anteile speichern", "Anteile:",
				"Zusammensetzen", "Anteile laden", "Zusammengesetzt:", "Schreiben nach:",
				"Zusammengesetztes Geheimnis speichern").stream()
				.filter(text -> !shown.contains(text)).toList(),
			"missing among " + shown);
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));
	}

	@Test
	@DisplayName("splitting and combining are answered in German")
	void splittingAndCombining_areAnsweredInGerman()
	{
		click("btnSplit");
		assertEquals("nicht geteilt: es gibt kein Geheimnis zum Teilen", answer());

		GuiActionRunner.execute(
			() -> robot.finder().findByName(tool.target(), "pwdSecret", JPasswordField.class)
				.setText(TestPasswords.throwaway()));
		click("btnSplit");
		assertEquals("5 Anteile, 3 davon reichen - bewahre sie getrennt auf", answer());

		String shares = GuiActionRunner.execute(() -> tool.textBox("txtShares").target().getText());
		type("txtShares", shares.lines().limit(2).collect(Collectors.joining("\n")));
		click("btnCombine");
		assertEquals("nicht zusammengesetzt: dafür sind 3 Anteile nötig, und es sind 2", answer());

		type("txtShares", shares);
		click("btnCombine");
		assertTrue(answer().matches("\\d+ Bytes zusammengesetzt"), answer());
	}

	private void click(final String button)
	{
		GuiActionRunner.execute(() -> tool.button(button).target().doClick());
		robot.waitForIdle();
	}

	private void type(final String field, final String text)
	{
		GuiActionRunner.execute(() -> tool.textBox(field).target().setText(text));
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
