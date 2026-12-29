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

import java.nio.CharBuffer;
import java.util.List;
import java.util.function.Function;

import io.github.astrapi69.mystic.crypt.secret.SecretCopies;

/**
 * A wallet's phrase as characters, which can be overwritten, where one String of all 24 words
 * cannot (lethenon#311). The words are separated by single spaces, as lethenon hands them out. A
 * single word is a String wherever a text field or a label holds it; the decision record
 * (docs/decisions/lethenon-wallet-in-vault-2026-10-30.md) names that limit
 */
final class PhraseCharacters
{

	private PhraseCharacters()
	{
	}

	/**
	 * Hands the phrase of the given words to {@code use} and overwrites it when that returns or
	 * throws
	 *
	 * @param <T>
	 *            what is made from the phrase
	 * @param words
	 *            the words, in order
	 * @param use
	 *            given the phrase, which it must not keep
	 * @return what {@code use} returned
	 */
	static <T> T with(final List<String> words, final Function<char[], T> use)
	{
		try (SecretCopies copies = SecretCopies.open())
		{
			return use.apply(copies.hold(joined(words)));
		}
	}

	/**
	 * One word of a phrase, for the label that shows it
	 *
	 * @param phrase
	 *            the phrase
	 * @param position
	 *            the position, counted from 1
	 * @return the word, empty when the phrase has none at this position
	 */
	static String wordAt(final char[] phrase, final int position)
	{
		return viewOf(phrase, position).toString();
	}

	/**
	 * Whether a word stands at a position of a phrase, compared without a String of the phrase's
	 * own word
	 *
	 * @param phrase
	 *            the phrase
	 * @param position
	 *            the position, counted from 1
	 * @param word
	 *            the word to look for
	 * @return true if it stands there; an empty word stands nowhere, not even where the phrase has
	 *         no word
	 */
	static boolean isWordAt(final char[] phrase, final int position, final String word)
	{
		return !word.isEmpty() && word.contentEquals(viewOf(phrase, position));
	}

	/** The characters of one word, a view on the phrase and no copy of it */
	private static CharBuffer viewOf(final char[] phrase, final int position)
	{
		int start = 0;
		for (int before = 1; before < position; before++)
		{
			start = Math.min(endOf(phrase, start) + 1, phrase.length);
		}
		return CharBuffer.wrap(phrase, start, endOf(phrase, start) - start);
	}

	private static int endOf(final char[] phrase, final int start)
	{
		int end = start;
		while (end < phrase.length && phrase[end] != ' ')
		{
			end++;
		}
		return end;
	}

	private static char[] joined(final List<String> words)
	{
		int separators = Math.max(0, words.size() - 1);
		char[] phrase = new char[words.stream().mapToInt(String::length).sum() + separators];
		int at = 0;
		for (String word : words)
		{
			if (at > 0)
			{
				phrase[at++] = ' ';
			}
			word.getChars(0, word.length(), phrase, at);
			at += word.length();
		}
		return phrase;
	}
}
