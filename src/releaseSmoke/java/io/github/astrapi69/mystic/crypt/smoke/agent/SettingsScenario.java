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

import java.nio.file.Files;

import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.fixture.DialogFixture;

/**
 * S9 of the release smoke, TC-0111, TC-0112 and TC-0120 (#1427): a start in a profile of its own
 * that reads the look and the view the application comes up in and, when the plan names them,
 * chooses another look and another view in the settings dialog, so that the next start has them
 * saved.
 * <p>
 * The start that finds the database there signs in with the keyboard alone: it waits until the
 * master password field has the focus, which nothing here gives it, types the password and presses
 * Enter.
 */
final class SettingsScenario
{

	private static final String SCENARIO = "S9";

	/** the window the open database stands in, in the desktop view */
	private static final String DATABASE_WINDOW = "Key database";

	private final Robot robot;
	private final SmokeReport report;
	private final SmokePlan plan;
	private final LookReader look;

	SettingsScenario(final Robot robot, final SmokeReport report, final SmokePlan plan)
	{
		this.robot = robot;
		this.report = report;
		this.plan = plan;
		this.look = new LookReader(robot);
	}

	void run()
	{
		SignInSteps signIn = new SignInSteps(robot);
		DialogFixture dialog = signIn.await();
		report.seen(SCENARIO, "sign-in dialog " + look.ofTheButton(signIn.button(dialog, "btnOk")));
		if (Files.exists(plan.database()))
		{
			signInWithTheKeyboard(dialog);
		}
		else
		{
			signIn.createAndSignIn(dialog, plan.database(), plan.masterPassword());
		}
		SwingSteps.enabledMenuItem(robot, SmokeScenarios.EXIT_ITEM);
		reportTheMainWindow("main window ");
		if (!plan.viewChoice().isEmpty())
		{
			choose();
		}
	}

	private void signInWithTheKeyboard(final DialogFixture dialog)
	{
		JTextComponent field = SwingSteps.named(robot, dialog.target(), "txtMasterPw",
			JTextComponent.class);
		RealKeyboard.waitForTheFocusOn((JComponent)field);
		report.seen(SCENARIO, "the caret is in the master password field");
		RealKeyboard.typeWhereTheFocusIs(plan.masterPassword(), plan.counterRunKey());
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + SignInSteps.SIGN_IN_TITLE);
		report.seen(SCENARIO, "Enter signed in");
	}

	/** File &gt; Settings, tab General: the view, the look, Close */
	private void choose()
	{
		SettingsSteps settings = new SettingsSteps(robot);
		DialogFixture dialog = settings.open();
		settings.choose(dialog, "cmbViewMode", plan.viewChoice());
		settings.choose(dialog, "cmbLookAndFeel", plan.lookChoice());
		settings.close(dialog);
		reportTheMainWindow("chose " + plan.viewChoice() + " and " + plan.lookChoice() + ", ");
	}

	private void reportTheMainWindow(final String when)
	{
		report.seen(SCENARIO, when + look.ofTheMainWindow());
		report.seen(SCENARIO, when + "the database stands in a window of the desktop view "
			+ databaseStandsInAWindow());
	}

	private boolean databaseStandsInAWindow()
	{
		return !robot.finder()
			.findAll(new GenericTypeMatcher<JInternalFrame>(JInternalFrame.class, true)
			{
				@Override
				protected boolean isMatching(final JInternalFrame frame)
				{
					return DATABASE_WINDOW.equals(frame.getTitle());
				}
			}).isEmpty();
	}
}
