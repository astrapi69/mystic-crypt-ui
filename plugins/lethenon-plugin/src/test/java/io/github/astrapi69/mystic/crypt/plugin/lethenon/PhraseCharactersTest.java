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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.Wallet;

/**
 * The phrase of a wallet exists as characters for as long as something is made of it, and they are
 * overwritten afterwards (lethenon#311)
 */
class PhraseCharactersTest
{

	private static final char[] THREE_WORDS = "abandon ability zoo".toCharArray();

	static Stream<Arguments> phrases()
	{
		return Stream.of(Arguments.of("no word", List.of(), ""),
			Arguments.of("one word", List.of("abandon"), "abandon"), Arguments.of("three words",
				List.of("abandon", "ability", "zoo"), "abandon ability zoo"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("phrases")
	@DisplayName("the phrase is the words separated by single spaces, and is overwritten afterwards")
	void thePhrase_isTheWords_andIsOverwrittenAfterwards(final String caseName,
		final List<String> words, final String expected)
	{
		AtomicReference<char[]> handedOut = new AtomicReference<>();

		String seen = PhraseCharacters.with(words, phrase -> {
			handedOut.set(phrase);
			return new String(phrase);
		});

		assertEquals(expected, seen);
		assertArrayEquals(new char[expected.length()], handedOut.get());
	}

	@Test
	@DisplayName("the phrase is overwritten when nothing could be made of it, too")
	void thePhrase_isOverwritten_whenItsUseFails()
	{
		AtomicReference<char[]> handedOut = new AtomicReference<>();

		assertThrows(IllegalArgumentException.class,
			() -> PhraseCharacters.with(List.of("abandon", "zoo"), phrase -> {
				handedOut.set(phrase);
				return Wallet.fromPhrase(phrase);
			}));

		assertArrayEquals(new char[11], handedOut.get());
	}

	@Test
	@DisplayName("a wallet's own 24 words give that wallet back")
	void aWalletsWords_giveThatWallet()
	{
		try (Wallet wallet = Wallet.create())
		{
			List<String> words = List.of(new String(wallet.phraseChars()).split(" "));

			assertEquals(wallet.address(),
				PhraseCharacters.with(words, Wallet::fromPhrase).address());
		}
	}

	@ParameterizedTest(name = "position {0} is \"{1}\"")
	@CsvSource({ "1, abandon", "2, ability", "3, zoo", "4, ''", "24, ''" })
	@DisplayName("a word is read at its position, and there is none after the last")
	void aWord_isReadAtItsPosition(final int position, final String expected)
	{
		assertEquals(expected, PhraseCharacters.wordAt(THREE_WORDS, position));
	}

	@ParameterizedTest(name = "\"{1}\" at {0}: {2}")
	@CsvSource({ "1, abandon, true", "2, ability, true", "3, zoo, true", "1, ability, false",
			"1, abando, false", "1, abandonn, false", "2, abil, false", "3, '', false",
			"4, zoo, false", "4, '', false" })
	@DisplayName("only the whole word at the position counts, and nothing typed is no word")
	void onlyTheWholeWordAtThePosition_counts(final int position, final String word,
		final boolean expected)
	{
		assertEquals(expected, PhraseCharacters.isWordAt(THREE_WORDS, position, word));
	}

	@Test
	@DisplayName("an overwritten phrase answers no question")
	void anOverwrittenPhrase_answersNoQuestion()
	{
		assertEquals("", PhraseCharacters.wordAt(new char[0], 1));
		assertEquals(false, PhraseCharacters.isWordAt(new char[0], 1, ""));
	}
}
