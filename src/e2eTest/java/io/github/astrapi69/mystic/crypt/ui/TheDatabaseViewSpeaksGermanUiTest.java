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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Locale;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.ui.attachment.AttachmentContent;

/**
 * The view of an open database - the context menus of its tree and of its entries, the dialogs they
 * open and the window it has on the desktop - and what an attachment shows, in a German run (#150)
 */
class TheDatabaseViewSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The node a new database comes with */
	private static final String NODE = "mykeys";

	private ApplicationSteps application;

	private FrameFixture frame;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void openTheDatabase() throws Exception
	{
		File databaseFile = new File(tempHome, "german-view.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		frame = application.showMainFrame();
	}

	@Test
	@DisplayName("the context menus of the tree have German texts")
	void theContextMenusOfTheTree_areShownInGerman()
	{
		assertEquals(List.of("Knoten hinzufügen..."), application.treeRootPopupTexts(frame));
		assertEquals(
			List.of("Knoten hinzufügen...", "Knoten bearbeiten...", "Knoten duplizieren...",
				"Löschen", "Nach oben", "Nach unten", "Unter anderen Knoten verschieben...",
				"Knoten zuklappen", "Knoten aufklappen"),
			application.treeNodePopupTexts(frame, NODE));
	}

	@Test
	@DisplayName("the context menu of an entry has German texts")
	void theContextMenuOfAnEntry_isShownInGerman()
	{
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, "Konto", "nutzer", TestPasswords.throwaway());
		application.selectEntryRowByTitle(frame, "Konto");

		assertEquals(List.of("Benutzername kopieren", "Passwort kopieren", "URL öffnen",
			"Hinzufügen...", "Bearbeiten...", "Duplizieren...", "Löschen",
			"Auswahl nach KeePass exportieren...", "Alles auswählen", "Auswahl aufheben"),
			application.selectedEntryPopupTexts(frame));
	}

	@Test
	@DisplayName("the dialog of a new node has German labels that fit")
	void theDialogOfANewNode_isShownInGerman()
	{
		application.chooseFromTreeRootPopup(frame, "Knoten hinzufügen...");
		DialogFixture newNode = application.findDialogWithTitle("Neuer Knoten");

		assertEquals(List.of(), ShownTexts.missingIn(newNode.target(), "Name des Knotens:",
			"Ist ein Blatt:", "Symbol:"));
		assertEquals(List.of(), CutOffContent.onceLaidOut(newNode.target()));
	}

	@Test
	@DisplayName("a duplicate is offered with a German ending and a German label")
	void theNameOfADuplicate_isProposedInGerman()
	{
		application.chooseFromTreeNodePopup(frame, NODE, "Knoten duplizieren...");
		DialogFixture duplicate = application.findDialogWithTitle("Name für das Duplikat");

		assertEquals(NODE + "-Kopie",
			GuiActionRunner.execute(() -> duplicate.textBox().target().getText()));
		assertEquals(List.of(), ShownTexts.missingIn(duplicate.target(), "Name des Knotens:"));
	}

	@Test
	@DisplayName("moving the only node says in German that there is no other one")
	void movingTheOnlyNode_isRefusedInGerman()
	{
		application.chooseFromTreeNodePopup(frame, NODE, "Unter anderen Knoten verschieben...");
		DialogFixture refusal = application.findDialogWithTitle("Verschieben nicht möglich");

		assertShows(refusal,
			"Es gibt keinen anderen Knoten, unter den dieser verschoben werden könnte.");
	}

	@Test
	@DisplayName("the dialog that moves a node has a German title and label")
	void theDialogThatMovesANode_isShownInGerman()
	{
		application.addNodeToTreeRoot(frame, "Bank");
		application.chooseFromTreeNodePopup(frame, NODE, "Unter anderen Knoten verschieben...");
		DialogFixture move = application.findDialogWithTitle("Knoten verschieben");

		assertEquals(List.of(), ShownTexts.missingIn(move.target(), "Verschieben unter:"));
		assertEquals(List.of(), CutOffContent.onceLaidOut(move.target()));
	}

	@Test
	@DisplayName("the question before a node is deleted is German")
	void theQuestionBeforeADeletion_isAskedInGerman()
	{
		application.chooseFromTreeNodePopup(frame, NODE, "Löschen");
		DialogFixture question = application.findDialogWithTitle("Löschen bestätigen");

		assertShows(question, "Bist du sicher?");
		assertShows(question, "Das Löschen lässt sich nicht rückgängig machen.");
	}

	@Test
	@DisplayName("the window of the database on the desktop has a German title")
	void theWindowOnTheDesktop_hasAGermanTitle()
	{
		GuiActionRunner
			.execute(() -> MysticCryptApplicationFrame.getInstance().switchToDesktopPane());

		assertTrue(application.isInternalFrameShowing("Datenbankansicht"));
	}

	@Test
	@DisplayName("an attachment that is empty or not text is described in German")
	void anAttachmentThatIsNotShown_isDescribedInGerman()
	{
		FileContentInfo empty = FileContentInfo.builder().name("leer.bin").content(new byte[0])
			.build();
		FileContentInfo binary = FileContentInfo.builder().name("bild.png")
			.content(new byte[] { 0, 1, 2 }).checksum("abc").build();

		assertEquals("Dieser Anhang ist leer.", AttachmentContent.readable(empty));
		assertEquals(
			String.join(System.lineSeparator(), "bild.png", "3 Bytes, nicht als Text angezeigt.",
				"\"Speichern unter\" schreibt ihn in eine Datei.", "Prüfsumme: abc"),
			AttachmentContent.readable(binary));
	}

	/** The text may sit inside the HTML of a message, so it is looked for as a part */
	private static void assertShows(final DialogFixture dialog, final String text)
	{
		List<String> shown = ShownTexts.in(dialog.target());
		assertTrue(shown.stream().anyMatch(candidate -> candidate.contains(text)),
			"'" + text + "' is not among " + shown);
	}
}
