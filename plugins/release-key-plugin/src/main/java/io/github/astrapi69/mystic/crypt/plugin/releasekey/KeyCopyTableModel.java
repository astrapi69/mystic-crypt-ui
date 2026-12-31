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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import javax.swing.table.AbstractTableModel;

/**
 * The keys of a secret key file with a check box before each: a tick takes the key into the copy. A
 * key whose secret part is not in the file has none to copy, so its box stays as it is
 */
final class KeyCopyTableModel extends AbstractTableModel
{

	private static final long serialVersionUID = 1L;

	/** The column with the check boxes */
	static final int COPY_COLUMN = 0;

	/** The column with the fingerprints */
	static final int FINGERPRINT_COLUMN = 2;

	private static final List<String> COLUMNS = List.of(
		ReleaseKeyMessages.getString("releasekey.copy.column.copy", "copy"),
		ReleaseKeyMessages.getString("releasekey.column.key", "key"),
		ReleaseKeyMessages.getString("releasekey.column.fingerprint", "fingerprint"),
		ReleaseKeyMessages.getString("releasekey.column.use", "use"),
		ReleaseKeyMessages.getString("releasekey.column.expires", "expires"),
		ReleaseKeyMessages.getString("releasekey.column.secret", "secret part"));

	/** What the window holds, among it the keys and which of them are chosen */
	private final transient KeyCopyPanelModel modelObject;

	/**
	 * The table of a window
	 *
	 * @param modelObject
	 *            what the window holds
	 */
	KeyCopyTableModel(final KeyCopyPanelModel modelObject)
	{
		this.modelObject = modelObject;
	}

	private SecretKeyInFile keyOf(final int row)
	{
		return modelObject.getKeys().keys().get(row);
	}

	@Override
	public int getRowCount()
	{
		return modelObject.getKeys().keys().size();
	}

	@Override
	public int getColumnCount()
	{
		return COLUMNS.size();
	}

	@Override
	public String getColumnName(final int column)
	{
		return COLUMNS.get(column);
	}

	@Override
	public Class<?> getColumnClass(final int column)
	{
		return column == COPY_COLUMN ? Boolean.class : String.class;
	}

	@Override
	public boolean isCellEditable(final int row, final int column)
	{
		return column == COPY_COLUMN && keyOf(row).secretHere();
	}

	@Override
	public Object getValueAt(final int row, final int column)
	{
		SecretKeyInFile key = keyOf(row);
		return switch (column)
		{
			case COPY_COLUMN -> modelObject.getChosen().contains(key.fingerprint());
			case 1 -> key.primary()
				? ReleaseKeyMessages.getString("releasekey.key.primary", "primary")
				: ReleaseKeyMessages.getString("releasekey.key.subkey", "subkey");
			case FINGERPRINT_COLUMN -> KeyRows.grouped(key.fingerprint());
			case 3 -> "[" + key.usage() + "]";
			case 4 -> KeyRows.expiryOf(key.expires(), LocalDate.now(ZoneOffset.UTC));
			default -> key.secretHere()
				? ReleaseKeyMessages.getString("releasekey.copy.secret.here", "in the file")
				: ReleaseKeyMessages.getString("releasekey.copy.secret.stub", "not in the file");
		};
	}

	@Override
	public void setValueAt(final Object value, final int row, final int column)
	{
		String fingerprint = keyOf(row).fingerprint();
		if (Boolean.TRUE.equals(value))
		{
			modelObject.getChosen().add(fingerprint);
		}
		else
		{
			modelObject.getChosen().remove(fingerprint);
		}
		fireTableCellUpdated(row, column);
	}
}
