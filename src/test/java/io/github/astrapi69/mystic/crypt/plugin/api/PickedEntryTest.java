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

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The entry a user picked for a plugin's action (#1120, #1092)
 */
class PickedEntryTest
{

	private final String password = TestPasswords.throwaway();

	private final char[] vaultsTitle = "home network".toCharArray();

	private final char[] vaultsPassword = password.toCharArray();

	private final EntryProperty first = new EntryProperty("ssid", "old", false);

	private final EntryProperty last = new EntryProperty("ssid", "home", false);

	private final PickedEntry entry = new PickedEntry(vaultsTitle, vaultsPassword,
		List.of(first, last));

	@Test
	@DisplayName("wiping overwrites the title and the password a plugin holds, and not the ones the entry was made from")
	void wipe_overwritesItsOwnBuffers()
	{
		char[] title = entry.getTitle();
		char[] ownPassword = entry.getPassword();
		assertEquals("home network", new String(title));
		assertEquals(password, new String(ownPassword));

		entry.wipe();

		assertArrayEquals(new char[title.length], title);
		assertArrayEquals(new char[ownPassword.length], ownPassword);
		assertEquals("home network", new String(vaultsTitle));
		assertEquals(password, new String(vaultsPassword));
	}

	@Test
	@DisplayName("the properties come in their order, and by name the last one of it")
	void theProperties_comeInTheirOrder()
	{
		assertEquals(List.of(first, last), entry.getProperties());
		assertEquals(Optional.of(last), entry.getProperty("ssid"));
		assertEquals(Optional.empty(), entry.getProperty("absent"));
	}

	@Test
	@DisplayName("the entry prints nothing of itself")
	void toString_namesNothing()
	{
		assertFalse(entry.toString().contains(password), entry.toString());
		assertFalse(entry.toString().contains("home"), entry.toString());
	}
}
