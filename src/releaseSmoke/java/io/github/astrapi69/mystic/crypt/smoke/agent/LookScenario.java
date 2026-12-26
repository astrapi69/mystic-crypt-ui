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

import java.awt.Dialog;
import java.awt.Frame;
import java.awt.Window;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

/**
 * S8 of the release smoke, TS-0018 "The start" (TC-0180 to TC-0182, #1004): a start in a profile of
 * its own. It reads the look the sign-in dialog comes up in, creates the database when there is
 * none and signs in, reads the look of the main window and the windows showing, and, when the plan
 * names a look, chooses it in View &gt; Look and Feel, so that the next start has it saved. How a
 * look is read stands at {@link LookReader}, how what is painted is read at {@link PaintedLook}.
 */
final class LookScenario
{

	private static final String SCENARIO = "S8";
	private static final long SWITCH_SECONDS = 60;

	private final Robot robot;
	private final SmokeReport report;
	private final SmokePlan plan;
	private final LookReader look;

	LookScenario(final Robot robot, final SmokeReport report, final SmokePlan plan)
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
		JButton ok = signIn.button(dialog, "btnOk");
		report.seen(SCENARIO, "sign-in dialog " + look.ofTheButton(ok));
		report.seen(SCENARIO, "sign-in dialog " + PaintedLook.of(dialog.target()));
		if (Files.exists(plan.database()))
		{
			signIn.signIn(dialog, plan.database(), plan.masterPassword());
		}
		else
		{
			signIn.createAndSignIn(dialog, plan.database(), plan.masterPassword());
		}
		SwingSteps.enabledMenuItem(robot, SmokeScenarios.EXIT_ITEM);
		breakOnPurpose();
		report.seen(SCENARIO, "main window " + look.ofTheMainWindow());
		report.seen(SCENARIO, "main window "
			+ PaintedLook.of(SwingUtilities.getWindowAncestor(new VaultSteps(robot).tree())));
		report.seen(SCENARIO, "windows showing " + windowsShowing());
		String choice = plan.lookChoice();
		if (!choice.isEmpty())
		{
			choose(choice);
		}
	}

	/** Counter-run, never merged: what the classes of a button, the menu bar and the tree miss */
	private void breakOnPurpose()
	{
		javax.swing.JTree tree = new VaultSteps(robot).tree();
		GuiActionRunner.execute(() -> {
			if (plan.lookChoice().isEmpty())
			{
				robot.finder().find(new GenericTypeMatcher<JMenuItem>(JMenuItem.class, false)
				{
					@Override
					protected boolean isMatching(final JMenuItem candidate)
					{
						return SmokeScenarios.EXIT_ITEM.equals(candidate.getName());
					}
				}).setUI(new javax.swing.plaf.basic.BasicMenuItemUI());
				return;
			}
			javax.swing.JRootPane root = SwingUtilities.getRootPane(tree);
			javax.swing.JPanel cover = new javax.swing.JPanel();
			cover.setBackground(new java.awt.Color(0x336699));
			root.setGlassPane(cover);
			cover.setVisible(true);
		});
	}

	/** The class and title of every window that is showing, sorted, joined with a bar */
	private static String windowsShowing()
	{
		return GuiActionRunner.execute(() -> {
			List<String> windows = new ArrayList<>();
			for (Window window : Window.getWindows())
			{
				if (window.isShowing())
				{
					String title = window instanceof Dialog dialog
						? dialog.getTitle()
						: window instanceof Frame frame ? frame.getTitle() : "";
					windows.add(window.getClass().getSimpleName() + " '" + title + "'");
				}
			}
			Collections.sort(windows);
			return String.join(" | ", windows);
		});
	}

	/** View &gt; Look and Feel &gt; the entry with the text: the look changes at once */
	private void choose(final String text)
	{
		String before = GuiActionRunner
			.execute(() -> UIManager.getLookAndFeel().getClass().getName());
		JMenuItem item = robot.finder()
			.find(new GenericTypeMatcher<JMenuItem>(JMenuItem.class, false)
			{
				@Override
				protected boolean isMatching(final JMenuItem candidate)
				{
					return !(candidate instanceof JMenu) && text.equals(candidate.getText());
				}
			});
		SwingUtilities.invokeLater(item::doClick);
		SwingSteps.waitUntil("the look changes from " + before, SWITCH_SECONDS,
			() -> !before.equals(
				GuiActionRunner.execute(() -> UIManager.getLookAndFeel().getClass().getName())));
		robot.waitForIdle();
		report.seen(SCENARIO, "chose " + text + " " + look.ofTheMainWindow());
	}
}
