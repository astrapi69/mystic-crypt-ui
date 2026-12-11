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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import javax.swing.JComboBox;
import javax.swing.JMenuItem;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Pause;

/**
 * S5 of the release smoke, TC-0046 (#1004): "Close a locked database after minutes" is set to one
 * minute in the settings dialog, the database is locked, and the minute is waited out. The database
 * is then closed; opening it again asks for its master password and its key file, refuses either
 * alone and opens with both.
 */
final class LockedScenario
{

	private static final String SCENARIO = "S5";
	private static final String SETTINGS_ITEM = "global.menu.file.settings";
	private static final String SETTINGS_TITLE = "Settings";
	private static final String OPEN_DATABASE_ITEM = "global.menu.file.open.database.file";
	private static final int MINUTES = 1;
	private static final long STILL_OPEN_AFTER_SECONDS = 30;
	/** the application checks every ten seconds, so a minute is over a little later */
	private static final long CLOSE_WITHIN_SECONDS = 180;

	private final Robot robot;
	private final SmokeReport report;
	private final SmokePlan plan;
	private final LockSteps lock;
	private final SignInSteps signInSteps;

	LockedScenario(final Robot robot, final SmokeReport report, final SmokePlan plan)
	{
		this.robot = robot;
		this.report = report;
		this.plan = plan;
		this.lock = new LockSteps(robot);
		this.signInSteps = new SignInSteps(robot);
	}

	void run()
	{
		CombinedDatabase.Built built = CombinedDatabase.build(robot, report, SCENARIO, plan);
		report.seen(SCENARIO, "lock entry open " + built.lockEntryWhenOpen());
		built.tree().forEach(line -> report.seen(SCENARIO, "before " + line));
		setTheMinutes();
		lockAndWaitForTheClose();
		reopenWithBothFactors(built);
	}

