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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * The names the "Properties" tab takes for a custom property: a name that is empty, one of the five
 * KeePass standard names or one the entry already has would overwrite another field in a KeePass
 * export, so the dialog refuses it and asks again with what was typed
 * (astrapi69/mystic-crypt-ui#865)
 */
class PropertiesPanelFieldNamesTest
{

	/** What the panel was told to show to the person */
	private final List<String> refusals = new ArrayList<>();

	private static MysticCryptEntryModelBean anEntryWithOneProperty()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
		entry.setProperties(new ArrayList<>(List.of(new KeyValuePair<>("pin", "1111"))));
		return entry;
	}

	/**
	 * A panel whose dialog gets the key typed in and is answered with OK the first time and with
	 * Cancel the second time, which is the person giving up after the refusal
	 */
	private PropertiesPanel answering(final MysticCryptEntryModelBean entry, final String typedKey)
	{
		return new PropertiesPanel(BaseModel.of(entry))
		{
			private int asked;

			@Override
			protected int askForProperty(final PropertiesNewEntryPanel panel, final String title)
			{
				panel.getTxtKey().setText(typedKey);
				panel.getTxtValue().setText("typed");
				return ++asked == 1 ? JOptionPane.OK_OPTION : JOptionPane.CANCEL_OPTION;
			}

			@Override
			protected void showRefusal(final String message)
			{
				refusals.add(message);
			}
		};
	}

	private static List<String> namesIn(final MysticCryptEntryModelBean entry)
	{
		return entry.getProperties().stream().map(KeyValuePair::getKey).toList();
	}

	@ParameterizedTest(name = "a new property named \"{0}\" is refused")
	@ValueSource(strings = { "", "   ", "Title", "UserName", "Password", "URL", "Notes", "pin" })
	@DisplayName("The dialog of a new property refuses an empty name, a standard name and a taken name")
	void aNewPropertyWithAnUnusableName_isRefused(final String typedKey)
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();
		PropertiesPanel panel = answering(entry, typedKey);

		panel.onAdd(null);

		assertEquals(List.of("pin"), namesIn(entry));
		assertEquals(1, panel.getTblProperties().getRowCount());
		assertEquals(1, refusals.size());
	}

	@ParameterizedTest(name = "a new property named \"{0}\" is taken")
	@ValueSource(strings = { "password", "PASSWORD", "Pin", "title ", "other" })
	@DisplayName("A name that differs from a standard or taken name is taken: the comparison is exact")
	void aNewPropertyWithAFineName_isTaken(final String typedKey)
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();

		answering(entry, typedKey).onAdd(null);

		assertEquals(List.of("pin", typedKey), namesIn(entry));
		assertTrue(refusals.isEmpty());
	}

	@Test
	@DisplayName("The refusal says what is wrong with the name")
	void theRefusal_saysWhatIsWrong()
	{
		answering(anEntryWithOneProperty(), "Password").onAdd(null);

		assertTrue(refusals.get(0).contains("\"Password\""), refusals.get(0));
	}

	@ParameterizedTest(name = "renaming a property to \"{0}\" is refused")
	@ValueSource(strings = { "", "Notes", "second" })
	@DisplayName("The edit dialog refuses to rename a property to an empty, a standard or a taken name")
	void renamingAPropertyToAnUnusableName_isRefused(final String typedKey)
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();
		entry.getProperties().add(new KeyValuePair<>("second", "2"));
		PropertiesPanel panel = answering(entry, typedKey);
		panel.getTblProperties().setRowSelectionInterval(0, 0);

		panel.onEditSelected();

		assertEquals(List.of("pin", "second"), namesIn(entry));
		assertEquals(1, refusals.size());
	}

	@Test
	@DisplayName("The edit dialog takes a change of the value that keeps a name a vault already holds")
	void editingTheValueOfAnExistingCollision_isNotRefused()
	{
		MysticCryptEntryModelBean entry = anEntryWithOneProperty();
		entry.getProperties().add(new KeyValuePair<>("Password", "old"));
		PropertiesPanel panel = answering(entry, "Password");
		panel.getTblProperties().setRowSelectionInterval(1, 1);

		panel.onEditSelected();

		assertEquals(List.of("pin", "Password"), namesIn(entry));
		assertEquals("typed", entry.getProperties().get(1).getValue());
		assertTrue(refusals.isEmpty());
	}
}
