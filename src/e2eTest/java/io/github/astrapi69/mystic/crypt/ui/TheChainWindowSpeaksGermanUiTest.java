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

import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The window that lists the blocks of a chain, in a German run (#150)
 */
class TheChainWindowSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String TITLE = "Kette anzeigen";

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@Test
	@DisplayName("the window has German labels and columns that fit, and says in German how many blocks it lists")
	void theWindow_isShownInGerman() throws Exception
	{
		installPluginRequiringItBuilt(LETHENON_ZIP);
		File chainFile = LethenonTestChains.payingTheWallet(Wallet.create(), tempHome);
		File databaseFile = new File(tempHome, "german-chain.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		JInternalFrame window = application.openNewPluginTool(TITLE, TITLE);
		JInternalFrameFixture tool = new JInternalFrameFixture(robot, window);

		assertEquals(List.of(),
			ShownTexts.missingIn(window, "Kettendatei:", "Blöcke anzeigen", "Höhe", "Wortspiel",
				"Gezahlt an", "Überweisungen", "Zeit (UTC)", "Schwierigkeit"),
			() -> "missing among " + ShownTexts.in(window));
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));

		GuiActionRunner.execute(
			() -> tool.textBox("txtChainFile").target().setText(chainFile.getAbsolutePath()));
		SwingUtilities.invokeLater(() -> tool.button("btnShowBlocks").target().doClick());
		Pause.pause(new Condition("the window lists the three blocks")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner
					.execute(() -> tool.table("tblBlocks").target().getRowCount()) == 3;
			}
		}, 20000);
		assertEquals("die Kette wurde angenommen: 3 Blöcke",
			GuiActionRunner.execute(() -> tool.label("lblResult").target().getText()));
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));
	}
}
