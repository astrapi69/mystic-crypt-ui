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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.awt.Component;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

/**
 * The settings dialog of the installed application, File &gt; Settings, on its tab General (#1004,
 * #1427)
 */
final class SettingsSteps
{

	private static final String SETTINGS_ITEM = "global.menu.file.settings";
	private static final String SETTINGS_TITLE = "Settings";
	private static final String GENERAL_TAB = "General";

	private final Robot robot;

	SettingsSteps(final Robot robot)
	{
		this.robot = robot;
	}

	/**
	 * Opens the dialog through the File menu and shows its tab General
	 *
	 * @return the dialog
	 */
	DialogFixture open()
	{
		JMenuItem settings = SwingSteps.enabledMenuItem(robot, SETTINGS_ITEM);
		SwingUtilities.invokeLater(settings::doClick);
		DialogFixture dialog = SwingSteps.awaitDialog(robot, SETTINGS_TITLE);
		SwingSteps.showTab(robot, dialog.target(), GENERAL_TAB);
		return dialog;
	}

	/**
	 * Finds a component of the dialog by its name
	 *
	 * @param dialog
	 *            the open dialog
	 * @param name
	 *            the component's name
	 * @param type
	 *            the component's type
	 * @param <T>
	 *            the type
	 * @return the component
	 */
	<T extends Component> T field(final DialogFixture dialog, final String name,
		final Class<T> type)
	{
		return SwingSteps.named(robot, dialog.target(), name, type);
	}

	/**
	 * Selects the item of a combo box whose text is the one given. A text no item has is an error:
	 * a combo box ignores a choice it does not know
	 *
	 * @param dialog
	 *            the open dialog
	 * @param name
	 *            the combo box's name
	 * @param text
	 *            the item's text
	 */
	void choose(final DialogFixture dialog, final String name, final String text)
	{
		JComboBox<?> choices = field(dialog, name, JComboBox.class);
		GuiActionRunner.execute(() -> {
			for (int index = 0; index < choices.getItemCount(); index++)
			{
				if (text.equals(String.valueOf(choices.getItemAt(index))))
				{
					choices.setSelectedIndex(index);
					return;
				}
			}
			throw new IllegalStateException("the settings' " + name + " offers no " + text);
		});
		robot.waitForIdle();
	}

	/**
	 * Closes the dialog with its Close button, which is what writes the settings
	 *
	 * @param dialog
	 *            the open dialog
	 */
	void close(final DialogFixture dialog)
	{
		SwingSteps.clickLater(field(dialog, "btnCloseSettings", JButton.class));
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + SETTINGS_TITLE);
	}
}
