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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * Deleting the group the entries table shows leaves no group selected, and the table then shows the
 * entries of the top group, which is where a new entry goes (#1343).
 * <p>
 * The table kept the rows of the deleted group: it showed one group's entries while a new entry
 * landed in another, among the rows of a group that no longer existed.
 */
class DeletingTheShownGroupUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();
	private static final String GROUP = "Group To Delete";
	private static final String ENTRY_OF_THE_GROUP = "an entry of the group";
	private static final String ENTRY_AFTER_THE_DELETE = "an entry after the delete";

	@Test
	@DisplayName("after the shown group is deleted, the table shows the top group's entries, where a new entry goes")
	void deletingTheShownGroup_showsTheTopGroupsEntries() throws Exception
	{
		File databaseFile = new File(tempHome, "delete-shown-group-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();

		application.addNodeToTreeRoot(frame, GROUP).selectTreeRowByName(frame, GROUP)
			.addEntry(frame, ENTRY_OF_THE_GROUP, "user", TestPasswords.throwaway());
		assertEquals(List.of(ENTRY_OF_THE_GROUP), application.entriesTableTitles(frame),
			"before the delete the table shows the group's entry");

		application.deleteNode(frame, GROUP);
		assertFalse(application.treeContainsNodeStartingWith(GROUP),
			"the group is gone after the delete");
		assertNull(application.selectedTreeNodeName(),
			"deleting the shown group leaves no group selected");
		assertEquals(application.topGroupEntryTitles(), application.entriesTableTitles(frame),
			"the table shows the entries of the top group");

		application.addEntry(frame, ENTRY_AFTER_THE_DELETE, "user", TestPasswords.throwaway());
		assertTrue(application.topGroupEntryTitles().contains(ENTRY_AFTER_THE_DELETE),
			"with no group selected a new entry goes into the top group");
		assertEquals(application.topGroupEntryTitles(), application.entriesTableTitles(frame),
			"the table shows the group the new entry went into");
	}
}
