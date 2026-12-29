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

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.astrapi69.lethenon.PublishedAddress;
import io.github.astrapi69.lethenon.SeedPhrase;
import io.github.astrapi69.lethenon.Wallet;

/**
 * Checks a backup: derives the wallet's address from the typed 24 words and compares it with the
 * address of the wallet in the vault. Writes no file.
 */
final class BackupCheck
{

	/** The number of words a wallet phrase has */
	static final int WORDS = 24;

	private BackupCheck()
	{
	}

	/**
	 * Runs the check
	 *
	 * @param typed
	 *            the words the user typed, in order
	 * @param entry
	 *            the wallet's entry
	 * @return whether the typed words give the wallet in the vault
	 * @throws IllegalArgumentException
	 *             when the list does not have 24 words, naming the count, or holds a word that is
	 *             not in the BIP-39 list, naming the word and its position: a typing error, not a
	 *             backup that does not match
	 */
	static boolean run(final List<String> typed, final WalletEntry entry)
	{
		List<String> words = wordsOf(typed);
		if (words.size() != WORDS)
		{
			throw new IllegalArgumentException(
				"a backup has " + WORDS + " words, and this list has " + words.size());
		}
		requireKnownWords(words);
		// compared by value: the address's own text form is documented (lethenon#37), its toString
		// is not
		return addressOf(words)
			.map(derived -> PublishedAddress.parse(entry.addressForCheck()).equals(derived))
			.orElse(false);
	}

	/**
	 * The address of the wallet that 24 known words give. The wallet and the characters it is made
	 * from are overwritten before this returns
	 *
	 * @param words
	 *            the words, each of them in the BIP-39 list
	 * @return the address, or empty when the words' own checksum refuses them: a word out of place,
	 *         which is a backup that does not match, not an error
	 */
	static Optional<PublishedAddress> addressOf(final List<String> words)
	{
		try (Wallet derived = PhraseCharacters.with(words, Wallet::fromPhrase))
		{
			return Optional.of(derived.address());
		}
		catch (final IllegalArgumentException failedChecksum)
		{
			return Optional.empty();
		}
	}

	/**
	 * Runs the check and, when it matches, records the day in {@code lethenon.backupVerified}; a
	 * check that does not match leaves the recorded day as it was
	 *
	 * @param typed
	 *            the words the user typed, in order
	 * @param entry
	 *            the wallet's entry, changed only by a successful check
	 * @param today
	 *            the day of the check
	 * @return whether the typed words give the wallet in the vault
	 */
	static boolean checkAndRecord(final List<String> typed, final WalletEntry entry,
		final LocalDate today)
	{
		boolean matches = run(typed, entry);
		if (matches)
		{
			entry.setProperty(BackupReminder.VERIFIED, today.toString().toCharArray(), false);
		}
		return matches;
	}

	/**
	 * The words as lethenon reads a phrase: lower case, split at any space, empty and missing
	 * fields dropped. Only these go to {@link SeedPhrase#isKnownWord}, which does not take null
	 */
	private static List<String> wordsOf(final List<String> typed)
	{
		return typed.stream().filter(Objects::nonNull).map(SeedPhrase::parse).flatMap(List::stream)
			.toList();
	}

	private static void requireKnownWords(final List<String> words)
	{
		firstUnknownWord(words).ifPresent(unknown -> {
			throw new IllegalArgumentException("word " + unknown.position() + ", '" + unknown.word()
				+ "', is not a word of the BIP-39 list; check it in your note");
		});
	}

	/**
	 * The first word that is not in the BIP-39 list, asked of lethenon's {@link SeedPhrase} and
	 * never read from the text of an exception (A59)
	 *
	 * @param words
	 *            the words as {@link SeedPhrase#parse} returns them
	 * @return the word and its position, counted from 1, or empty when every word is known
	 */
	static Optional<UnknownWord> firstUnknownWord(final List<String> words)
	{
		for (int position = 1; position <= words.size(); position++)
		{
			String word = words.get(position - 1);
			if (!SeedPhrase.isKnownWord(word))
			{
				return Optional.of(new UnknownWord(position, word));
			}
		}
		return Optional.empty();
	}

	/**
	 * A typed word that is not in the BIP-39 list
	 *
	 * @param position
	 *            its position in the phrase, counted from 1
	 * @param word
	 *            the word as typed, in lower case
	 */
	record UnknownWord(int position, String word) {
	}
}
