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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The keys of a file as the window lists them, and the ticks that choose what is copied
 */
class KeyCopyTableModelTest
{

	private static final String PRIMARY = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String SUBKEY = "89ABCDEF0123456789ABCDEF0123456789ABCDEF";

	private final KeyCopyPanelModel window = new KeyCopyPanelModel();

	private final KeyCopyTableModel table = new KeyCopyTableModel(window);

	KeyCopyTableModelTest()
	{
		window.setKeys(
			new SecretKeysInFile(List.of(new SecretKeyInFile(PRIMARY, PRIMARY, "SC", null, false),
				new SecretKeyInFile(SUBKEY, PRIMARY, "S", null, true)), ""));
		window.setChosen(new LinkedHashSet<>(Set.of(SUBKEY)));
	}

	private List<Object> row(final int row)
	{
		return IntStream.range(0, table.getColumnCount())
			.mapToObj(column -> table.getValueAt(row, column)).toList();
	}

	@Test
	@DisplayName("each key is a row with its tick, its kind, its fingerprint, its use, its expiry "
		+ "and whether its secret part is there")
	void keys_areRows()
	{
		assertEquals(List.of("copy", "key", "fingerprint", "use", "expires", "secret part"),
			IntStream.range(0, table.getColumnCount()).mapToObj(table::getColumnName).toList());
		assertEquals(2, table.getRowCount());
		assertEquals(
			List.of(false, "primary", KeyRows.grouped(PRIMARY), "[SC]", "never", "not in the file"),
			row(0));
		assertEquals(
			List.of(true, "subkey", KeyRows.grouped(SUBKEY), "[S]", "never", "in the file"),
			row(1));
		assertEquals(Boolean.class, table.getColumnClass(KeyCopyTableModel.COPY_COLUMN));
		assertEquals(String.class, table.getColumnClass(KeyCopyTableModel.FINGERPRINT_COLUMN));
	}

	@Test
	@DisplayName("only the tick can be changed, and only of a key whose secret part is there")
	void onlyTheTick_canBeChanged()
	{
		assertFalse(table.isCellEditable(0, KeyCopyTableModel.COPY_COLUMN));
		assertTrue(table.isCellEditable(1, KeyCopyTableModel.COPY_COLUMN));
		assertFalse(table.isCellEditable(1, KeyCopyTableModel.FINGERPRINT_COLUMN));
	}

	@Test
	@DisplayName("a tick is written into what the window holds")
	void aTick_isWrittenIntoTheModel()
	{
		table.setValueAt(false, 1, KeyCopyTableModel.COPY_COLUMN);
		assertEquals(Set.of(), window.getChosen());

		table.setValueAt(true, 1, KeyCopyTableModel.COPY_COLUMN);
		assertEquals(Set.of(SUBKEY), window.getChosen());
	}
}
