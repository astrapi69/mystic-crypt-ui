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

import java.awt.Dialog;
import java.io.File;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import javax.swing.SwingUtilities;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JTextComponentFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.lock.IdleLockWatchdog;

/**
 * What is typed into a dialog of the database tree is the user's work before OK as well as after
 * it, so the timed close of a locked database waits for it: a new entry, a new node and a new name
 * for a node, as an entry being edited does ({@link OpenEditorSurvivesTheIdleLockUiTest}, #303).
 * The database stays locked meanwhile, and after the unlock OK takes the work into it.
 * <p>
 * Driven over a clock this test moves, through the frame's own workspace adapter.
 */
class TypedWorkSurvivesTheTimedCloseUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String TYPED = "TypedBeforeTheBreak";

	private static final String NODE = "ANode";

	private ApplicationSteps application;

	private FrameFixture frame;

	@BeforeEach
	void openASavedDatabase() throws Exception
	{
		File databaseFile = new File(tempHome, "typed-work.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, NODE);
		application.saveDatabase();
		application.selectTreeRow(frame, 0);
	}

	@Test
	@DisplayName("a new entry being typed keeps the locked database from closing, and OK adds it after the unlock")
	void aNewEntryBeingTyped()
	{
		DialogFixture newEntry = application.openTheNewEntryDialog(frame);
		type(newEntry.textBox("txtEntryName"));

		theIdleTimesRunOut();

		theWorkGoesOn(newEntry);
		application.selectTreeRow(frame, 0);
		application.selectEntryRowByTitle(frame, TYPED);
	}

	@Test
	@DisplayName("a new node being typed keeps the locked database from closing, and OK adds it after the unlock")
	void aNewNodeBeingTyped()
	{
		application.openNewNodeDialog(frame);
		DialogFixture newNode = application.findDialogWithTitle("New node");
		type(newNode.textBox());

		theIdleTimesRunOut();

		theWorkGoesOn(newNode);
		application.openEditNodeDialog(frame, TYPED).close();
	}

	@Test
	@DisplayName("a node being renamed keeps the locked database from closing, and OK renames it after the unlock")
	void aNodeBeingRenamed()
	{
		DialogFixture editNode = application.openEditNodeDialog(frame, NODE);
		type(editNode.textBox());

		theIdleTimesRunOut();

		theWorkGoesOn(editNode);
		application.openEditNodeDialog(frame, TYPED).close();
	}

	private void type(final JTextComponentFixture field)
	{
		GuiActionRunner.execute(() -> field.target().setText(TYPED));
		robot.waitForIdle();
	}

	/**
	 * The first check starts the idle clock, the second finds the time until the lock over, the
	 * third the time until the locked database is closed
	 */
	private void theIdleTimesRunOut()
	{
		AtomicLong clock = new AtomicLong();
		IdleLockWatchdog watchdog = new IdleLockWatchdog(
			MysticCryptApplicationFrame.getInstance().asLockableWorkspace(), () -> 15, () -> 15,
			clock::get);
		GuiActionRunner.execute(() -> {
			watchdog.checkNow();
			clock.set(TimeUnit.MINUTES.toMillis(15));
			watchdog.checkNow();
			clock.set(TimeUnit.MINUTES.toMillis(30));
			watchdog.checkNow();
		});
		robot.waitForIdle();
	}

	private void theWorkGoesOn(final DialogFixture dialog)
	{
		assertTrue(GuiActionRunner.execute(
			() -> MysticCryptApplicationFrame.getInstance().asLockableWorkspace().aVaultIsOpen()),
			"the database that is waiting for the typed work is closed");
		application.unlockWorkspace(MASTER_PASSWORD);
		SwingUtilities.invokeLater(dialog.button(JButtonMatcher.withText("OK")).target()::doClick);
		awaitClosed(dialog.target());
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
