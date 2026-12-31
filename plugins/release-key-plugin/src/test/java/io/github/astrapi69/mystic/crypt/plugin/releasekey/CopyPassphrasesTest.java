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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * When the passphrases of a copy can be used. They are made up for each run
 */
class CopyPassphrasesTest
{

	private final char[] opening = madeUp();

	private final char[] ofTheCopy = madeUp();

	private static char[] madeUp()
	{
		return ("throwaway-" + UUID.randomUUID()).toCharArray();
	}

	private static Optional<String> refusal(final CopyPurpose purpose, final char[] opening,
		final char[] ofTheCopy, final char[] repeated)
	{
		return new CopyPassphrases(opening, ofTheCopy).refusalFor(purpose, repeated);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(CopyPurpose.class)
	@DisplayName("a passphrase of its own, typed the same way twice, can be used for every copy")
	void aPassphraseOfItsOwn_canBeUsed(final CopyPurpose purpose)
	{
		assertEquals(Optional.empty(), refusal(purpose, opening, ofTheCopy, ofTheCopy.clone()));
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(CopyPurpose.class)
	@DisplayName("no copy is written without a passphrase")
	void none_isRefused(final CopyPurpose purpose)
	{
		assertEquals(
			Optional.of("The copy needs a passphrase, no secret key is written without one."),
			refusal(purpose, opening, new char[0], new char[0]));
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(CopyPurpose.class)
	@DisplayName("a slip in one of the two entries is refused")
	void twoDifferentEntries_areRefused(final CopyPurpose purpose)
	{
		assertEquals(Optional.of("The two entries of the passphrase of the copy are not the same."),
			refusal(purpose, opening, ofTheCopy, madeUp()));
	}

	@Test
	@DisplayName("the passphrase of the key may protect a copy for the offline media and for this "
		+ "computer, never the one for a build server")
	void theSamePassphrase_isRefusedForABuildServer()
	{
		assertEquals(Optional.empty(),
			refusal(CopyPurpose.OFFLINE_MEDIA, opening, opening.clone(), opening.clone()));
		assertEquals(Optional.empty(),
			refusal(CopyPurpose.THIS_COMPUTER, opening, opening.clone(), opening.clone()));
		assertEquals(
			Optional.of("The copy of a build server needs a passphrase of its own, not the one of "
				+ "the key."),
			refusal(CopyPurpose.BUILD_SERVER, opening, opening.clone(), opening.clone()));
	}

	@Test
	@DisplayName("overwriting leaves zeros in both")
	void overwriting_leavesZeros()
	{
		new CopyPassphrases(opening, ofTheCopy).overwrite();

		assertArrayEquals(new char[opening.length], opening);
		assertArrayEquals(new char[ofTheCopy.length], ofTheCopy);
	}
}
