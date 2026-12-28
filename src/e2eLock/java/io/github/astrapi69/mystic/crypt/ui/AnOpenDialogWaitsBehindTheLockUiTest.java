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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Dialog;
import java.awt.Point;
import java.io.File;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.MouseButton;
import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.lock.IdleLockDecision;
import io.github.astrapi69.mystic.crypt.lock.IdleLockWatchdog;

/**
 * A dialog that is open when the workspace locks waits behind the lock: it keeps what was typed
 * into it (#303), shows the cover until the unlock and goes on after it.
 * <p>
 * The menu of the main window cannot be reached over a modal dialog, so it is the automatic lock
 * that meets an open one. It is fired over a clock this test moves, against the real frame.
 * <p>
 * Up to 8.18.2 a dialog that was open at the lock stayed usable once the unlock prompt was
 * cancelled (GHSA-xqwc-wffv-3r2x). Two tests do what was possible then, with the mouse where the
 * button was.
 */
class AnOpenDialogWaitsBehindTheLockUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String ENTRY_PASSWORD = TestPasswords.throwaway();

	private static final String ORIGINAL_TITLE = "TheEntry";

	private static final String TYPED_TITLE = "TheEntryRenamed";

	private ApplicationSteps application;

	private FrameFixture frame;

	@BeforeEach
	void openADatabaseWithAnEntry() throws Exception
	{
		File databaseFile = new File(tempHome, "behind-the-lock.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, ORIGINAL_TITLE, "the-user", ENTRY_PASSWORD);
		application.saveDatabase();
		application.selectEntryRowByTitle(frame, ORIGINAL_TITLE);
	}

	@Test
	@DisplayName("the edit dialog is covered while locked, its button leads to the unlock, and the edit goes on after it")
	void theEditDialog_isCovered_andGoesOnAfterTheUnlock()
	{
		DialogFixture editor = application.openTheEditDialogAndType(frame, TYPED_TITLE);
		assertFalse(ScreenText.nothingOnScreenShows(TYPED_TITLE),
			"it is on screen before the lock");

		theIdleLockRuns();
		application.cancelUnlock();

		assertAll(() -> assertTrue(editor.target().isShowing(), "the dialog is still open"),
			() -> assertTrue(
				ScreenText.nothingOnScreenShows(ORIGINAL_TITLE, TYPED_TITLE, ENTRY_PASSWORD),
				"while locked no window shows the entry"));

		press(robot.finder().findByName(editor.target(), "btnUnlockFromTheCover", JButton.class));
		application.unlockWorkspace(MASTER_PASSWORD);

		assertEquals(TYPED_TITLE,
			GuiActionRunner.execute(() -> editor.textBox("txtEntryName").target().getText()));
		press(editor.button(JButtonMatcher.withText("OK")).target());
		awaitClosed(editor.target());
		application.selectTreeRow(frame, 0);
		assertFalse(ScreenText.nothingOnScreenShows(TYPED_TITLE), "the entry table shows the edit");
	}

	@Test
	@DisplayName("the export dialog is covered while locked and comes back with the unlock")
	void theExportDialog_isCovered_andComesBack()
	{
		String typed = TestPasswords.throwaway();
		DialogFixture export = openTheExportDialogAndType(typed);

		theIdleLockRuns();

		assertFalse(showsItsContent(export), "the content of the dialog while locked");

		application.unlockWorkspace(MASTER_PASSWORD);

		assertTrue(showsItsContent(export), "the content of the dialog after the unlock");
		assertEquals(typed,
			GuiActionRunner.execute(() -> export.textBox("txtPassword").target().getText()));
	}

	@Test
	@DisplayName("a dialog behind the lock closes with the vault when that is closed after its time")
	void aDialogBehindTheLock_closesWithTheVault()
	{
		DialogFixture export = openTheExportDialogAndType(TestPasswords.throwaway());

		theIdleLockRuns();
		theTimedCloseRuns();

		awaitClosed(export.target());
		assertFalse(GuiActionRunner.execute(
			() -> MysticCryptApplicationFrame.getInstance().asLockableWorkspace().aVaultIsOpen()),
			"the vault is closed");
		assertFalse(GuiActionRunner.execute(() -> export.target().isDisplayable()),
			"and the dialog is gone, not only hidden");
	}

	@Test
	@DisplayName("behind the lock a click where \"show password\" was shows no password")
	void aClickWhereShowPasswordWas_showsNoPassword()
	{
		DialogFixture editor = application.openTheEditDialogAndType(frame, TYPED_TITLE);
		JPasswordField password = robot.finder().findByName(editor.target(), "txtPassword",
			JPasswordField.class);
		Point showPassword = centreOnTheScreen(editor.button("btnShowPassword").target());
		assertNotEquals(0, echoCharOf(password), "the password is hidden before the lock");

		theIdleLockRuns();
		application.cancelUnlock();
		robot.click(showPassword, MouseButton.LEFT_BUTTON, 1);
		robot.waitForIdle();

		assertAll(
			() -> assertNotEquals(0, echoCharOf(password),
				"the password is hidden after the click"),
			() -> assertTrue(ScreenText.nothingOnScreenShows(ENTRY_PASSWORD)));
	}

	@Test
	@DisplayName("behind the lock a click where OK was exports nothing")
	void aClickWhereOkWas_exportsNothing()
	{
		File taken = new File(tempHome, "taken.kdbx");
		DialogFixture export = openTheExportDialogAndType(TestPasswords.throwaway());
		JTextComponent file = export.textBox("txtFile").target();
		Point ok = centreOnTheScreen(export.button(JButtonMatcher.withText("OK")).target());

		theIdleLockRuns();
		application.cancelUnlock();
		GuiActionRunner.execute(() -> file.setText(taken.getAbsolutePath()));
		robot.click(ok, MouseButton.LEFT_BUTTON, 1);
		robot.waitForIdle();

		assertAll(() -> assertTrue(export.target().isShowing(), "the dialog waits for the unlock"),
			() -> assertFalse(taken.exists(),
				"a file with the content of the database was written"));
	}

	private static Point centreOnTheScreen(final Component component)
	{
		return GuiActionRunner.execute(() -> {
			Point centre = component.getLocationOnScreen();
			centre.translate(component.getWidth() / 2, component.getHeight() / 2);
			return centre;
		});
	}

	private static int echoCharOf(final JPasswordField field)
	{
		return GuiActionRunner.execute(field::getEchoChar);
	}

	private DialogFixture openTheExportDialogAndType(final String typed)
	{
		DialogFixture export = application.openTheKeePassExport();
		GuiActionRunner.execute(() -> export.textBox("txtPassword").target().setText(typed));
		robot.waitForIdle();
		assertTrue(showsItsContent(export), "the content of the dialog before the lock");
		return export;
	}

	/** Looked up through the hidden parts too, since the content is hidden and not gone */
	private boolean showsItsContent(final DialogFixture dialog)
	{
		return GuiActionRunner.execute(
			() -> robot.finder().findByName(dialog.target(), "txtPassword", false).isShowing());
	}

	/** The first check starts the idle clock, the second finds the idle time over */
	private void theIdleLockRuns()
	{
		checkTwice(new Minutes(15, IdleLockDecision.OFF));
		assertFalse(GuiActionRunner.execute(
			() -> MysticCryptApplicationFrame.getInstance().getModelObject().isSignedIn()));
	}

	/** The first check starts the clock of the locked vault, the second finds its time over */
	private void theTimedCloseRuns()
	{
		checkTwice(new Minutes(IdleLockDecision.OFF, 15));
	}

	private record Minutes(int untilTheLock, int untilTheClose) {
	}

	private void checkTwice(final Minutes minutes)
	{
		AtomicLong clock = new AtomicLong();
		IdleLockWatchdog watchdog = new IdleLockWatchdog(
			MysticCryptApplicationFrame.getInstance().asLockableWorkspace(), minutes::untilTheLock,
			minutes::untilTheClose, clock::get);
		GuiActionRunner.execute(() -> {
			watchdog.checkNow();
			clock.set(TimeUnit.MINUTES.toMillis(15));
			watchdog.checkNow();
		});
		robot.waitForIdle();
	}

	/** Later, since the button opens a modal dialog and would hold this thread */
	private static void press(final JButton button)
	{
		SwingUtilities.invokeLater(button::doClick);
	}

	private static void awaitClosed(final Dialog dialog)
	{
		Pause.pause(new Condition("the dialog '" + dialog.getTitle() + "' is closed")
		{
			@Override
			public boolean test()
			{
				return !dialog.isShowing();
			}
		}, 10000);
	}
}
