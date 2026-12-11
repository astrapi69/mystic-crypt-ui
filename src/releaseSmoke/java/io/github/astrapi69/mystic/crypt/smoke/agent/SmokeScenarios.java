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
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.BasicRobot;
import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.exception.ComponentLookupException;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

/**
 * The scenarios of the release smoke, run one after the other in the installed application's JVM
 * (#1004):
 * <ul>
 * <li>S0, TC-0150: the sign-in dialog appears; it is cancelled, which leaves the application
 * without a database, the way a person who only looks around leaves it</li>
 * <li>S1, TC-0151: Help &gt; Info names the version</li>
 * </ul>
 * Then the application is ended through File &gt; Exit, so that its own exit path ends the JVM. The
 * menu bar is built only once the sign-in dialog is closed, which is why S1 follows S0.
 * <p>
 * Windows and components are found by their titles and names, as the application sets them, never
 * by its classes: the agent does not depend on the application it drives. A scenario that cannot go
 * on writes why and halts the JVM with exit code 3, so the test does not wait for a window that
 * will not come.
 */
final class SmokeScenarios implements Runnable
{

	static final String SIGN_IN_TITLE = "Enter your credentials";
	static final String CANCEL_BUTTON = "btnCancel";
	static final String HELP_INFO_ITEM = "global.menu.help.info";
	static final String INFO_DIALOG = "dlgApplicationInfo";
	static final String VERSION_PREFIX = "Version ";
	static final String EXIT_ITEM = "global.menu.file.exit";
	static final int FAILED = 3;

	/**
	 * the first start unpacks the plugins and builds the frame; a window that takes longer is a
	 * finding
	 */
	private static final long WAIT_SECONDS = 120;

	private final SmokeReport report;

	SmokeScenarios(final SmokeReport report)
	{
		this.report = report;
	}

	@Override
	public void run()
	{
		String scenario = "S0";
		try
		{
			Robot robot = BasicRobot.robotWithCurrentAwtHierarchy();
			signInDialogAppears(robot);
			scenario = "S1";
			helpInfoNamesTheVersion(robot);
			scenario = "END";
			endThroughTheMenu(robot);
		}
		catch (RuntimeException | AssertionError failure)
		{
			report.failed(scenario, failure);
			Runtime.getRuntime().halt(FAILED);
		}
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
		}).withTimeout(WAIT_SECONDS, TimeUnit.SECONDS).using(robot);
		report.seen("S0",
			"the dialog \"" + GuiActionRunner.execute(signIn.target()::getTitle) + "\"");
		JButton cancel = signIn.button(CANCEL_BUTTON).target();
		SwingUtilities.invokeLater(cancel::doClick);
		waitUntilClosed(signIn);
	}

	private void helpInfoNamesTheVersion(final Robot robot)
	{
		JMenuItem info = enabledMenuItem(robot, HELP_INFO_ITEM);
		SwingUtilities.invokeLater(info::doClick);
		DialogFixture dialog = WindowFinder.findDialog(INFO_DIALOG)
			.withTimeout(WAIT_SECONDS, TimeUnit.SECONDS).using(robot);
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
		waitUntilClosed(dialog);
	}

	private void endThroughTheMenu(final Robot robot)
	{
		JMenuItem exit = enabledMenuItem(robot, EXIT_ITEM);
		report.end("File > Exit");
		SwingUtilities.invokeLater(exit::doClick);
	}

	private static JMenuItem enabledMenuItem(final Robot robot, final String name)
	{
		JMenuItem[] found = new JMenuItem[1];
		Pause.pause(new Condition("the menu item " + name + " is there and enabled")
		{
			@Override
			public boolean test()
			{
				try
				{
					found[0] = robot.finder().findByName(name, JMenuItem.class, false);
				}
				catch (ComponentLookupException notYet)
				{
					return false;
				}
				return GuiActionRunner.execute(found[0]::isEnabled);
			}
		}, Timeout.timeout(WAIT_SECONDS, TimeUnit.SECONDS));
		return found[0];
	}

	private static void waitUntilClosed(final DialogFixture dialog)
	{
		Pause.pause(new Condition("the dialog " + dialog.target().getName() + " is closed")
		{
			@Override
			public boolean test()
			{
				return !GuiActionRunner.execute(dialog.target()::isShowing);
			}
		}, Timeout.timeout(WAIT_SECONDS, TimeUnit.SECONDS));
	}
}
