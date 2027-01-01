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
package io.github.astrapi69.mystic.crypt.plugin.filecrypt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The passphrase an operation runs with is its own, and gone once the operation closed it */
class EnteredPassphraseTest
{

	private final String passphrase = "throwaway-" + UUID.randomUUID();

	@Test
	void whatTheFieldsHoldCanChange_withoutChangingThePassphrase()
	{
		char[] field = passphrase.toCharArray();
		char[] repetition = passphrase.toCharArray();
		try (EnteredPassphrase entered = EnteredPassphrase.typedTwice(field, repetition))
		{
			field[0] = '?';
			repetition[1] = '?';

			assertEquals(passphrase, String.valueOf(entered.characters()));
		}
	}

	@Test
	void theCharactersAreOverwritten_onceItIsClosed()
	{
		char[] field = passphrase.toCharArray();
		EnteredPassphrase entered = EnteredPassphrase.typedOnce(field);
		char[] characters = entered.characters();

		entered.close();

		assertArrayEquals(new char[passphrase.length()], characters);
		assertEquals(passphrase, String.valueOf(field), "the field keeps what it holds");
	}

	static Stream<String> repetitions()
	{
		return Stream.of("", " ", UUID.randomUUID().toString());
	}

	@ParameterizedTest(name = "repeated as ''{0}''")
	@MethodSource("repetitions")
	void aRepetitionThatDiffers_isRefused(String repetition)
	{
		try (EnteredPassphrase entered = EnteredPassphrase.typedTwice(passphrase.toCharArray(),
			repetition.toCharArray()))
		{
			assertEquals("the two passphrases are not the same",
				assertThrows(IllegalArgumentException.class, entered::characters).getMessage());
		}
	}
}
