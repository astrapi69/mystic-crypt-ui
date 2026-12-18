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

import java.util.List;

import javax.swing.Icon;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.swing.table.model.BaseTableModel;
import io.github.astrapi69.swing.table.model.TableColumnsModel;
import io.github.astrapi69.swing.table.model.thread.ThreadsTableModel;

public class MysticCryptEntryTableModel extends BaseTableModel<MysticCryptEntryModelBean>
{

	/** The bundle key of the header of the icon column. */
	public static final String ICON_COLUMN_KEY = "entry.table.column.icon";

	/** The bundle key of the header of the title column. */
	public static final String TITLE_COLUMN_KEY = "entry.table.column.title";

	/** The bundle key of the header of the username column. */
	public static final String USERNAME_COLUMN_KEY = "entry.table.column.username";

	/** The bundle key of the header of the url column. */
	public static final String URL_COLUMN_KEY = "entry.table.column.url";

	private static String columnName(final String key, final String defaultValue)
	{
		return Messages.getString(key, defaultValue);
	}

	public MysticCryptEntryTableModel()
	{ //@formatter:off
		this(TableColumnsModel.builder().columnNames(
			new String[] { columnName(ICON_COLUMN_KEY, "Icon"), columnName(TITLE_COLUMN_KEY, "Title"),
				columnName(USERNAME_COLUMN_KEY, "Username"), columnName(URL_COLUMN_KEY, "URL") })
			.canEdit(new boolean[] { false, false, false, false })
			.columnClasses(new Class<?>[] { Icon.class, String.class, String.class, String.class })
			.build());
		//@formatter:on
	}

	/**
	 * Instantiates a new {@link ThreadsTableModel} object.
	 *
	 * @param columnsModel
	 *            the column model
	 */
	public MysticCryptEntryTableModel(final TableColumnsModel columnsModel)
	{
		super(columnsModel);
	}

	/**
	 * Returns the value for the cell at <code>columnIndex</code> and <code>rowIndex</code>.
	 *
	 * @param rowIndex
	 *            the row whose value is to be queried
	 * @param columnIndex
	 *            the column whose value is to be queried
	 * @return the value Object at the specified cell
	 */
	@Override
	public Object getValueAt(int rowIndex, int columnIndex)
	{
		List<MysticCryptEntryModelBean> data = getData();
		MysticCryptEntryModelBean mysticCryptEntryModelBean = data.get(rowIndex);
		switch (columnIndex)
		{
			case 0 :
				// the icon of the KeePass index, else the one chosen in the entry editor (#1010); a
				// table column of type Icon is drawn by Swing's own renderer, so no cell renderer
				// is
				// needed for it (#206)
				return EntryIcons.iconOf(mysticCryptEntryModelBean);
			// a table cell is rendered through toString, and a character array's toString is its
			// identity; the text has to become a String to be drawn at all (#294)
			case 1 :
				return EntryText.asText(mysticCryptEntryModelBean.getTitle());
			case 2 :
				return EntryText.asText(mysticCryptEntryModelBean.getUserName());
			case 3 :
				return EntryText.asText(mysticCryptEntryModelBean.getUrl());
			default :
				return null;
		}
	}
}