	/** The settings dialog, tab General, the spinner "Close a locked database after minutes" */
	private void setTheMinutes()
	{
		JMenuItem settings = SwingSteps.enabledMenuItem(robot, SETTINGS_ITEM);
		SwingUtilities.invokeLater(settings::doClick);
		DialogFixture dialog = SwingSteps.awaitDialog(robot, SETTINGS_TITLE);
		SwingSteps.showTab(robot, dialog.target(), "General");
		JSpinner spinner = SwingSteps.named(robot, dialog.target(), "spnCloseLockedMinutes",
			JSpinner.class);
		GuiActionRunner.execute(() -> spinner.setValue(MINUTES));
		robot.waitForIdle();
		report.seen(SCENARIO, "setting Close a locked database after minutes "
			+ GuiActionRunner.execute(spinner::getValue));
		SwingSteps.clickLater(SwingSteps.named(robot, dialog.target(), "btnCloseSettings",
			javax.swing.JButton.class));
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + SETTINGS_TITLE);
	}

	private void lockAndWaitForTheClose()
	{
		long lockedAt = System.nanoTime();
		DialogFixture prompt = lock.lock();
		report.seen(SCENARIO, "lock entry locked " + lock.lockEntryText());
		lock.cancel(prompt);
		long stillOpenAt = lockedAt + TimeUnit.SECONDS.toNanos(STILL_OPEN_AFTER_SECONDS);
		Pause.pause(Math.max(0, TimeUnit.NANOSECONDS.toMillis(stillOpenAt - System.nanoTime())));
		report.seen(SCENARIO, "after " + STILL_OPEN_AFTER_SECONDS
			+ " seconds the database is still open, " + lock.lockEntryIsEnabled());
		SwingSteps.waitUntil("the locked database is closed", CLOSE_WITHIN_SECONDS,
			() -> !lock.lockEntryIsEnabled());
		long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - lockedAt);
		report.seen(SCENARIO, "closed after " + seconds + " seconds, lock entry "
			+ lock.lockEntryText() + ", enabled " + lock.lockEntryIsEnabled());
	}

	private void reopenWithBothFactors(final CombinedDatabase.Built built)
	{
		JMenuItem open = SwingSteps.enabledMenuItem(robot, OPEN_DATABASE_ITEM);
		SwingUtilities.invokeLater(open::doClick);
		DialogFixture signIn = signInSteps.await();
		chooseTheDatabase(signIn);
		report.seen(SCENARIO,
			"sign-in offers the master password " + isChecked(signIn, "cbxMasterPw")
				+ ", the key file " + isChecked(signIn, "cbxKeyFile") + ", "
				+ signInSteps.offeredKeyFile(signIn));
		passwordAlone(signIn);
		keyFileAlone(signIn, built.keyFile());
		SwingSteps.ensureChecked(signInSteps.box(signIn, "cbxMasterPw"), true);
		typePassword(signIn);
		signInSteps.chooseKeyFile(signIn, built.keyFile());
		signInSteps.pressOk(signIn);
		SwingSteps.waitUntil("the lock entry reads " + built.lockEntryWhenOpen() + " again",
			() -> built.lockEntryWhenOpen().equals(lock.lockEntryText())
				&& lock.lockEntryIsEnabled());
		report.seen(SCENARIO, "signed in with both factors, lock entry " + lock.lockEntryText());
		new VaultReader(robot, new VaultSteps(robot)).readEverything()
			.forEach(line -> report.seen(SCENARIO, "after reopen " + line));
	}

	private void chooseTheDatabase(final DialogFixture signIn)
	{
		Path database = plan.database();
		JComboBox<?> files = SwingSteps.named(robot, signIn.target(), "cmbApplicationFile",
			JComboBox.class);
		String offered = String.valueOf(GuiActionRunner.execute(() -> files.getSelectedItem()));
		report.seen(SCENARIO, "sign-in offers the database " + offered);
		if (!database.toString().equals(offered))
		{
			SwingSteps.clickLater(signInSteps.button(signIn, "btnApplicationFileChooser"));
			SwingSteps.approveInChooser(robot, database.toFile());
			SwingSteps.waitUntil("the dialog offers " + database, () -> database.toString()
				.equals(String.valueOf(GuiActionRunner.execute(() -> files.getSelectedItem()))));
			report.seen(SCENARIO, "the database was chosen with Browse...");
		}
	}

	private void passwordAlone(final DialogFixture signIn)
	{
		SwingSteps.ensureChecked(signInSteps.box(signIn, "cbxKeyFile"), false);
		SwingSteps.ensureChecked(signInSteps.box(signIn, "cbxMasterPw"), true);
		typePassword(signIn);
		pressOkExpectingRefusal(signIn, "the master password alone");
	}

	private void keyFileAlone(final DialogFixture signIn, final Path keyFile)
	{
		SwingSteps.ensureChecked(signInSteps.box(signIn, "cbxMasterPw"), false);
		signInSteps.chooseKeyFile(signIn, keyFile);
		pressOkExpectingRefusal(signIn, "the key file alone");
	}

	private void pressOkExpectingRefusal(final DialogFixture signIn, final String what)
	{
		SwingSteps.waitUntilEnabled(signInSteps.button(signIn, "btnOk"),
			"the OK of " + SignInSteps.SIGN_IN_TITLE);
		SwingSteps.clickLater(signInSteps.button(signIn, "btnOk"));
		report.seen(SCENARIO, what + " is refused: " + lock.dismissAnErrorDialog());
		report.seen(SCENARIO, "the sign-in dialog is still open "
			+ GuiActionRunner.execute(() -> signIn.target().isShowing()));
	}

	private void typePassword(final DialogFixture signIn)
	{
		JTextComponent field = SwingSteps.named(robot, signIn.target(), "txtMasterPw",
			JTextComponent.class);
		SwingSteps.setText(field, "");
		signInSteps.type(signIn, "txtMasterPw", plan.masterPassword());
	}

	private boolean isChecked(final DialogFixture signIn, final String name)
	{
		return GuiActionRunner.execute(() -> signInSteps.box(signIn, name).isSelected());
	}
}
