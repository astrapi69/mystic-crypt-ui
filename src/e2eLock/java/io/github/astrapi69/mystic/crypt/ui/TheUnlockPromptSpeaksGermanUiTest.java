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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.Window;
import java.io.File;
import java.util.List;
import java.util.Locale;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.action.LockWorkspaceAction;

/**
 * The prompt that unlocks the workspace, in a German run (#150)
 */
class TheUnlockPromptSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@Test
	@DisplayName("the unlock prompt has a German title, and closing the database finds it by that title")
	void theUnlockPrompt_isGermanAndIsFoundAgain() throws Exception
	{
		File databaseFile = new File(tempHome, "german-lock.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();

		application.lockWorkspace();

		Window prompt = application.findDialogWithTitle("Arbeitsbereich entsperren").target();
		assertEquals(List.of(), ShownTexts.missingIn(prompt,
			"Gib das Master-Passwort ein, um den Arbeitsbereich zu entsperren:", "OK", "Abbrechen"),
			() -> "missing among " + ShownTexts.in(prompt));
		assertEquals(List.of(), CutOffContent.onceLaidOut(prompt));

		GuiActionRunner.execute(LockWorkspaceAction::dismissUnlockPrompt);

		assertFalse(GuiActionRunner.execute(prompt::isShowing),
			"the prompt outlives the database it belongs to");
	}
}
