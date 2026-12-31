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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.finder.JOptionPaneFinder;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * "Save As" that cannot write its file leaves the open database where it was. The open database had
 * already been pointed at the chosen file, so the next "Save" went there again and never to the
 * database that was opened
 */
class AFailedSaveAsKeepsTheOpenDatabaseUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String ENTRY_TITLE = "saved where it was opened";

	private static final String FAILURE_TITLE = Messages.getString("dialog.save.failed.title",
		"The database could not be saved");

	@Test
	@DisplayName("after a Save As that failed, Save writes the database that was opened")
	void afterAFailedSaveAs_saveWritesTheOpenedDatabase() throws Exception
	{
		File opened = new File(tempHome, "the-open-one.mcrdb");
		createDatabaseFileHeadless(opened, MASTER_PASSWORD);
		File refused = aFileThatCannotBeWritten("elsewhere.mcrdb");
		ApplicationSteps application = signInWithExistingDatabase(opened, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0).addEntry(frame, ENTRY_TITLE, "someone",
			TestPasswords.throwaway());

		saveAs(application, refused);
		readAndDismissTheFailure();

		assertTrue(
			GuiActionRunner.execute(
				() -> MysticCryptApplicationFrame.getInstance().getModelObject().isDirty()),
			"the entry is still unsaved");

		application.saveDatabase();
		shutdownApplication();

		ApplicationSteps reopened = signInWithExistingDatabase(opened, MASTER_PASSWORD);
		reopened.selectTreeRow(reopened.showMainFrame(), 0);
		assertTrue(reopened.entryExistsWithTitle(ENTRY_TITLE),
			"the entry is in the database that was opened");
	}

	@Test
	@DisplayName("a Save As that failed leaves no empty file that looks like a database")
	void aFailedSaveAs_leavesNoEmptyFile() throws Exception
	{
		File opened = new File(tempHome, "the-open-one.mcrdb");
		createDatabaseFileHeadless(opened, MASTER_PASSWORD);
		File refused = aFileThatCannotBeWritten("elsewhere.mcrdb");
		ApplicationSteps application = signInWithExistingDatabase(opened, MASTER_PASSWORD);
		application.showMainFrame();

		saveAs(application, refused);
		readAndDismissTheFailure();

		assertFalse(refused.exists(),
			"nothing was there before, and nothing was written: " + refused.length() + " bytes");
	}

	/**
	 * A file whose work in progress cannot be written, since a directory with something in it
	 * stands in its place. It stops every user, root included, where taking away permissions would
	 * not
	 */
	private File aFileThatCannotBeWritten(final String name) throws Exception
	{
		File inTheWay = new File(tempHome, name + ".part");
		assertTrue(inTheWay.mkdir());
		Files.writeString(new File(inTheWay, "occupied").toPath(), "so that nobody removes it");
		return new File(tempHome, name);
	}

	private void saveAs(final ApplicationSteps application, final File target)
	{
		application.fireMenuItem(MenuId.SAVE_AS_APPLICATION_FILE.propertiesKey());
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(15, TimeUnit.SECONDS).using(robot).target();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(target);
			fileChooser.approveSelection();
		});
	}

	private void readAndDismissTheFailure()
	{
		JOptionPaneFinder.findOptionPane().withTimeout(15, TimeUnit.SECONDS).using(robot)
			.requireTitle(FAILURE_TITLE).okButton().click();
		robot.waitForIdle();
	}
}
