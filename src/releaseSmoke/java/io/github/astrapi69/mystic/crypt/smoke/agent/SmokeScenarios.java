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

import java.awt.Dialog;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.BasicRobot;
import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;

/**
 * The scenarios of the release smoke, run one after the other in the installed application's JVM
 * (#1004). The plan of the start says which:
 * <ul>
 * <li>{@link SmokePlan#START}: S0, TC-0150, the sign-in dialog appears and is cancelled, which
 * leaves the application without a database, the way a person who only looks around leaves it; S1,
 * TC-0151, Help &gt; Info names the version</li>
 * <li>{@link SmokePlan#BUILD}: S2, TC-0011 and TC-0012, a database is created, three folders get
 * two entries each, one entry gets two custom fields and two attachments, and the database is saved
 * (TC-0013); what the application holds is read back before the save</li>
 * <li>{@link SmokePlan#VERIFY}: S3, TC-0013 to TC-0015, the sign-in after the restart, everything
 * read back, an attachment shown and written out</li>
 * <li>{@link SmokePlan#KEY_FILE}: S4, TC-0042 and TC-0043, see {@link KeyFileScenario}</li>
 * <li>{@link SmokePlan#LOCKED}: S5, TC-0046, see {@link LockedScenario}</li>
 * <li>{@link SmokePlan#SETTINGS}: S9, TC-0111, TC-0112 and TC-0120, see
 * {@link SettingsScenario}</li>
 * </ul>
 * Each ends the application through File &gt; Exit, so that its own exit path ends the JVM. The
 * menu bar is built only once the sign-in dialog is closed, which is why S1 follows S0.
 * <p>
 * Windows and components are found by their titles and names, as the application sets them, never
 * by its classes: the agent does not depend on the application it drives. A scenario that cannot go
 * on writes why and halts the JVM with exit code 3, so the test does not wait for a window that
 * will not come.
 */
final class SmokeScenarios implements Runnable
{

	static final String SIGN_IN_TITLE = SignInSteps.SIGN_IN_TITLE;
	static final String CANCEL_BUTTON = "btnCancel";
	static final String HELP_INFO_ITEM = "global.menu.help.info";
	static final String INFO_DIALOG = "dlgApplicationInfo";
	static final String VERSION_PREFIX = "Version ";
	static final String EXIT_ITEM = "global.menu.file.exit";
	static final int FAILED = 3;

	/**
	 * Ten seconds after a window appeared AssertJ Swing takes it as ready, in a timer task that
	 * reads a private field of {@code java.util.TimerTask}. The installed start line does not open
	 * that package, so each of these tasks logs an exception of its own into the application's
	 * output, where the tests look for the application's exceptions. Held here, since a logger
	 * nobody holds loses its level
	 */
	private static final Logger WINDOW_TIMER_OF_THE_ROBOT = Logger
		.getLogger("org.assertj.swing.monitor.ProtectingTimerTask");

	private final SmokeReport report;
	private final SmokePlan plan;

	/** the scenario that is running, for the line that says where a failure happened */
	private String scenario = "S0";

	SmokeScenarios(final SmokeReport report, final SmokePlan plan)
	{
		this.report = report;
		this.plan = plan;
	}

	@Override
	public void run()
	{
		try
		{
			WINDOW_TIMER_OF_THE_ROBOT.setLevel(Level.OFF);
			Robot robot = BasicRobot.robotWithCurrentAwtHierarchy();
			switch (plan.scenario())
			{
				case SmokePlan.START :
					firstStart(robot);
					break;
				case SmokePlan.BUILD :
					buildTheDatabase(robot);
					break;
				case SmokePlan.VERIFY :
					readTheDatabaseAfterTheRestart(robot);
					break;
				case SmokePlan.KEY_FILE :
					scenario = "S4";
					new KeyFileScenario(robot, report, plan).run();
					endThroughTheMenu(robot);
					break;
				case SmokePlan.LOCKED :
					scenario = "S5";
					new LockedScenario(robot, report, plan).run();
					endThroughTheMenu(robot);
					break;
				case SmokePlan.UPGRADE_WRITE :
					scenario = "S6";
					new UpgradeScenario(robot, report, plan).writeWithThePreviousRelease();
					endThroughTheMenu(robot);
					break;
				case SmokePlan.UPGRADE_OPEN :
					scenario = "S7";
					new UpgradeScenario(robot, report, plan).openWhatThePreviousReleaseWrote();
					endThroughTheMenu(robot);
					break;
				case SmokePlan.UPGRADE_REOPEN :
					scenario = "S7";
					new UpgradeScenario(robot, report, plan).openAgainAfterTheRestart();
					endThroughTheMenu(robot);
					break;
				case SmokePlan.LOOK :
					scenario = "S8";
					new LookScenario(robot, report, plan).run();
					endThroughTheMenu(robot);
					break;
				case SmokePlan.SETTINGS :
					scenario = "S9";
					new SettingsScenario(robot, report, plan).run();
					endThroughTheMenu(robot);
					break;
				default :
					throw new IllegalStateException(
						"the release smoke knows no scenario " + plan.scenario());
			}
		}
		catch (RuntimeException | Error failure)
		{
			report.failed(scenario, failure);
			Runtime.getRuntime().halt(FAILED);
		}
	}

