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

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.nio.file.Path;

import javax.swing.JDialog;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

/**
 * Locking and unlocking the installed application, "Unlock workspace" and "Unlock failed" (#1004):
 * File &gt; Lock workspace, the prompt with its password and key file fields, its OK and Cancel,
 * and the refusal. The master password is typed with {@link RealKeyboard}; the key file field holds
 * a path, which is no secret, and is set through its own API.
 * <p>
 * What the application is doing is read from the lock entry of the File menu, which names what
 * pressing it does: it says "Lock workspace" while the database is open and signed in, "Unlock
 * workspace..." while it is locked and still open, and is disabled once the locked database has
 * been closed.
 */
final class LockSteps
{

	static final String LOCK_ITEM = "global.menu.file.lock.workspace";
	static final String PROMPT_TITLE = "Unlock workspace";
	static final String REFUSAL_TITLE = "Unlock failed";
	static final String PASSWORD_FIELD = "txtUnlockPassword";
	static final String KEY_FILE_FIELD = "txtUnlockKeyFile";

	private final Robot robot;

	LockSteps(final Robot robot)
	{
		this.robot = robot;
	}

	/**
	 * The text of the lock entry
	 *
	 * @return what the entry says now
	 */
	String lockEntryText()
	{
		JMenuItem entry = lockEntry();
		return GuiActionRunner.execute(entry::getText);
	}

	/**
	 * Whether the lock entry can be pressed
	 *
	 * @return true while a database is open, locked or not
	 */
	boolean lockEntryIsEnabled()
	{
		JMenuItem entry = lockEntry();
		return GuiActionRunner.execute(entry::isEnabled);
	}

	private JMenuItem lockEntry()
	{
		return robot.finder().findByName(LOCK_ITEM, JMenuItem.class, false);
	}

	/**
	 * Presses File &gt; Lock workspace and waits for the unlock prompt
	 *
	 * @return the prompt
	 */
	DialogFixture lock()
	{
		JMenuItem entry = SwingSteps.enabledMenuItem(robot, LOCK_ITEM);
		SwingUtilities.invokeLater(entry::doClick);
		return awaitPrompt();
	}

	/**
	 * Waits for the unlock prompt
	 *
	 * @return the prompt
	 */
	DialogFixture awaitPrompt()
	{
		return SwingSteps.awaitDialog(robot, PROMPT_TITLE);
	}

	/**
	 * Whether the prompt holds a component of the given name
	 *
	 * @param prompt
	 *            the prompt
	 * @param name
	 *            the component's name
	 * @return true when it asks for it
	 */
	boolean promptHas(final DialogFixture prompt, final String name)
	{
		return GuiActionRunner.execute(() -> componentNamed(prompt.target(), name) != null);
	}

	private static Component componentNamed(final Container container, final String name)
	{
		for (Component component : container.getComponents())
		{
			if (name.equals(component.getName()))
			{
				return component;
			}
			if (component instanceof Container child)
			{
				Component found = componentNamed(child, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	/**
	 * The key file the prompt offers
	 *
	 * @param prompt
	 *            the prompt
	 * @return the path in its key file field
	 */
	String keyFileOf(final DialogFixture prompt)
	{
		JTextComponent field = SwingSteps.named(robot, prompt.target(), KEY_FILE_FIELD,
			JTextComponent.class);
		return GuiActionRunner.execute(() -> field.getText());
	}

	/**
	 * Types the master password into the prompt with the keyboard of the display
	 *
	 * @param prompt
	 *            the prompt
	 * @param password
	 *            the master password
	 */
	void typePassword(final DialogFixture prompt, final String password)
	{
		RealKeyboard.type(robot,
			SwingSteps.named(robot, prompt.target(), PASSWORD_FIELD, JPasswordField.class),
			password);
	}

	/**
	 * Puts a path into the prompt's key file field
	 *
	 * @param prompt
	 *            the prompt
	 * @param keyFile
	 *            the key file
	 */
	void setKeyFile(final DialogFixture prompt, final Path keyFile)
	{
		SwingSteps.setText(
			SwingSteps.named(robot, prompt.target(), KEY_FILE_FIELD, JTextComponent.class),
			keyFile.toString());
	}

	/**
	 * Presses OK of a prompt that refuses, and reads the refusal
	 *
	 * @param prompt
	 *            the prompt
	 * @return what "Unlock failed" said
	 */
	String pressOkExpectingRefusal(final DialogFixture prompt)
	{
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, prompt.target(), VaultSteps.OK));
		DialogFixture refusal = SwingSteps.awaitDialog(robot, REFUSAL_TITLE);
		String message = messageOf(refusal);
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, refusal.target(), VaultSteps.OK));
		SwingSteps.waitUntilClosed(refusal.target(), "the dialog " + REFUSAL_TITLE);
		SwingSteps.waitUntilClosed(prompt.target(), "the dialog " + PROMPT_TITLE);
		return message;
	}

