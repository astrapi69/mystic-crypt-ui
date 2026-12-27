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
import java.io.IOException;
import java.nio.file.Files;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The {@code ***} button shows or hides the typed master password, so it is usable exactly while
 * the master password is: in the sign-in dialog and in "Create your master key". Choosing a
 * database file set it by the key file's checkbox instead, so a password typed without a key file
 * could not be shown any more.
 */
class TheShowPasswordButtonFollowsThePasswordUiTest extends AbstractUiTest
{

	@Test
	@DisplayName("sign-in with a password alone: the button stays usable once a database is chosen")
	void signInWithAPassword_keepsTheButton() throws IOException
	{
		SignInDialogSteps signIn = launchApplication().uncheckKeyFile().checkMasterPassword();
		signIn.dialog().button("btnMasterPw").requireEnabled();

		signIn.browseApplicationFile(aDatabaseFile());

		signIn.dialog().textBox("txtMasterPw").requireEnabled();
		signIn.dialog().button("btnMasterPw").requireEnabled();
	}

	@Test
	@DisplayName("sign-in with a key file alone: the button stays off once a database is chosen")
	void signInWithAKeyFile_keepsTheButtonOff() throws IOException
	{
		SignInDialogSteps signIn = launchApplication().uncheckMasterPassword().checkKeyFile();
		signIn.dialog().button("btnMasterPw").requireDisabled();

		signIn.browseApplicationFile(aDatabaseFile());

		signIn.dialog().textBox("txtMasterPw").requireDisabled();
		signIn.dialog().button("btnMasterPw").requireDisabled();
	}

	@Test
	@DisplayName("a new database with a password alone: the button stays usable once its file is chosen")
	void newDatabaseWithAPassword_keepsTheButton()
	{
		CreateMasterKeySteps newDatabase = launchApplication()
			.startNewDatabase(new File(tempHome, "first.mcrdb")).checkMasterPassword();
		newDatabase.dialog().button("btnMasterPw").requireEnabled();

		newDatabase.browseApplicationFile(new File(tempHome, "second.mcrdb"));

		newDatabase.dialog().textBox("txtMasterPw").requireEnabled();
		newDatabase.dialog().button("btnMasterPw").requireEnabled();
	}

	private File aDatabaseFile() throws IOException
	{
		File databaseFile = new File(tempHome, "chosen.mcrdb");
		Files.writeString(databaseFile.toPath(), "not opened here");
		return databaseFile;
	}
}
