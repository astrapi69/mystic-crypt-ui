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

import java.io.File;

import javax.swing.SwingUtilities;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;

/**
 * Reusable steps for driving the "Create your master key" dialog that the sign-in dialog's "New..."
 * flow opens. Same interaction conventions as {@link SignInDialogSteps}
 */
final class CreateMasterKeySteps
{

	private final Robot robot;
	private final DialogFixture dialog;

	CreateMasterKeySteps(Robot robot, DialogFixture dialog)
	{
		this.robot = robot;
		this.dialog = dialog;
	}

	DialogFixture dialog()
	{
		return dialog;
	}

	CreateMasterKeySteps requireApplicationFile(String expectedAbsolutePath)
	{
		dialog.textBox("txtApplicationFile").requireText(expectedAbsolutePath);
		return this;
	}

	/**
	 * Clicks "Browse..." for the application file and selects the given file in the save chooser
	 * that opens, without waiting for anything that follows: a question about a file that is
	 * already there is the caller's to look for (#878)
	 */
	CreateMasterKeySteps browseApplicationFile(File applicationFile)
	{
		SwingUtilities
			.invokeLater(() -> dialog.button("btnApplicationFileChooser").target().doClick());
		SignInDialogSteps.approveInFileChooser(robot, applicationFile);
		UiTestSpeed.windowManagerSettle();
		robot.waitForIdle();
		return this;
	}

	/**
	 * Clicks "Browse..." for the key file and selects an existing key file in the chooser that
	 * opens
	 *
	 * @param keyFile
	 *            the key file to select
	 * @return this, for the next step
	 */
	CreateMasterKeySteps browseKeyFile(File keyFile)
	{
		SwingUtilities.invokeLater(() -> dialog.button("btnKeyFileChooser").target().doClick());
		SignInDialogSteps.approveInFileChooser(robot, keyFile);
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	CreateMasterKeySteps requireOkDisabled()
	{
		dialog.button("btnOk").requireDisabled();
		UiTestSpeed.step();
		return this;
	}

	CreateMasterKeySteps requireOkEnabled()
	{
		dialog.button("btnOk").requireEnabled();
		UiTestSpeed.step();
		return this;
	}

	CreateMasterKeySteps checkMasterPassword()
	{
		GuiActionRunner.execute(() -> dialog.checkBox("cbxMasterPw").target().doClick());
		dialog.checkBox("cbxMasterPw").requireSelected();
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	CreateMasterKeySteps typeMasterPasswordWithRepeat(String masterPassword)
	{
		return typeMasterPassword(masterPassword, masterPassword);
	}

	/**
	 * Types the master password and, into "Repeat Password:", what is given as its repeat, which
	 * may differ from it (#879)
	 */
	CreateMasterKeySteps typeMasterPassword(String masterPassword, String repeat)
	{
		GuiActionRunner.execute(() -> {
			dialog.textBox("txtMasterPw").target().setText(masterPassword);
			dialog.textBox("txtRepeatPw").target().setText(repeat);
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** Ensures the "Key File:" checkbox is selected */
	CreateMasterKeySteps checkKeyFile()
	{
		GuiActionRunner.execute(() -> {
			javax.swing.JCheckBox checkBox = (javax.swing.JCheckBox)dialog.checkBox("cbxKeyFile")
				.target();
			if (!checkBox.isSelected())
			{
				checkBox.doClick();
			}
		});
		dialog.checkBox("cbxKeyFile").requireSelected();
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Creates a new private key file through the real user flow: "Create key file..." opens the
	 * "Create new private key" dialog, "Generate key" produces an RSA key (waits until the Save
	 * button enables), the file name is entered and "Save private key" writes the PEM file and
	 * closes the dialog
	 *
	 * @param fileName
	 *            the file name for the new private key (created in the configuration directory)
	 */
	CreateMasterKeySteps createKeyFile(String fileName)
	{
		org.assertj.swing.fixture.DialogFixture keyDialog = generateAKeyNamed(fileName);

		SwingUtilities.invokeLater(() -> keyDialog.button("btnSave").target().doClick());
		Pause.pause(new Condition("create-new-private-key dialog is closed")
		{
			@Override
			public boolean test()
			{
				return !keyDialog.target().isShowing();
			}
		}, 15000);
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Opens "Create key file...", names the file and generates a key, up to the point where Save
	 * would write it
	 *
	 * @param fileName
	 *            the name of the key file in the configuration directory
	 * @return the open "Create new private key" dialog
	 */
	org.assertj.swing.fixture.DialogFixture generateAKeyNamed(String fileName)
	{
		SwingUtilities.invokeLater(() -> dialog.button("btnCreateKeyFile").target().doClick());

		org.assertj.swing.fixture.DialogFixture keyDialog = org.assertj.swing.finder.WindowFinder
			.findDialog(new org.assertj.swing.core.GenericTypeMatcher<java.awt.Dialog>(
				java.awt.Dialog.class)
			{
				@Override
				protected boolean isMatching(java.awt.Dialog candidate)
				{
					return SignInTitles.newKeyFile().equals(candidate.getTitle())
						&& candidate.isShowing();
				}
			}).withTimeout(10, java.util.concurrent.TimeUnit.SECONDS).using(robot);
		UiTestSpeed.step();

		// the Save button's state machine requires file name AND generated key (plus directory
		// and key size, which are pre-filled) - set the name first, then generate. Generating the
		// RSA key runs synchronously in the button's listener on the EDT, so fire it
		// asynchronously and wait for the Save button to enable
		GuiActionRunner
			.execute(() -> keyDialog.textBox("txtFilenameOfPrivateKey").target().setText(fileName));
		robot.waitForIdle();
		UiTestSpeed.step();

		SwingUtilities.invokeLater(() -> keyDialog.button("btnGenerate").target().doClick());
		Pause.pause(new Condition("private key is generated (Save button enabled)")
		{
			@Override
			public boolean test()
			{
				return keyDialog.button("btnSave").target().isEnabled();
			}
		}, 30000);
		UiTestSpeed.step();
		return keyDialog;
	}

	/** Clicks Cancel and waits for this dialog to close - the flow-ending button of an abort */
	void cancelAndAwaitClose()
	{
		SwingUtilities.invokeLater(() -> dialog.button("btnCancel").target().doClick());
		Pause.pause(new Condition("create-master-key dialog is closed after cancel")
		{
			@Override
			public boolean test()
			{
				return !dialog.target().isShowing();
			}
		}, 10000);
		UiTestSpeed.step();
	}

	/**
	 * Clicks OK without waiting for anything - for flows where the write is expected to fail and
	 * the dialog to stay open
	 */
	void clickOk()
	{
		SwingUtilities.invokeLater(() -> dialog.button("btnOk").target().doClick());
		UiTestSpeed.step();
	}

	/** Clicks OK (creates and encrypts the database file) and waits for this dialog to close */
	void okAndAwaitClose()
	{
		SwingUtilities.invokeLater(() -> dialog.button("btnOk").target().doClick());
		Pause.pause(new Condition("create-master-key dialog is closed")
		{
			@Override
			public boolean test()
			{
				return !dialog.target().isShowing();
			}
		}, 15000);
		UiTestSpeed.step();
	}
}