	private void firstStart(final Robot robot)
	{
		signInDialogAppears(robot);
		scenario = "S1";
		helpInfoNamesTheVersion(robot);
		endThroughTheMenu(robot);
	}

	private void buildTheDatabase(final Robot robot)
	{
		scenario = "S2";
		SignInSteps signInSteps = new SignInSteps(robot);
		signInSteps.createAndSignIn(signInSteps.await(), plan.database(), plan.masterPassword());
		VaultSteps vault = new VaultSteps(robot);
		RoundTripData.FOLDERS.forEach(vault::addFolder);
		for (String folder : RoundTripData.FOLDERS)
		{
			vault.selectFolder(folder);
			for (int number = 1; number <= RoundTripData.ENTRIES_PER_FOLDER; number++)
			{
				String title = RoundTripData.title(folder, number);
				vault.addEntry(title, RoundTripData.userName(folder, number),
					plan.entryPassword(title), RoundTripData.url(folder, number),
					RoundTripData.notes(folder, number));
			}
		}
		giveTheExtras(robot, vault);
		new VaultReader(robot, vault).readEverything().forEach(line -> report.seen(scenario, line));
		saveTheDatabase(robot);
		endThroughTheMenu(robot);
	}

	private void giveTheExtras(final Robot robot, final VaultSteps vault)
	{
		vault.selectFolder("Bank");
		DialogFixture edit = vault.openForEditing(RoundTripData.ENTRY_WITH_EXTRAS);
		RoundTripData.PROPERTIES.forEach((key, value) -> vault.addProperty(edit, key, value));
		vault.addAttachment(edit, plan.attachments().resolve(RoundTripData.TEXT_NAME).toFile());
		vault.addAttachment(edit, plan.attachments().resolve(RoundTripData.BINARY_NAME).toFile());
		vault.ok(edit, "the dialog " + VaultSteps.EDIT_ENTRY_TITLE);
	}

	private void saveTheDatabase(final Robot robot)
	{
		SaveSteps.save(robot, plan.database());
		report.seen(scenario, "saved " + plan.database().getFileName());
	}

	private void readTheDatabaseAfterTheRestart(final Robot robot)
	{
		scenario = "S3";
		SignInSteps signInSteps = new SignInSteps(robot);
		signInSteps.signIn(signInSteps.await(), plan.database(), plan.masterPassword());
		VaultSteps vault = new VaultSteps(robot);
		VaultReader reader = new VaultReader(robot, vault);
		reader.readEverything().forEach(line -> report.seen(scenario, line));
		reader
			.lookAtAndWriteOut("Bank", RoundTripData.ENTRY_WITH_EXTRAS,
				List.of(RoundTripData.TEXT_NAME, RoundTripData.BINARY_NAME), plan.written())
			.forEach(line -> report.seen(scenario, line));
		endThroughTheMenu(robot);
	}

	private void signInDialogAppears(final Robot robot)
	{
		DialogFixture signIn = WindowFinder.findDialog(new GenericTypeMatcher<>(Dialog.class)
		{
			@Override
			protected boolean isMatching(final Dialog dialog)
			{
				return SIGN_IN_TITLE.equals(dialog.getTitle()) && dialog.isShowing();
			}
		}).withTimeout(SwingSteps.WAIT_SECONDS, TimeUnit.SECONDS).using(robot);
		report.seen("S0",
			"the dialog \"" + GuiActionRunner.execute(signIn.target()::getTitle) + "\"");
		JButton cancel = signIn.button(CANCEL_BUTTON).target();
		SwingUtilities.invokeLater(cancel::doClick);
		SwingSteps.waitUntilClosed(signIn.target(), "the dialog " + SIGN_IN_TITLE);
	}

	private void helpInfoNamesTheVersion(final Robot robot)
	{
		JMenuItem info = SwingSteps.enabledMenuItem(robot, HELP_INFO_ITEM);
		SwingUtilities.invokeLater(info::doClick);
		DialogFixture dialog = WindowFinder.findDialog(INFO_DIALOG)
			.withTimeout(SwingSteps.WAIT_SECONDS, TimeUnit.SECONDS).using(robot);
		JLabel version = robot.finder().find(dialog.target(), new GenericTypeMatcher<>(JLabel.class)
		{
			@Override
			protected boolean isMatching(final JLabel label)
			{
				return label.getText() != null && label.getText().startsWith(VERSION_PREFIX);
			}
		});
		report.seen("S1", GuiActionRunner.execute(version::getText));
		dialog.close();
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + INFO_DIALOG);
	}

	private void endThroughTheMenu(final Robot robot)
	{
		scenario = "END";
		JMenuItem exit = SwingSteps.enabledMenuItem(robot, EXIT_ITEM);
		report.end("File > Exit");
		SwingUtilities.invokeLater(exit::doClick);
	}
}
