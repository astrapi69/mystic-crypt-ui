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
import java.util.ArrayList;
import java.util.List;

import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.action.NewSettingsFrameAction;

/**
 * No text of the settings dialog is cut off, on any of its tabs and in looks whose fonts and
 * borders differ. The subclasses give the language, since a JVM speaks one
 */
abstract class AbstractSettingsAreReadableUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@ParameterizedTest(name = "{0}")
	@DisplayName("every text of the settings dialog is readable")
	@ValueSource(strings = { "com.formdev.flatlaf.FlatLightLaf",
			"javax.swing.plaf.metal.MetalLookAndFeel",
			"javax.swing.plaf.nimbus.NimbusLookAndFeel" })
	void everyTextOfTheSettings_isReadable(final String look) throws Exception
	{
		File databaseFile = new File(tempHome, "readable-settings.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		SwingUtilities.invokeAndWait(() -> switchTo(look));
		DialogFixture settings = application.openSettingsDialog();
		JTabbedPane tabs = settings.tabbedPane("tabSettings").target();

		List<String> defects = new ArrayList<>();
		for (int index = 0; index < 3; index++)
		{
			int tab = index;
			String title = GuiActionRunner.execute(() -> {
				tabs.setSelectedIndex(tab);
				return tabs.getTitleAt(tab);
			});
			robot.waitForIdle();
			CutOffContent.onceLaidOut(settings.target())
				.forEach(defect -> defects.add(title + ": " + defect));
		}

		assertEquals(List.of(), defects,
			"of the dialog " + NewSettingsFrameAction.dialogTitle() + " in " + look);
	}

	private static void switchTo(final String look)
	{
		try
		{
			UIManager.setLookAndFeel(look);
		}
		catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException exception)
		{
			throw new IllegalStateException("the look " + look + " is not there", exception);
		}
	}
}
