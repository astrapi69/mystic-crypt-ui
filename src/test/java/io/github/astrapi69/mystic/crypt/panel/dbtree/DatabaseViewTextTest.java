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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The words of the view of an open database: each comes from the bundle, in English and in German,
 * and the English words are the ones the view showed as literals before
 */
class DatabaseViewTextTest
{

	static Stream<Arguments> everyText()
	{
		return Stream.of(
			Arguments.of(DatabaseViewText.NODE_ADD, "dbtree.popup.node.add", "add node...",
				"Knoten hinzufügen..."),
			Arguments.of(DatabaseViewText.NODE_EDIT, "dbtree.popup.node.edit", "Edit node...",
				"Knoten bearbeiten..."),
			Arguments.of(DatabaseViewText.NODE_DUPLICATE, "dbtree.popup.node.duplicate",
				"Duplicate node...", "Knoten duplizieren..."),
			Arguments.of(DatabaseViewText.NODE_MOVE_UP, "dbtree.popup.node.move.up", "Move up",
				"Nach oben"),
			Arguments.of(DatabaseViewText.NODE_MOVE_DOWN, "dbtree.popup.node.move.down",
				"Move down", "Nach unten"),
			Arguments.of(DatabaseViewText.NODE_MOVE_TO, "dbtree.popup.node.move.to",
				"Move to node...", "Unter anderen Knoten verschieben..."),
			Arguments.of(DatabaseViewText.NODE_COLLAPSE, "dbtree.popup.node.collapse",
				"Collapse node", "Knoten zuklappen"),
			Arguments.of(DatabaseViewText.NODE_EXPAND, "dbtree.popup.node.expand", "Expand node",
				"Knoten aufklappen"),
			Arguments.of(DatabaseViewText.NODE_NAME, "dbtree.node.label.name",
				"Enter name for node:", "Name des Knotens:"),
			Arguments.of(DatabaseViewText.NODE_LEAF, "dbtree.node.label.leaf", "Is leaf:",
				"Ist ein Blatt:"),
			Arguments.of(DatabaseViewText.NODE_ICON, "dbtree.node.label.icon", "Icon:", "Symbol:"),
			Arguments.of(DatabaseViewText.COPY_ENDING, "dbtree.duplicate.name.ending", "-Copy",
				"-Kopie"),
			Arguments.of(DatabaseViewText.MOVE_UNDER, "dbtree.move.label.target", "Move under:",
				"Verschieben unter:"),
			Arguments.of(DatabaseViewText.MOVE_REFUSED_TITLE, "dbtree.move.refused.title",
				"Move not possible", "Verschieben nicht möglich"),
			Arguments.of(DatabaseViewText.MOVE_REFUSED_SAME_NAME, "dbtree.move.refused.same.name",
				"Two nodes of the same name are on this level. Rename one of them first.",
				"Auf dieser Ebene gibt es zwei Knoten mit demselben Namen. Benenne zuerst einen davon um."),
			Arguments.of(DatabaseViewText.MOVE_REFUSED_NO_TARGET, "dbtree.move.refused.no.target",
				"There is no other node this one could be moved under.",
				"Es gibt keinen anderen Knoten, unter den dieser verschoben werden könnte."),
			Arguments.of(DatabaseViewText.MOVE_REFUSED_TARGET, "dbtree.move.refused.target",
				"A node cannot be moved into a leaf or into one of its own children.",
				"Ein Knoten lässt sich nicht in ein Blatt oder in einen seiner eigenen Unterknoten verschieben."),
			Arguments.of(DatabaseViewText.DELETE, "dbtree.popup.delete", "delete", "Löschen"),
			Arguments.of(DatabaseViewText.DELETE_TITLE, "dbtree.delete.title", "Confirm deletion",
				"Löschen bestätigen"),
			Arguments.of(DatabaseViewText.DELETE_SURE, "dbtree.delete.sure", "Are you sure",
				"Bist du sicher?"),
			Arguments.of(DatabaseViewText.DELETE_FINAL, "dbtree.delete.final",
				"The delete action is not recoverable",
				"Das Löschen lässt sich nicht rückgängig machen."),
			Arguments.of(DatabaseViewText.ENTRY_COPY_USERNAME, "dbtree.popup.entry.copy.username",
				"Copy Username", "Benutzername kopieren"),
			Arguments.of(DatabaseViewText.ENTRY_COPY_PASSWORD, "dbtree.popup.entry.copy.password",
				"Copy Password", "Passwort kopieren"),
			Arguments.of(DatabaseViewText.ENTRY_OPEN_URL, "dbtree.popup.entry.open.url", "Open url",
				"URL öffnen"),
			Arguments.of(DatabaseViewText.ENTRY_ADD, "dbtree.popup.entry.add", "add...",
				"Hinzufügen..."),
			Arguments.of(DatabaseViewText.ENTRY_EDIT, "dbtree.popup.entry.edit", "edit...",
				"Bearbeiten..."),
			Arguments.of(DatabaseViewText.ENTRY_DUPLICATE, "dbtree.popup.entry.duplicate",
				"duplicate...", "Duplizieren..."),
			Arguments.of(DatabaseViewText.ENTRIES_SELECT_ALL, "dbtree.popup.entries.select.all",
				"select all", "Alles auswählen"),
			Arguments.of(DatabaseViewText.ENTRIES_CLEAR_SELECTION,
				"dbtree.popup.entries.clear.selection", "clear selection", "Auswahl aufheben"),
			Arguments.of(DatabaseViewText.ATTACHMENT_SAVE_TITLE, "attachment.save.chooser.title",
				"Specify a file to save", "Anhang speichern"),
			Arguments.of(DatabaseViewText.WINDOW_TITLE, "dbtree.window.title", "Key database",
				"Datenbankansicht"));
	}

	@ParameterizedTest(name = "{0}: the bundle holds the words in English and in German")
	@MethodSource("everyText")
	void everyText_isInTheBundleInBothLanguages(final DatabaseViewText text, final String key,
		final String english, final String german)
	{
		assertEquals(english, ResourceBundle.getBundle("ui.messages", Locale.ROOT).getString(key));
		assertEquals(german, ResourceBundle.getBundle("ui.messages", Locale.GERMAN).getString(key));
		assertEquals(english, text.text());
	}

	@Test
	@DisplayName("no text of the view is missing from the list above")
	void everyConstant_isListed()
	{
		Set<Object> listed = everyText().map(arguments -> arguments.get()[0])
			.collect(Collectors.toSet());

		assertEquals(EnumSet.allOf(DatabaseViewText.class), listed);
	}
}
