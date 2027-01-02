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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.gnupg.KeyDifference;
import io.github.astrapi69.mystic.crypt.gnupg.KeyDifferenceKind;
import io.github.astrapi69.mystic.crypt.gnupg.PublicKeyComparison;

/**
 * How a window says what a key server hands out
 */
class PublicKeyComparisonTextTest
{

	private static final String SERVER = "https://keys.example.org";

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String GROUPED = "0123 4567 89AB CDEF 0123 4567 89AB CDEF 0123 4567";

	private static final String USER_ID = "Release Test <release@example.org>";

	private static final Instant HERE = Instant.parse("2028-12-31T10:00:00Z");

	private static final Instant THERE = Instant.parse("2026-12-31T10:00:00Z");

	private static Stream<Arguments> differences()
	{
		return Stream.of(
			Arguments.of(KeyDifferenceKind.NOT_PUBLISHED, false, null, null,
				"it does not have the subkey " + GROUPED),
			Arguments.of(KeyDifferenceKind.ANOTHER_EXPIRY, true, HERE, THERE,
				"the primary key " + GROUPED + " expires there: 2026-12-31, here: 2028-12-31"),
			Arguments.of(KeyDifferenceKind.ANOTHER_EXPIRY, false, null, THERE,
				"the subkey " + GROUPED + " expires there: 2026-12-31, here: never"),
			Arguments.of(KeyDifferenceKind.REVOCATION_NOT_PUBLISHED, false, HERE, null,
				"it does not say that the subkey " + GROUPED + " is revoked since 2028-12-31"),
			Arguments.of(KeyDifferenceKind.REVOKED_ONLY_THERE, true, null, THERE,
				"it says that the primary key " + GROUPED
					+ " is revoked since 2026-12-31, and the key here does not"),
			Arguments.of(KeyDifferenceKind.WIDER_REVOCATION_NOT_PUBLISHED, false, HERE, THERE,
				"it says that the subkey " + GROUPED
					+ " is revoked since 2026-12-31, but not that nothing it signed counts any more"),
			Arguments.of(KeyDifferenceKind.WIDER_REVOCATION_ONLY_THERE, false, HERE, THERE,
				"it says that nothing the subkey " + GROUPED + " signed counts any more, and the "
					+ "key here only that it is revoked since 2028-12-31"),
			Arguments.of(KeyDifferenceKind.NOT_KNOWN_HERE, false, null, null,
				"it has the subkey " + GROUPED + ", and the key here does not"));
	}

	@ParameterizedTest(name = "{0}, primary {1}, here {2}, there {3}")
	@MethodSource("differences")
	@DisplayName("every difference has a line that names the key")
	void of_namesTheDifference(final KeyDifferenceKind kind, final boolean primary,
		final Instant here, final Instant there, final String expected)
	{
		PublicKeyComparison comparison = new PublicKeyComparison(FINGERPRINT,
			List.of(new KeyDifference(FINGERPRINT, primary, kind, here, there)), List.of(USER_ID),
			List.of());

		assertEquals(List.of(SERVER + " hands out something else than the key here:", expected),
			PublicKeyComparisonText.of(SERVER, comparison));
	}

	@Test
	@DisplayName("a copy that is the same is said to be, and a user ID it holds back is still named")
	void of_saysThatNothingDiffers()
	{
		assertEquals(List.of(SERVER + " hands out the key as it is here."),
			PublicKeyComparisonText.of(SERVER,
				new PublicKeyComparison(FINGERPRINT, List.of(), List.of(USER_ID), List.of())));
		assertEquals(
			List.of(SERVER + " hands out the key as it is here.",
				"it holds back the user ID Second <second@example.org>"),
			PublicKeyComparisonText.of(SERVER, new PublicKeyComparison(FINGERPRINT, List.of(),
				List.of(USER_ID), List.of("Second <second@example.org>"))));
	}

	@Test
	@DisplayName("a copy without any user ID is not the same, since gpg takes no such key")
	void of_saysThatEveryUserIdIsHeldBack()
	{
		assertEquals(
			List.of(SERVER + " hands out something else than the key here:",
				"it holds back the user ID " + USER_ID),
			PublicKeyComparisonText.of(SERVER,
				new PublicKeyComparison(FINGERPRINT, List.of(), List.of(), List.of(USER_ID))));
	}
}
