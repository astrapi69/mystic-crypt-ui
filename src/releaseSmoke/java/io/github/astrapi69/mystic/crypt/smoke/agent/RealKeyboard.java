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
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.JComponent;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.exception.WaitTimedOutError;

/**
 * Types into a field of the application with the keyboard of the X display, through
 * {@code xdotool type}: the key events come from the X server, as from a person's keyboard, and not
 * from the field's own API. The release smoke types the password fields this way (#1004), the ones
 * a person types a secret into; the other fields are set through their own API, as the end-to-end
 * suites do.
 * <p>
 * The text goes to {@code xdotool} on its standard input ({@code --file -}), never as an argument,
 * which any process could read from the process list. The field is given the keyboard focus first
 * and what it holds afterwards is compared with what was typed: a key that went to another window
 * fails the step with what the field holds, and nothing is retried.
 */
final class RealKeyboard
{

	private static final long XDOTOOL_SECONDS = 60;
	private static final int KEY_DELAY_MILLIS = 25;

	private RealKeyboard()
	{
	}

	/**
	 * Types a text into a field and waits until the field holds it
	 *
	 * @param robot
	 *            the robot of the scenarios, which gives the field the keyboard focus
	 * @param field
	 *            the field, which is showing and enabled
	 * @param text
	 *            the text, ASCII
	 */
	static void type(final Robot robot, final JTextComponent field, final String text)
	{
		giveFocusTo(robot, field);
		typeWithXdotool(text);
		try
		{
			SwingSteps.waitUntil("the field holds what xdotool typed into it",
				() -> text.equals(held(field)));
		}
		catch (WaitTimedOutError notTyped)
		{
			throw new IllegalStateException("xdotool typed " + text.length() + " characters into "
				+ field.getName() + ", which holds " + held(field).length()
				+ " of them, so the keys went elsewhere or not all arrived; " + focusState(field),
				notTyped);
		}
	}

	/**
	 * Presses a key chord such as {@code ctrl+c} on the X display, through {@code xdotool key}, in
	 * a component that has the keyboard focus first. {@code --clearmodifiers}: a modifier the robot
	 * left pressed does not change the chord
	 *
	 * @param robot
	 *            the robot of the scenarios, which gives the component the keyboard focus
	 * @param component
	 *            the component, which is showing and enabled
	 * @param chord
	 *            the chord in xdotool's notation
	 */
	static void press(final Robot robot, final JComponent component, final String chord)
	{
		giveFocusTo(robot, component);
		runXdotool(List.of("key", "--clearmodifiers", chord), "");
	}

	/**
	 * Types a text with the keyboard focus left where it is, and presses a key after it: what a
	 * person does who types into a window as it opened, without a click
	 *
	 * @param text
	 *            the text, ASCII
	 * @param key
	 *            the key in xdotool's notation, such as {@code Return}
	 */
	static void typeWhereTheFocusIs(final String text, final String key)
	{
		typeWithXdotool(text);
		runXdotool(List.of("key", "--clearmodifiers", key), "");
	}

	private static void giveFocusTo(final Robot robot, final JComponent field)
	{
		Window window = GuiActionRunner.execute(() -> SwingUtilities.getWindowAncestor(field));
		SwingSteps.waitUntil("the field " + field.getName() + " is enabled",
			() -> GuiActionRunner.execute(() -> field.isEnabled() && field.isShowing()));
		GuiActionRunner.execute(() -> {
			window.toFront();
		});
		robot.focus(field);
		waitForTheFocusOn(field);
	}

	/**
	 * Waits until a component has the keyboard focus, without giving it the focus
	 *
	 * @param field
	 *            the component, which is showing and enabled
	 */
	static void waitForTheFocusOn(final JComponent field)
	{
		try
		{
			SwingSteps.waitUntil("the field " + field.getName() + " has the keyboard focus",
				() -> GuiActionRunner.execute(() -> field.isFocusOwner()));
		}
		catch (WaitTimedOutError notFocused)
		{
			throw new IllegalStateException("the field " + field.getName()
				+ " did not get the keyboard focus; " + focusState(field), notFocused);
		}
	}

	/** Where the keyboard focus is, for the message of a step that failed for want of it */
	private static String focusState(final JComponent field)
	{
		return GuiActionRunner.execute(() -> {
			KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
			Window window = SwingUtilities.getWindowAncestor(field);
			return "active window " + describe(manager.getActiveWindow()) + ", focused window "
				+ describe(manager.getFocusedWindow()) + ", focus owner "
				+ describe(manager.getFocusOwner()) + "; the field's window " + describe(window)
				+ " is active " + window.isActive() + ", focused " + window.isFocused()
				+ ", showing " + window.isShowing();
		});
	}

	private static String describe(final Component component)
	{
		if (component == null)
		{
			return "none";
		}
		String title = component instanceof Dialog dialog
			? dialog.getTitle()
			: component instanceof Frame frame ? frame.getTitle() : component.getName();
		return component.getClass().getName() + " '" + title + "'";
	}

	private static void typeWithXdotool(final String text)
	{
		runXdotool(List.of("type", "--delay", String.valueOf(KEY_DELAY_MILLIS), "--file", "-"),
			text);
	}

	/**
	 * Runs {@code xdotool} to its end
	 *
	 * @param arguments
	 *            its arguments, never a secret, since any process can read them
	 * @param input
	 *            what it reads from its standard input
	 */
	private static void runXdotool(final List<String> arguments, final String input)
	{
		List<String> command = new ArrayList<>();
		command.add("xdotool");
		command.addAll(arguments);
		try
		{
			Process xdotool = new ProcessBuilder(command).redirectErrorStream(true).start();
			try (OutputStream standardInput = xdotool.getOutputStream())
			{
				standardInput.write(input.getBytes(StandardCharsets.UTF_8));
			}
			boolean ended = xdotool.waitFor(XDOTOOL_SECONDS, TimeUnit.SECONDS);
			if (!ended)
			{
				xdotool.destroyForcibly();
				throw new IllegalStateException(
					"xdotool did not end within " + XDOTOOL_SECONDS + " seconds");
			}
			if (xdotool.exitValue() != 0)
			{
				throw new IllegalStateException(String.join(" ", command) + " exited with "
					+ xdotool.exitValue() + ": "
					+ new String(xdotool.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
			}
		}
		catch (IOException failed)
		{
			throw new IllegalStateException("xdotool could not be run", failed);
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new IllegalStateException(
				"interrupted while " + String.join(" ", command) + " ran", interrupted);
		}
	}

	/** What the field holds now, read on the event thread */
	private static String held(final JTextComponent field)
	{
		return GuiActionRunner.execute(() -> field instanceof JPasswordField password
			? new String(password.getPassword())
			: field.getText());
	}
}