	/**
	 * Presses OK of a prompt that unlocks and waits until the lock entry reads as before the lock
	 *
	 * @param prompt
	 *            the prompt
	 * @param textWhenOpen
	 *            the text the lock entry had while the database was open and signed in
	 */
	void pressOkToUnlock(final DialogFixture prompt, final String textWhenOpen)
	{
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, prompt.target(), VaultSteps.OK));
		SwingSteps.waitUntilClosed(prompt.target(), "the dialog " + PROMPT_TITLE);
		SwingSteps.waitUntil("the lock entry reads " + textWhenOpen + " again",
			() -> textWhenOpen.equals(lockEntryText()));
		robot.waitForIdle();
	}

	/**
	 * Cancels the prompt through its option pane's value, which does not depend on the language of
	 * the button's text, and waits until it is gone: the database stays locked
	 *
	 * @param prompt
	 *            the prompt
	 */
	void cancel(final DialogFixture prompt)
	{
		JOptionPane pane = robot.finder().findByType(prompt.target(), JOptionPane.class, false);
		GuiActionRunner.execute(() -> pane.setValue(JOptionPane.CANCEL_OPTION));
		SwingSteps.waitUntilClosed(prompt.target(), "the dialog " + PROMPT_TITLE);
		robot.waitForIdle();
	}

	/**
	 * The message of a dialog that holds an option pane
	 *
	 * @param dialog
	 *            the dialog
	 * @return the pane's message
	 */
	String messageOf(final DialogFixture dialog)
	{
		JOptionPane pane = robot.finder().findByType(dialog.target(), JOptionPane.class, false);
		return GuiActionRunner.execute(() -> String.valueOf(pane.getMessage()));
	}

	/**
	 * Waits for a dialog that reports an error, as a refused open does, and answers it
	 *
	 * @return the message it gave
	 */
	String dismissAnErrorDialog()
	{
		JDialog[] found = new JDialog[1];
		SwingSteps.waitUntil("a dialog reports the refused open", () -> {
			found[0] = anErrorDialog();
			return found[0] != null;
		});
		JDialog dialog = found[0];
		JOptionPane pane = robot.finder().findByType(dialog, JOptionPane.class, false);
		String message = GuiActionRunner.execute(() -> String.valueOf(pane.getMessage()));
		GuiActionRunner.execute(() -> pane.setValue(JOptionPane.OK_OPTION));
		SwingSteps.waitUntilClosed(dialog, "the error dialog");
		robot.waitForIdle();
		return message;
	}

	private static JDialog anErrorDialog()
	{
		return GuiActionRunner.execute(() -> {
			for (Window window : Window.getWindows())
			{
				if (window instanceof JDialog dialog && dialog.isShowing())
				{
					for (Component child : dialog.getContentPane().getComponents())
					{
						if (child instanceof JOptionPane pane
							&& pane.getMessageType() == JOptionPane.ERROR_MESSAGE)
						{
							return dialog;
						}
					}
				}
			}
			return null;
		});
	}
}
