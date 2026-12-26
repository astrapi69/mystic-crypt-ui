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
package io.github.astrapi69.mystic.crypt.vault.frozen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * Until 9.0 writes the new format, the application still stores its model in the old one, so a
 * field it starts to store belongs into the frozen copy as well: a vault holding it would lose it
 * on the way through the frozen reader, without a word (#866). The names have to be the same,
 * because they are the names of the elements in the file
 */
class FrozenCopiesHoldEveryStoredFieldTest
{

	static Stream<Arguments> typesOfAVault()
	{
		ApplicationModelBean model = AVaultWithEveryField.model();
		MysticCryptEntryModelBean entry = AVaultWithEveryField.entry(1, "the bank");
		return Stream.of(Arguments.of(model, FrozenVault.class),
			Arguments.of(model.getMasterPwFileModelBean(), FrozenSignIn.class),
			Arguments.of(model.getMasterPwFileModelBean().getKeyFileInfo(), FrozenFile.class),
			Arguments.of(AVaultWithEveryField.node(), FrozenTreeNode.class),
			Arguments.of(AVaultWithEveryField.group(), FrozenTreeElement.class),
			Arguments.of(entry, FrozenEntry.class),
			Arguments.of(AVaultWithEveryField.attachment(), FrozenAttachment.class),
			Arguments.of(AVaultWithEveryField.property(), FrozenProperty.class),
			Arguments.of(entry.getDateTimesOfModification(), FrozenModificationTimes.class));
	}

	private static List<Field> storedFields(final Class<?> type)
	{
		List<Field> stored = new ArrayList<>();
		for (Class<?> declaring = type; declaring != Object.class; declaring = declaring
			.getSuperclass())
		{
			for (Field field : declaring.getDeclaredFields())
			{
				if (!Modifier.isStatic(field.getModifiers())
					&& !Modifier.isTransient(field.getModifiers()))
				{
					stored.add(field);
				}
			}
		}
		assertFalse(stored.isEmpty(), "no stored field found in " + type);
		return stored;
	}

	private static TreeSet<String> names(final Class<?> type)
	{
		return storedFields(type).stream().map(Field::getName)
			.collect(Collectors.toCollection(TreeSet::new));
	}

	@ParameterizedTest(name = "{1}")
	@MethodSource("typesOfAVault")
	@DisplayName("a frozen copy has exactly the fields its type stores in a vault, under the same names")
	void aCopy_hasTheStoredFieldsOfItsType(final Object stored, final Class<?> copy)
	{
		assertEquals(names(stored.getClass()), names(copy),
			copy.getSimpleName() + " against " + stored.getClass().getName());
	}

	@ParameterizedTest(name = "{1}")
	@MethodSource("typesOfAVault")
	@DisplayName("the vault the converter is tested with sets every stored field, so a new field has to be added to it")
	void theVaultOfTheTests_setsEveryStoredField(final Object stored, final Class<?> copy)
		throws ReflectiveOperationException
	{
		Object untouched = FileInfo.class == stored.getClass()
			? new FileInfo()
			: stored.getClass().getDeclaredConstructor().newInstance();
		List<String> unset = new ArrayList<>();
		for (Field field : storedFields(stored.getClass()))
		{
			field.setAccessible(true);
			Object value = field.get(stored);
			if (value == null || value.equals(field.get(untouched)))
			{
				unset.add(field.getName());
			}
		}
		assertEquals(List.of(), unset, "fields of " + stored.getClass().getName()
			+ " that AVaultWithEveryField leaves as they are");
	}
}
