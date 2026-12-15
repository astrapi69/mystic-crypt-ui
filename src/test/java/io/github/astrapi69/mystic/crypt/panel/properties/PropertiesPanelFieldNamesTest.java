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
package io.github.astrapi69.mystic.crypt.panel.properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JOptionPane;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * The names the "Properties" tab takes for a custom property: a name that is empty, one of the five
 * KeePass standard names or one the entry already has would overwrite another field in a KeePass
 * export (astrapi69/mystic-crypt-ui#865). Today's behaviour, pinned before the fix
 */
class PropertiesPanelFieldNamesTest
{

	private static MysticCryptEntryModelBean anEntryWithOneProperty()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
		entry.setProperties(new ArrayList<>(List.of(new KeyValuePair<>("pin", "1111"))));
		return entry;
	}

	private static PropertiesPanel answering(final MysticCryptEntryModelBean entry,
		final String typedKey)
	{
		return new PropertiesPanel(BaseModel.of(entry))
		{
			@Override
			protected int askForProperty(final PropertiesNewEntryPanel panel, final String title)
			{
				panel.getTxtKey().setText(typedKey);
				panel.getTxtValue().setText("typed");
				return JOptionPane.OK_OPTION;
			}
		};
	}

	private static List<String> namesIn(final MysticCryptEntryModelBean entry)
	{
		return entry.getProperties().stream().map(KeyValuePair::getKey).toList();
	}

	@Test
	@DisplayName("Today the dialog of a new property takes the name Password")
	void aNewPropertyNamedPassword_isTaken()
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();

		answering(entry, "Password").onAdd(null);

		assertEquals(List.of("pin", "Password"), namesIn(entry));
	}

	@Test
	@DisplayName("Today the dialog of a new property takes an empty name, which the field delivers as null")
	void aNewPropertyWithNoName_isTaken()
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();

		answering(entry, "").onAdd(null);

		assertEquals(Arrays.asList("pin", null), namesIn(entry));
	}

	@Test
	@DisplayName("Today the dialog of a new property takes a name the entry already has")
	void aNewPropertyWithATakenName_isTaken()
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();

		answering(entry, "pin").onAdd(null);

		assertEquals(List.of("pin", "pin"), namesIn(entry));
	}

	@Test
	@DisplayName("Today the edit dialog renames a property to a standard name")
	void renamingAPropertyToAStandardName_isTaken()
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();
		PropertiesPanel panel = answering(entry, "Notes");
		panel.getTblProperties().setRowSelectionInterval(0, 0);

		panel.onEditSelected();

		assertEquals(List.of("Notes"), namesIn(entry));
	}
}
