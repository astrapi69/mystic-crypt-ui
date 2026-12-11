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

import java.nio.file.Path;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

/**
 * The sign-in dialog of the installed application, "Enter your credentials", and the dialog its
 * "New..." button leads to, "Create your master key" (#1004). The master password is typed with
 * {@link RealKeyboard}; the file chooser and the check boxes are driven through their own API.
 */
final class SignInSteps
{

	static final String SIGN_IN_TITLE = "Enter your credentials";
	static final String CREATE_TITLE = "Create your master key";
	static final String NEW_KEY_TITLE = "Create new private key";

	private final Robot robot;

	SignInSteps(final Robot robot)
	{
		this.robot = robot;
	}

	/**
	 * Waits for the sign-in dialog
	 *
	 * @return the dialog
	 */
	DialogFixture await()
	{
		return SwingSteps.awaitDialog(robot, SIGN_IN_TITLE);
	}

	/**
	 * Creates a database the way a new user does and signs in to it: "New...", the file in the
	 * chooser, the master password and its repeat in "Create your master key", OK, and OK in the
	 * sign-in dialog, which now offers the new database
	 *
	 * @param signIn
	 *            the open sign-in dialog
	 * @param database
	 *            the file to create
	 * @param password
	 *            the master password
	 */
	void createAndSignIn(final DialogFixture signIn, final Path database, final String password)
	{
		SwingSteps.clickLater(button(signIn, "btnNewApplicationFile"));
		SwingSteps.approveInChooser(robot, database.toFile());
		DialogFixture create = SwingSteps.awaitDialog(robot, CREATE_TITLE);
		SwingSteps.ensureChecked(box(create, "cbxMasterPw"), true);
		type(create, "txtMasterPw", password);
		type(create, "txtRepeatPw", password);
		JButton ok = button(create, "btnOk");
		SwingSteps.waitUntilEnabled(ok, "the OK of " + CREATE_TITLE);
		SwingSteps.clickLater(ok);
		SwingSteps.waitUntilClosed(create.target(), "the dialog " + CREATE_TITLE);
		pressOk(signIn);
	}

	/**
	 * Creates a database with a master password AND a key file the way a new user does, and signs
	 * in to it: "New...", the file in the chooser, the master password and its repeat, "Create key
	 * file..." with "Generate key" and "Save private key", OK, and in the sign-in dialog, which now
	 * offers the new database, the master password and the key file chosen with "Browse..."
	 *
	 * @param signIn
	 *            the open sign-in dialog
	 * @param database
	 *            the file to create
	 * @param password
	 *            the master password
	 * @param keyFileName
	 *            the name "Create key file..." gives the key file, which it writes into the
	 *            application's configuration directory
	 * @return the key file "Create key file..." wrote
	 */
	Path createWithKeyFileAndSignIn(final DialogFixture signIn, final Path database,
		final String password, final String keyFileName)
	{
		SwingSteps.clickLater(button(signIn, "btnNewApplicationFile"));
		SwingSteps.approveInChooser(robot, database.toFile());
		DialogFixture create = SwingSteps.awaitDialog(robot, CREATE_TITLE);
		SwingSteps.ensureChecked(box(create, "cbxMasterPw"), true);
		type(create, "txtMasterPw", password);
		type(create, "txtRepeatPw", password);
		SwingSteps.ensureChecked(box(create, "cbxKeyFile"), true);
		Path keyFile = createTheKeyFile(create, keyFileName);
		JButton ok = button(create, "btnOk");
		SwingSteps.waitUntilEnabled(ok, "the OK of " + CREATE_TITLE);
		SwingSteps.clickLater(ok);
		SwingSteps.waitUntilClosed(create.target(), "the dialog " + CREATE_TITLE);
		SwingSteps.ensureChecked(box(signIn, "cbxMasterPw"), true);
		type(signIn, "txtMasterPw", password);
		chooseKeyFile(signIn, keyFile);
		pressOk(signIn);
		return keyFile;
	}

