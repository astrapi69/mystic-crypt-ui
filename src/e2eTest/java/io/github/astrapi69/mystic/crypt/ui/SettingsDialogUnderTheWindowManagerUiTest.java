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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The window manager of the UI test display sometimes leaves the settings dialog unmanaged, an
 * empty frame over it taking the click (#962). The step that clicks a settings tab checks for that
 * and hides and shows the dialog again, counting each repair.
 */
class SettingsDialogUnderTheWindowManagerUiTest extends AbstractUiTest
{

	/**
	 * The dialog is first brought under the window manager, as the step that clicks a tab does:
	 * read at once after the dialog opens, the check saw a window manager that had not yet mapped
	 * or activated it (the nightly runs 50462869186 and 50601099514 of 2026-12-19 and 2026-12-20,
	 * "no X window named 'Settings'" and "the window manager has no active window").
	 */
	@Test
	@DisplayName("a dialog the window manager manages is clicked without a repair (#962)")
	void aManagedDialogNeedsNoRepair() throws Exception
	{
		DialogFixture settings = openSettings();
		UiTestSpeed.awaitSettled(settings.target());
		UiTestSpeed.activate(settings.target());
		assertNull(WindowManagement.unmanagedReason("Settings"),
			"the settings dialog is not managed by the window manager");
		int before = WindowManagement.repairs();
		new ApplicationSteps(robot).selectSettingsTab(settings, "General");
		assertEquals(before, WindowManagement.repairs(),
			"a managed dialog was repaired, which counts as a lost state it was not in");
	}

	@Test
	@DisplayName("a dialog whose window was withdrawn is repaired and its tab is then selected (#962)")
	void aWithdrawnDialogIsRepairedAndTheTabIsSelected() throws Exception
	{
		DialogFixture settings = openSettings();
		String reason = withdraw(settings);
		int before = WindowManagement.repairs();
		new ApplicationSteps(robot).selectSettingsTab(settings, "General");
		assertEquals(before + 1, WindowManagement.repairs(),
			"the withdrawn dialog was not repaired");
		assertEquals(reason, WindowManagement.repairReasons().getLast(),
			"the reason of the repair is kept");
		assertNull(WindowManagement.unmanagedReason("Settings"),
			"the dialog is still not managed after the repair");
	}

	@Test
	@DisplayName("a dialog still not managed after the repair fails with both reasons instead of a click (#962)")
	void aDialogStillNotManagedAfterTheRepairFailsWithBothReasons() throws Exception
	{
		withdraw(openSettings());

		AssertionError failure = assertThrows(AssertionError.class,
			() -> WindowManagement.requireManaged("Settings", "the reason of the repair"));

		String message = failure.getMessage();
		assertTrue(message.contains("after the repair: no X window named 'Settings'"),
			"the failure says what is wrong now: " + message);
		assertTrue(message.contains("It was repaired because of: the reason of the repair"),
			"the failure says why the dialog was repaired: " + message);
	}

	/**
	 * The dialog can come up without a visible X window by itself, which is what #962 is about. In
	 * run 51931597184 of 2026-12-26 that happened to the dialog another test here was to withdraw,
	 * and it failed with "no visible X window to withdraw". The state is made on purpose here.
	 */
	@Test
	@DisplayName("a dialog that came up without a visible window is brought back before it is withdrawn (#962)")
	void aDialogWithoutAVisibleWindowIsBroughtBackBeforeItIsWithdrawn() throws Exception
	{
		DialogFixture settings = openSettings();
		withdraw(settings);

		withdraw(settings);

		new ApplicationSteps(robot).selectSettingsTab(settings, "General");
		assertNull(WindowManagement.unmanagedReason("Settings"),
			"the dialog is not managed after it was withdrawn twice and repaired");
	}

	/**
	 * Takes the dialog's X window away from the screen, once the window manager manages it. While
	 * the window manager is still showing it, there may be no visible X window to take away yet, or
	 * it may be shown after it was taken away, and nothing is wrong with the dialog then (run
	 * 51895641577 of 2026-12-26: the window that was to be withdrawn was managed).
	 *
	 * @param settings
	 *            the settings dialog
	 * @return why the window manager does not manage the dialog any more
	 */
	private static String withdraw(final DialogFixture settings)
	{
		UiTestSpeed.awaitSettled(settings.target());
		UiTestSpeed.activate(settings.target());
		String id = XServerScene
			.output(List.of("xdotool", "search", "--onlyvisible", "--name", "^Settings$")).strip()
			.split("\\R")[0];
		assertTrue(id.matches("\\d+"), "no visible X window to withdraw: " + id);
		XServerScene.output(List.of("xdotool", "windowunmap", "--sync", id));
		String reason = WindowManagement.unmanagedReason("Settings");
		assertNotNull(reason, "the withdrawn dialog is reported as managed");
		return reason;
	}

	private DialogFixture openSettings() throws Exception
	{
		String masterPassword = TestPasswords.throwaway();
		File databaseFile = new File(tempHome, "wm.mcrdb");
		createDatabaseFileHeadless(databaseFile, masterPassword);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, masterPassword);
		return application.openSettingsDialog();
	}
}
