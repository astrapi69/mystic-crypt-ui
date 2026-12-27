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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation.simple;

import java.util.Map;
import java.util.Optional;

import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationRule;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationMessages;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleTableRow;
import io.github.astrapi69.swing.table.model.GenericTableModel;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

/**
 * The class {@link CharacterObfuscationRulesTableModel}.
 */
@Getter
@ToString(callSuper = true)
@Builder
public class CharacterObfuscationRulesTableModel
	extends
		GenericTableModel<RuleTableRow<Character, ObfuscationRule<Character, Character>>>
{

	/** The Constant DELETE. */
	public static final String DELETE = ObfuscationMessages
		.getString("obfuscation.rule.table.column.delete", "Delete");

	/** The Constant REPLACE_WITH. */
	public static final String EDIT = ObfuscationMessages
		.getString("obfuscation.rule.table.column.edit", "Edit");

	/** The Constant ORIGINAL_CHAR. */
	public static final String ORIGINAL_CHAR = ObfuscationMessages
		.getString("obfuscation.rule.table.column.original.char", "Original character");

	/** The Constant REPLACE_WITH. */
	public static final String REPLACE_WITH = ObfuscationMessages
		.getString("obfuscation.rule.table.column.replace.with", "Replace with");

	/**
	 * The constant serialVersionUID.
	 */
	private static final long serialVersionUID = 1L;

	/** The can edit. */
	private final boolean[] canEdit = new boolean[] { false, false, true, true };

	/** The column names. */
	private final String[] columnNames = { ORIGINAL_CHAR, REPLACE_WITH, EDIT, DELETE };

	/**
	 * {@inheritDoc}
	 */
	@Override
	public Class<?> getColumnClass(final int c)
	{
		switch (c)
		{
			case 0 :
				return Character.class;
			case 1 :
				return Character.class;
			case 2 :
				return ObfuscationRule.class;
			case 3 :
				return ObfuscationRule.class;
			default :
				return Character.class;
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public int getColumnCount()
	{
		return columnNames.length;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public String getColumnName(final int col)
	{
		return columnNames[col];
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public Object getValueAt(final int row, final int col)
	{
		final RuleTableRow<Character, ObfuscationRule<Character, Character>> ruleRow = getData()
			.get(row);
		ObfuscationRule<Character, Character> obfuscationRule = ruleRow.getValue();
		switch (col)
		{
			case 0 :
				return obfuscationRule.getCharacter();
			case 1 :
				return obfuscationRule.getReplaceWith();
			case 2 :
				return obfuscationRule;
			case 3 :
				return obfuscationRule;
			default :
				return null;
		}
	}

	public Optional<RuleTableRow<Character, ObfuscationRule<Character, Character>>> indexOf(
		Character character)
	{
		for (final RuleTableRow<Character, ObfuscationRule<Character, Character>> row : getData())
		{
			if (row.getKey().equals(character))
			{
				return Optional.of(row);
			}
		}
		return Optional.empty();
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public boolean isCellEditable(final int rowIndex, final int columnIndex)
	{
		return canEdit[columnIndex];
	}

	/**
	 * To map.
	 *
	 * @return the map
	 */
	public Map<Character, ObfuscationRule<Character, Character>> toMap()
	{
		return RuleTableRow.toMap(getData());
	}

}