	/**
	 * "Create key file...": the dialog "Create new private key", the file name, "Generate key", and
	 * "Save private key"
	 */
	private Path createTheKeyFile(final DialogFixture create, final String keyFileName)
	{
		SwingSteps.clickLater(button(create, "btnCreateKeyFile"));
		DialogFixture keyDialog = SwingSteps.awaitDialog(robot, NEW_KEY_TITLE);
		SwingSteps.setText(SwingSteps.named(robot, keyDialog.target(), "txtFilenameOfPrivateKey",
			JTextComponent.class), keyFileName);
		SwingSteps.clickLater(button(keyDialog, "btnGenerate"));
		SwingSteps.waitUntilEnabled(button(keyDialog, "btnSave"), "the Save of " + NEW_KEY_TITLE);
		SwingSteps.clickLater(button(keyDialog, "btnSave"));
		SwingSteps.waitUntilClosed(keyDialog.target(), "the dialog " + NEW_KEY_TITLE);
		JComboBox<?> keyFiles = SwingSteps.named(robot, create.target(), "cmbKeyFile",
			JComboBox.class);
		return Path.of(String.valueOf(GuiActionRunner.execute(() -> keyFiles.getSelectedItem())));
	}

	/**
	 * Checks the key file box of the sign-in dialog and chooses the key file with "Browse..."
	 * unless the dialog offers it already
	 *
	 * @param signIn
	 *            the open sign-in dialog
	 * @param keyFile
	 *            the key file
	 */
	void chooseKeyFile(final DialogFixture signIn, final Path keyFile)
	{
		SwingSteps.ensureChecked(box(signIn, "cbxKeyFile"), true);
		JComboBox<?> keyFiles = SwingSteps.named(robot, signIn.target(), "cmbKeyFile",
			JComboBox.class);
		if (!keyFile.toString().equals(selectedKeyFile(keyFiles)))
		{
			SwingSteps.clickLater(button(signIn, "btnKeyFileChooser"));
			SwingSteps.approveInChooser(robot, keyFile.toFile());
			SwingSteps.waitUntil("the dialog offers the key file " + keyFile,
				() -> keyFile.toString().equals(selectedKeyFile(keyFiles)));
		}
	}

	/**
	 * The key file the sign-in dialog offers
	 *
	 * @param signIn
	 *            the open sign-in dialog
	 * @return the path, or the text "none" when it offers none
	 */
	String offeredKeyFile(final DialogFixture signIn)
	{
		return selectedKeyFile(
			SwingSteps.named(robot, signIn.target(), "cmbKeyFile", JComboBox.class));
	}

	private static String selectedKeyFile(final JComboBox<?> keyFiles)
	{
		Object selected = GuiActionRunner.execute(() -> keyFiles.getSelectedItem());
		return selected == null ? "none" : selected.toString();
	}

	/**
	 * Signs in to an existing database with its master password: the file chosen, the master
	 * password box checked, the password typed, OK
	 *
	 * @param signIn
	 *            the open sign-in dialog
	 * @param database
	 *            the database file
	 * @param password
	 *            the master password
	 */
	void signIn(final DialogFixture signIn, final Path database, final String password)
	{
		JComboBox<?> files = SwingSteps.named(robot, signIn.target(), "cmbApplicationFile",
			JComboBox.class);
		Object selected = GuiActionRunner.execute(() -> files.getSelectedItem());
		if (!database.toString().equals(String.valueOf(selected)))
		{
			SwingSteps.clickLater(button(signIn, "btnApplicationFileChooser"));
			SwingSteps.approveInChooser(robot, database.toFile());
			SwingSteps.waitUntil("the dialog offers " + database, () -> database.toString()
				.equals(String.valueOf(GuiActionRunner.execute(() -> files.getSelectedItem()))));
		}
		SwingSteps.ensureChecked(box(signIn, "cbxMasterPw"), true);
		type(signIn, "txtMasterPw", password);
		pressOk(signIn);
	}

	void pressOk(final DialogFixture signIn)
	{
		JButton ok = button(signIn, "btnOk");
		SwingSteps.waitUntilEnabled(ok, "the OK of " + SIGN_IN_TITLE);
		SwingSteps.clickLater(ok);
		SwingSteps.waitUntilClosed(signIn.target(), "the dialog " + SIGN_IN_TITLE);
	}

	void type(final DialogFixture dialog, final String name, final String text)
	{
		RealKeyboard.type(robot,
			SwingSteps.named(robot, dialog.target(), name, JTextComponent.class), text);
	}

	JButton button(final DialogFixture dialog, final String name)
	{
		return SwingSteps.named(robot, dialog.target(), name, JButton.class);
	}

	JCheckBox box(final DialogFixture dialog, final String name)
	{
		return SwingSteps.named(robot, dialog.target(), name, JCheckBox.class);
	}
}
