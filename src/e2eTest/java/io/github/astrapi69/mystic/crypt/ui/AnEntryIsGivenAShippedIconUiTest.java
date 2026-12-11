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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;

import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.panel.dbtree.EntryIcons;

/**
 * The icon chooser of the entry editor (#1010): an entry is given a shipped icon through the real
 * dialog, the entries table draws it, and it is still there after save and a new sign-in
 */
class AnEntryIsGivenAShippedIconUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();
	private static final String TITLE = "Bank";

	@Test
	void anEntryKeepsTheIconChosenInTheEditor() throws Exception
	{
		File databaseFile = new File(tempHome, "entry-icon-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		String chosen = KeePassIcons.pathOf(66);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, TITLE, "bank-user", TestPasswords.throwaway());
		application.selectEntryRowByTitle(frame, TITLE);
		assertNull(application.iconPathOfEntryWithTitle(TITLE),
			"a new entry has no icon before one is chosen");
		assertNull(application.tableIconOfEntryWithTitle(frame, TITLE),
			"the table draws no icon for an entry without one");

		application.chooseIconOfSelectedEntry(frame, chosen);

		assertEquals(chosen, application.iconPathOfEntryWithTitle(TITLE),
			"the entry must hold the resource path of the chosen icon");
		assertNotNull(application.tableIconOfEntryWithTitle(frame, TITLE),
			"the table must draw the chosen icon");
		assertEquals(EntryIcons.iconOf(chosen),
			application.tableIconOfEntryWithTitle(frame, TITLE));

		application.saveDatabase();
		shutdownApplication();

		ApplicationSteps reopened = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		assertEquals(chosen, reopened.iconPathOfEntryWithTitle(TITLE),
			"the icon path must survive save and a new sign-in");
	}
}
