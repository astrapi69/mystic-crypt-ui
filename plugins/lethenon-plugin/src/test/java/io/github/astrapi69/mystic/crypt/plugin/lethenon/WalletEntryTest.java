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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The buffers a wallet's entry holds are overwritten once they are replaced, removed or the entry
 * is closed (lethenon#311). Each test holds the buffer itself across the call and reads it
 * afterwards
 */
class WalletEntryTest
{

	private final WalletEntry entry = WalletEntry.empty();

	@Test
	@DisplayName("closing overwrites every property, protected or not")
	void closing_overwritesEveryProperty()
	{
		char[] words = "abandon zoo".toCharArray();
		char[] network = "testnet".toCharArray();
		entry.setProperty(WalletInVault.MNEMONIC, words, true);
		entry.setProperty(WalletEntry.NETWORK, network, false);

		entry.close();

		assertArrayEquals(new char[11], words);
		assertArrayEquals(new char[7], network);
	}

	@Test
	@DisplayName("a replaced value is overwritten, and the new one stays")
	void aReplacedValue_isOverwritten()
	{
		char[] before = "abandon zoo".toCharArray();
		entry.setProperty(WalletInVault.MNEMONIC, before, true);

		entry.setProperty(WalletInVault.MNEMONIC, "ability able".toCharArray(), true);

		assertArrayEquals(new char[11], before);
		assertEquals("ability able", entry.textOf(WalletInVault.MNEMONIC));
	}

	@Test
	@DisplayName("setting the same buffer again keeps its value")
	void theSameBufferAgain_keepsItsValue()
	{
		char[] words = "abandon zoo".toCharArray();
		entry.setProperty(WalletInVault.MNEMONIC, words, false);

		entry.setProperty(WalletInVault.MNEMONIC, words, true);

		assertEquals("abandon zoo", entry.textOf(WalletInVault.MNEMONIC));
	}
}
