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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import java.awt.Component;
import java.awt.Dimension;

import javax.swing.Icon;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;

/**
 * Sizes the icon column of the entry table to what it holds: the entry icon or the header text,
 * whichever is wider, so the other columns get the space.
 */
public final class EntryTableColumnWidths
{

	/** The index of the icon column in the entry table. */
	public static final int ICON_COLUMN = 0;

	private EntryTableColumnWidths()
	{
	}

	/**
	 * Gets the width of the icon column.
	 *
	 * @param headerWidth
	 *            the preferred width of the header cell, its text, margins and sort arrow
	 * @param iconWidth
	 *            the width of an entry icon
	 * @param cellMargin
	 *            the space the table leaves around a cell's content
	 * @return the wider of the header and the icon with its margin
	 */
	public static int iconColumnWidth(final int headerWidth, final int iconWidth,
		final int cellMargin)
	{
		return Math.max(headerWidth, iconWidth + cellMargin);
	}

	/**
	 * Sets the preferred, minimum and maximum width of the icon column of the given table. A table
	 * without columns is left as it is.
	 *
	 * @param table
	 *            the entry table
	 */
	public static void applyTo(final JTable table)
	{
		if (table.getColumnModel().getColumnCount() <= ICON_COLUMN)
		{
			return;
		}
		TableColumn column = table.getColumnModel().getColumn(ICON_COLUMN);
		TableCellRenderer headerRenderer = table.getTableHeader().getDefaultRenderer();
		Component header = headerRenderer.getTableCellRendererComponent(table,
			column.getHeaderValue(), false, false, -1, ICON_COLUMN);
		Dimension headerSize = header.getPreferredSize();
		int sortArrowWidth = sortArrowWidth();
		Icon entryIcon = KeePassIcons.of(0);
		int iconWidth = entryIcon != null ? entryIcon.getIconWidth() : 0;
		int width = iconColumnWidth(headerSize.width + sortArrowWidth, iconWidth,
			table.getIntercellSpacing().width + 2 * 2);
		column.setMinWidth(width);
		column.setPreferredWidth(width);
		column.setMaxWidth(width);
	}

	private static int sortArrowWidth()
	{
		Icon arrow = UIManager.getIcon("Table.ascendingSortIcon");
		return arrow != null ? arrow.getIconWidth() : 0;
	}
}
