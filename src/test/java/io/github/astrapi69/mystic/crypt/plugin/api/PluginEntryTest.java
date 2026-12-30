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
package io.github.astrapi69.mystic.crypt.plugin.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * An entry as the plugin that keeps it sees it (#1092)
 */
class PluginEntryTest
{

	private final PluginEntry entry = new PluginEntry();

	@Test
	@DisplayName("a new entry has an identifier of its own, an empty title, no property and no attachment")
	void aNewEntry_isEmpty()
	{
		assertNotEquals(new PluginEntry().getId(), entry.getId());
		assertEquals(0, entry.getTitle().length);
		assertEquals(List.of(), entry.getProperties());
		assertEquals(List.of(), entry.getAttachmentNames());
		assertEquals(Optional.empty(), entry.getProperty("note"));
		assertTrue(entry.getAttachment("wallet.lethwf").isEmpty());
	}

	@Test
	@DisplayName("the title is copied on the way in and on the way out")
	void theTitle_isCopied()
	{
		char[] title = "my wallet".toCharArray();

		entry.setTitle(title);
		title[0] = 'X';
		entry.getTitle()[1] = 'X';

		assertEquals("my wallet", new String(entry.getTitle()));
	}

	@Test
	@DisplayName("setting a property puts it last in place of every one of its name, and the others keep their order")
	void setProperty_replacesEveryOneOfItsName()
	{
		EntryProperty first = new EntryProperty("note", "the first", false);
		EntryProperty other = new EntryProperty("ssid", "home", false);
		EntryProperty second = new EntryProperty("note", "the second", false);
		entry.setProperties(List.of(first, other, second));
		assertEquals(List.of(first, other, second), entry.getProperties());
		assertEquals(Optional.of(second), entry.getProperty("note"), "the last one of a name");

		EntryProperty replacement = new EntryProperty("note", "the only one", true);
		entry.setProperty(replacement);

		assertEquals(List.of(other, replacement), entry.getProperties());
	}

	@Test
	@DisplayName("removing a property removes every one of its name and nothing else")
	void removeProperty_removesEveryOneOfItsName()
	{
		EntryProperty other = new EntryProperty("ssid", "home", false);
		entry.setProperties(List.of(new EntryProperty("note", "the first", false), other,
			new EntryProperty("note", "the second", false)));

		entry.removeProperty("note");
		entry.removeProperty("absent");

		assertEquals(List.of(other), entry.getProperties());
	}

	@Test
	@DisplayName("setting an attachment adds it after the others or replaces the one of its name in its place")
	void setAttachment_addsOrReplaces()
	{
		entry.setAttachment("wallet.lethwf", new byte[] { 1 });
		entry.setAttachment("notes.txt", new byte[] { 2 });
		entry.setAttachment("wallet.lethwf", new byte[] { 3 });

		assertEquals(List.of("wallet.lethwf", "notes.txt"), entry.getAttachmentNames());
		assertArrayEquals(new byte[] { 3 }, entry.getAttachment("wallet.lethwf").orElseThrow());
		assertArrayEquals(new byte[] { 2 }, entry.getAttachment("notes.txt").orElseThrow());
	}

	@Test
	@DisplayName("an attachment is copied on the way in and on the way out")
	void anAttachment_isCopied()
	{
		byte[] content = { 1, 2 };

		entry.setAttachment("wallet.lethwf", content);
		content[0] = 9;
		entry.getAttachment("wallet.lethwf").orElseThrow()[1] = 9;

		assertArrayEquals(new byte[] { 1, 2 }, entry.getAttachment("wallet.lethwf").orElseThrow());
	}

	@Test
	@DisplayName("neither the entry nor a property of it prints a value")
	void toString_namesNoValue()
	{
		String secret = TestPasswords.throwaway();
		EntryProperty property = new EntryProperty("lethenon.mnemonic", secret, true);
		entry.setTitle(secret.toCharArray());
		entry.setProperty(property);

		assertFalse(entry.toString().contains(secret), entry.toString());
		assertFalse(property.toString().contains(secret), property.toString());
		assertTrue(entry.toString().contains(entry.getId().toString()), entry.toString());
		assertTrue(property.toString().contains("lethenon.mnemonic"), property.toString());
	}
}
