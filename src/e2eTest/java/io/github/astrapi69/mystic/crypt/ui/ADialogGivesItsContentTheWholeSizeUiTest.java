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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Window;
import java.io.File;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.pw.GeneratePasswordDialog;
import io.github.astrapi69.mystic.crypt.ui.screen.CentredPanelDialog;

/**
 * The size a dialog is given is the size of its content. How wide the frame around it is, the
 * desktop decides, and it says so only after the window is there. A size that includes the frame
 * left the content of "Create your master key" 838 of 840 pixels in one run and 830 in another, and
 * 830 were too few for the German texts (#1535)
 */
class ADialogGivesItsContentTheWholeSizeUiTest extends AbstractUiTest
{

	@Test
	@DisplayName("creating a database, its key file and a password: the frame takes nothing from the content")
	void theDialogsOfANewDatabase_giveTheirContentTheWholeSize()
	{
		CreateMasterKeySteps newDatabase = launchApplication()
			.startNewDatabase(new File(tempHome, "whole-size.mcrdb"));
		assertContentHas(840, 520, newDatabase.dialog().target());

		newDatabase.checkMasterPassword().typeMasterPasswordWithRepeat(TestPasswords.throwaway());
		SwingUtilities
			.invokeLater(() -> newDatabase.dialog().button("btnGeneratePw").target().doClick());
		JDialog generator = (JDialog)findDialog(GeneratePasswordDialog.dialogTitle()).target();
		assertContentHas(600, 420, generator);
		GuiActionRunner.execute(generator::dispose);

		DialogFixture newKey = newDatabase.checkKeyFile().generateAKeyNamed("whole-size.pem");
		assertContentHas(950, 560, newKey.target());
	}

	@Test
	@DisplayName("content that needs more than the size it is given gets what it needs")
	void contentThatNeedsMore_getsIt()
	{
		JPanel wide = new JPanel();
		wide.setMinimumSize(new Dimension(1000, 100));
		JFrame owner = GuiActionRunner.execute(() -> new JFrame("owner"));
		CentredPanelDialog<String> dialog = GuiActionRunner
			.execute(() -> new CentredPanelDialog<>(owner, "wide", false, BaseModel.of(""))
			{
				@Override
				protected JPanel newContent(final IModel<String> model)
				{
					return wide;
				}
			});
		GuiActionRunner.execute(() -> {
			dialog.sizeToContent(300, 200);
			dialog.setVisible(true);
		});

		assertContentHas(1000, 200, dialog);
		GuiActionRunner.execute(owner::dispose);
	}

	private DialogFixture findDialog(final String title)
	{
		return WindowFinder.findDialog(new GenericTypeMatcher<JDialog>(JDialog.class)
		{
			@Override
			protected boolean isMatching(final JDialog candidate)
			{
				return title.equals(candidate.getTitle()) && candidate.isShowing();
			}
		}).withTimeout(10, TimeUnit.SECONDS).using(robot);
	}

	private static void assertContentHas(final int width, final int height, final Window dialog)
	{
		UiTestSpeed.awaitSettled(dialog);
		Dimension content = GuiActionRunner
			.execute(() -> ((RootPaneContainer)dialog).getContentPane().getSize());
		Dimension needed = GuiActionRunner
			.execute(() -> ((RootPaneContainer)dialog).getContentPane().getMinimumSize());
		assertTrue(
			Math.max(width, needed.width) <= content.width
				&& Math.max(height, needed.height) <= content.height,
			() -> dialog.getName() + " has " + content.width + "x" + content.height
				+ " pixels for its content, not the " + width + "x" + height + " it is given and "
				+ needed.width + "x" + needed.height + " it needs");
	}
}
