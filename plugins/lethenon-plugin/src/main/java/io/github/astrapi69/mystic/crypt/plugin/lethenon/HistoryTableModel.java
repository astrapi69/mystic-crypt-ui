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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.time.Clock;
import java.util.List;
import java.util.Locale;

import io.github.astrapi69.swing.table.model.GenericTableModel;

/**
 * The table of the history window: one line per movement of the wallet, in the words of
 * {@link HistoryWords}. Nothing is editable: the table shows a chain, it does not change one.
 */
class HistoryTableModel extends GenericTableModel<HistoryRow>
{

	private static final long serialVersionUID = 1L;

	/** The column that says when the movement got into a block, or that it waits */
	static final int WHEN = 0;

	/** The column of the block's number */
	static final int BLOCK = 1;

	/** The column that says what happened */
	static final int WHAT = 2;

	/** The column of the amount */
	static final int AMOUNT = 3;

	/** The column of the fee */
	static final int FEE = 4;

	/** The column of the account on the other side */
	static final int OTHER_SIDE = 5;

	/** The column of the note */
	static final int NOTE = 6;

	private final Locale locale;

	private final transient Clock clock;

	private final List<String> columnNames;

	/**
	 * Instantiates a new {@link HistoryTableModel}
	 *
	 * @param locale
	 *            the language of the window
	 * @param clock
	 *            the time and the zone the window is read in
	 */
	HistoryTableModel(final Locale locale, final Clock clock)
	{
		this.locale = locale;
		this.clock = clock;
		columnNames = List.of(text("lethenon.history.column.when", "When"),
			text("lethenon.history.column.block", "Block"),
			text("lethenon.history.column.what", "What"),
			text("lethenon.history.column.amount", "Amount"),
			text("lethenon.history.column.fee", "Fee"),
			text("lethenon.history.column.other.side", "Other side"),
			text("lethenon.history.column.note", "Note"));
	}

	private String text(final String key, final String defaultValue)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}

	@Override
	public int getColumnCount()
	{
		return columnNames.size();
	}

	@Override
	public String getColumnName(final int column)
	{
		return columnNames.get(column);
	}

	@Override
	public Object getValueAt(final int rowIndex, final int columnIndex)
	{
		HistoryRow row = get(rowIndex);
		return switch (columnIndex)
		{
			case WHEN -> HistoryWords.when(row.movement(), clock, locale);
			case BLOCK -> HistoryWords.block(row.movement(), locale);
			case WHAT -> HistoryWords.what(row.movement(), locale);
			case AMOUNT -> HistoryWords.amount(row.movement(), locale);
			case FEE -> HistoryWords.fee(row.movement(), locale);
			case OTHER_SIDE -> HistoryWords.otherSideInTheTable(row, locale);
			case NOTE -> HistoryWords.note(row.movement());
			default -> throw new IllegalArgumentException(
				"the history has " + columnNames.size() + " columns, not " + columnIndex);
		};
	}
}
