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

import io.github.astrapi69.mystic.crypt.Messages;

/**
 * The words of the view of an open database: the context menus of its tree and of its entries, the
 * dialogs they open and the title its window has on the desktop. Each is read from the bundle in
 * the language the application runs in. The e2e helpers find menus and dialogs by the same
 * constants, so a text is written once.
 */
public enum DatabaseViewText
{

	/** Tree menu: add a node */
	NODE_ADD("dbtree.popup.node.add", "add node..."),

	/** Tree menu: edit the node */
	NODE_EDIT("dbtree.popup.node.edit", "Edit node..."),

	/** Tree menu: duplicate the node with everything under it */
	NODE_DUPLICATE("dbtree.popup.node.duplicate", "Duplicate node..."),

	/** Tree menu: move the node one position up */
	NODE_MOVE_UP("dbtree.popup.node.move.up", "Move up"),

	/** Tree menu: move the node one position down */
	NODE_MOVE_DOWN("dbtree.popup.node.move.down", "Move down"),

	/** Tree menu: move the node under another one */
	NODE_MOVE_TO("dbtree.popup.node.move.to", "Move to node..."),

	/** Tree menu: collapse the node */
	NODE_COLLAPSE("dbtree.popup.node.collapse", "Collapse node"),

	/** Tree menu: expand the node */
	NODE_EXPAND("dbtree.popup.node.expand", "Expand node"),

	/** Node dialog: the label of the name */
	NODE_NAME("dbtree.node.label.name", "Enter name for node:"),

	/** Node dialog: the label of the leaf choice */
	NODE_LEAF("dbtree.node.label.leaf", "Is leaf:"),

	/** Node dialog: the label of the icon choice */
	NODE_ICON("dbtree.node.label.icon", "Icon:"),

	/** What the proposed name of a duplicated node or entry ends with */
	COPY_ENDING("dbtree.duplicate.name.ending", "-Copy"),

	/** Move dialog: the label of the new parent */
	MOVE_UNDER("dbtree.move.label.target", "Move under:"),

	/** The title of the messages that refuse a move */
	MOVE_REFUSED_TITLE("dbtree.move.refused.title", "Move not possible"),

	/** A move refused because two siblings have the same name */
	MOVE_REFUSED_SAME_NAME("dbtree.move.refused.same.name",
		"Two nodes of the same name are on this level. Rename one of them first."),

	/** A move refused because there is no other node */
	MOVE_REFUSED_NO_TARGET("dbtree.move.refused.no.target",
		"There is no other node this one could be moved under."),

	/** A move refused because of the chosen new parent */
	MOVE_REFUSED_TARGET("dbtree.move.refused.target",
		"A node cannot be moved into a leaf or into one of its own children."),

	/** Tree menu and entry menu: delete */
	DELETE("dbtree.popup.delete", "delete"),

	/** The title of the question before something is deleted */
	DELETE_TITLE("dbtree.delete.title", "Confirm deletion"),

	/** The question before something is deleted, its first line */
	DELETE_SURE("dbtree.delete.sure", "Are you sure"),

	/** The question before something is deleted, its second line */
	DELETE_FINAL("dbtree.delete.final", "The delete action is not recoverable"),

	/** Entry menu: copy the user name */
	ENTRY_COPY_USERNAME("dbtree.popup.entry.copy.username", "Copy Username"),

	/** Entry menu: copy the password */
	ENTRY_COPY_PASSWORD("dbtree.popup.entry.copy.password", "Copy Password"),

	/** Entry menu: open the URL in the browser */
	ENTRY_OPEN_URL("dbtree.popup.entry.open.url", "Open url"),

	/** Entry menu: add an entry */
	ENTRY_ADD("dbtree.popup.entry.add", "add..."),

	/** Entry menu: edit the entry */
	ENTRY_EDIT("dbtree.popup.entry.edit", "edit..."),

	/** Entry menu: duplicate the entry */
	ENTRY_DUPLICATE("dbtree.popup.entry.duplicate", "duplicate..."),

	/** Entry menu: select every entry */
	ENTRIES_SELECT_ALL("dbtree.popup.entries.select.all", "select all"),

	/** Entry menu: clear the selection */
	ENTRIES_CLEAR_SELECTION("dbtree.popup.entries.clear.selection", "clear selection"),

	/** The title of the dialog that asks where an attachment is saved */
	ATTACHMENT_SAVE_TITLE("attachment.save.chooser.title", "Specify a file to save"),

	/** The title of the window the view has on the desktop, also used to find it again */
	WINDOW_TITLE("dbtree.window.title", "Key database");

	private final String key;

	private final String english;

	DatabaseViewText(final String key, final String english)
	{
		this.key = key;
		this.english = english;
	}

	/**
	 * The text in the language the application runs in
	 *
	 * @return the text, the English one when the bundle has none
	 */
	public String text()
	{
		return Messages.getString(key, english);
	}
}
