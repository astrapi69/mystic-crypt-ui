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

import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JMenuItem;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.exception.ComponentLookupException;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

/**
 * The small steps the scenarios of the release smoke share (#1004): finding a dialog, a button, a
 * menu item or a field by its title, text or name, as a person finds them, clicking without
 * blocking on a modal dialog, and waiting. Nothing here knows the application's classes.
 * <p>
 * A click whose listener opens a modal dialog is made with {@link SwingUtilities#invokeLater}:
 * waiting for the click would wait for the dialog's answer, which this thread is to give.
 */
final class SwingSteps
{

	/**
	 * the first start unpacks the plugins and builds the frame; a window that takes longer is a
	 * finding
	 */
	static final long WAIT_SECONDS = 120;

	private SwingSteps()
	{
	}

	/**
	 * Waits for a showing dialog with the given title
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param title
	 *            the dialog's title
	 * @return the dialog
	 */
	static DialogFixture awaitDialog(final Robot robot, final String title)
	{
		return WindowFinder.findDialog(new GenericTypeMatcher<>(Dialog.class)
		{
			@Override
			protected boolean isMatching(final Dialog dialog)
			{
				return title.equals(dialog.getTitle()) && dialog.isShowing();
			}
		}).withTimeout(WAIT_SECONDS, TimeUnit.SECONDS).using(robot);
	}

	/**
	 * Waits until a condition holds
	 *
	 * @param description
	 *            what is waited for, for the message of a timeout
	 * @param condition
	 *            the condition, asked on this thread
	 */
	static void waitUntil(final String description, final BooleanSupplier condition)
	{
		waitUntil(description, WAIT_SECONDS, condition);
	}

	/**
	 * Waits until a condition holds, for as many seconds as given
	 *
	 * @param description
	 *            what is waited for, for the message of a timeout
	 * @param seconds
	 *            how long to wait at most
	 * @param condition
	 *            the condition, asked on this thread
	 */
	static void waitUntil(final String description, final long seconds,
		final BooleanSupplier condition)
	{
		Pause.pause(new Condition(description)
		{
			@Override
			public boolean test()
			{
				return condition.getAsBoolean();
			}
		}, Timeout.timeout(seconds, TimeUnit.SECONDS));
	}

	/**
	 * Waits until a window is no longer showing
	 *
	 * @param window
	 *            the window
	 * @param description
	 *            what it is, for the message of a timeout
	 */
	static void waitUntilClosed(final Window window, final String description)
	{
		waitUntil(description + " is closed",
			() -> !GuiActionRunner.execute(() -> window.isShowing()));
	}

	/**
	 * Finds a component of the given type and name below a container, showing or not
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param container
	 *            where to look
	 * @param name
	 *            the component's name
	 * @param type
	 *            the component's type
	 * @param <T>
	 *            the type
	 * @return the component
	 */
	static <T extends java.awt.Component> T named(final Robot robot, final Container container,
		final String name, final Class<T> type)
	{
		return robot.finder().findByName(container, name, type, false);
	}

	/**
	 * Finds a showing button by its text below a container
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param container
	 *            where to look
	 * @param text
	 *            the button's text
	 * @return the button
	 */
	static JButton buttonWithText(final Robot robot, final Container container, final String text)
	{
		return robot.finder().find(container, new GenericTypeMatcher<>(JButton.class)
		{
			@Override
			protected boolean isMatching(final JButton button)
			{
				return text.equals(button.getText()) && button.isShowing();
			}
		});
	}

	/**
	 * Clicks a button without waiting for what the click does
	 *
	 * @param button
	 *            the button
	 */
	static void clickLater(final JButton button)
	{
		SwingUtilities.invokeLater(button::doClick);
	}

	/**
	 * Sets the text of a field on the event thread, as the field's own API does it
	 *
	 * @param field
	 *            the field
	 * @param text
	 *            the text
	 */
	static void setText(final JTextComponent field, final String text)
	{
		GuiActionRunner.execute(() -> {
			field.setText(text);
		});
	}

	/**
	 * Puts a check box into the wanted state, with a click only when it is not in it
	 *
	 * @param box
	 *            the check box
	 * @param selected
	 *            the state it is to have
	 */
	static void ensureChecked(final JCheckBox box, final boolean selected)
	{
		GuiActionRunner.execute(() -> {
			if (box.isSelected() != selected)
			{
				box.doClick();
			}
		});
	}

	/**
	 * Waits until a component is enabled
	 *
	 * @param component
	 *            the component
	 * @param description
	 *            what it is, for the message of a timeout
	 */
	static void waitUntilEnabled(final java.awt.Component component, final String description)
	{
		waitUntil(description + " is enabled",
			() -> GuiActionRunner.execute(() -> component.isEnabled()));
	}

	/**
	 * Shows a tab of a tabbed pane by its title
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param container
	 *            the dialog that holds the tabbed pane
	 * @param title
	 *            the tab's title
	 */
	static void showTab(final Robot robot, final Container container, final String title)
	{
		JTabbedPane tabs = robot.finder().findByType(container, JTabbedPane.class, false);
		GuiActionRunner.execute(() -> {
			int index = tabs.indexOfTab(title);
			if (index < 0)
			{
				throw new IllegalStateException("the dialog has no tab " + title);
			}
			tabs.setSelectedIndex(index);
		});
		robot.waitForIdle();
	}

	/**
	 * Waits for a file chooser, selects a file in it and approves it, without waiting for what
	 * follows
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param file
	 *            the file to select
	 * @return the name of the file the chooser proposed before, or null when it proposed none
	 */
	static String approveInChooser(final Robot robot, final File file)
	{
		JFileChooser chooser = JFileChooserFinder.findFileChooser()
			.withTimeout(WAIT_SECONDS, TimeUnit.SECONDS).using(robot).target();
		String proposed = GuiActionRunner.execute(
			() -> chooser.getSelectedFile() == null ? null : chooser.getSelectedFile().getName());
		SwingUtilities.invokeLater(() -> {
			chooser.setSelectedFile(file);
			chooser.approveSelection();
		});
		return proposed;
	}

	/**
	 * Finds a menu item by its name once it is there and enabled: the menu bar is built only after
	 * the sign-in dialog is closed
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param name
	 *            the menu item's name
	 * @return the menu item
	 */
	static JMenuItem enabledMenuItem(final Robot robot, final String name)
	{
		JMenuItem[] found = new JMenuItem[1];
		waitUntil("the menu item " + name + " is there and enabled", () -> {
			try
			{
				found[0] = robot.finder().findByName(name, JMenuItem.class, false);
			}
			catch (ComponentLookupException notYet)
			{
				return false;
			}
			return GuiActionRunner.execute(() -> found[0].isEnabled());
		});
		return found[0];
	}

	/**
	 * Every showing component of a type, of which exactly one is expected
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param type
	 *            the type
	 * @param description
	 *            what it is, for the message
	 * @param <T>
	 *            the type
	 * @return the one component
	 */
	static <T extends java.awt.Component> T theOneShowing(final Robot robot, final Class<T> type,
		final String description)
	{
		List<T> found = new java.util.ArrayList<>();
		waitUntil("exactly one showing " + description, () -> {
			found.clear();
			robot.finder().findAll(new GenericTypeMatcher<T>(type)
			{
				@Override
				protected boolean isMatching(final T candidate)
				{
					if (candidate.isShowing())
					{
						found.add(candidate);
					}
					return false;
				}
			});
			return found.size() == 1;
		});
		return found.get(0);
	}
}
