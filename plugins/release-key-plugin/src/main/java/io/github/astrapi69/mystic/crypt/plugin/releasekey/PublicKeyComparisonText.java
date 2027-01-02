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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.gnupg.KeyDifference;
import io.github.astrapi69.mystic.crypt.gnupg.PublicKeyComparison;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * What a key server hands out, compared with the public key here, as a window says it
 */
final class PublicKeyComparisonText
{

	private PublicKeyComparisonText()
	{
	}

	/**
	 * The lines about one server
	 *
	 * @param server
	 *            the address of the server
	 * @param comparison
	 *            its copy compared with the public key here
	 * @return the verdict, then one line per difference
	 */
	static List<String> of(final String server, final PublicKeyComparison comparison)
	{
		String verdict = comparison.isUpToDate()
			? ReleaseKeyMessages.getString("releasekey.publish.compare.same",
				"%s hands out the key as it is here.")
			: ReleaseKeyMessages.getString("releasekey.publish.compare.differs",
				"%s hands out something else than the key here:");
		return Stream
			.of(Stream.of(verdict.formatted(server)),
				comparison.differences().stream().map(PublicKeyComparisonText::lineOf),
				comparison.userIdsNotPublished().stream().map(PublicKeyComparisonText::heldBack))
			.flatMap(lines -> lines).toList();
	}

	private static String heldBack(final String userId)
	{
		return String.format(ReleaseKeyMessages.getString("releasekey.publish.compare.user.id",
			"it holds back the user ID %s"), PrintableText.neutralize(userId));
	}

	private static String lineOf(final KeyDifference difference)
	{
		String key = String.format(difference.primary()
			? ReleaseKeyMessages.getString("releasekey.publish.compare.primary",
				"the primary key %s")
			: ReleaseKeyMessages.getString("releasekey.publish.compare.subkey", "the subkey %s"),
			KeyRows.grouped(difference.fingerprint()));
		return switch (difference.kind())
		{
			case NOT_PUBLISHED -> String.format(ReleaseKeyMessages
				.getString("releasekey.publish.compare.not.published", "it does not have %s"), key);
			case ANOTHER_EXPIRY -> String.format(
				ReleaseKeyMessages.getString("releasekey.publish.compare.expiry",
					"%s expires there: %s, here: %s"),
				key, dayOrNever(difference.there()), dayOrNever(difference.here()));
			case REVOCATION_NOT_PUBLISHED -> String.format(
				ReleaseKeyMessages.getString("releasekey.publish.compare.revoked.here",
					"it does not say that %s is revoked since %s"),
				key, dayOrNever(difference.here()));
			case REVOKED_ONLY_THERE -> String.format(
				ReleaseKeyMessages.getString("releasekey.publish.compare.revoked.there",
					"it says that %s is revoked since %s, and the key here does not"),
				key, dayOrNever(difference.there()));
			case WIDER_REVOCATION_NOT_PUBLISHED -> String.format(ReleaseKeyMessages.getString(
				"releasekey.publish.compare.wider.here",
				"it says that %s is revoked since %s, but not that nothing it signed counts any "
					+ "more"),
				key, dayOrNever(difference.there()));
			case WIDER_REVOCATION_ONLY_THERE -> String
				.format(ReleaseKeyMessages.getString("releasekey.publish.compare.wider.there",
					"it says that nothing %s signed counts any more, and the key here only that it "
						+ "is revoked since %s"),
					key, dayOrNever(difference.here()));
			case NOT_KNOWN_HERE -> String
				.format(ReleaseKeyMessages.getString("releasekey.publish.compare.not.here",
					"it has %s, and the key here does not"), key);
		};
	}

	private static String dayOrNever(final Instant time)
	{
		return time == null
			? ReleaseKeyMessages.getString("releasekey.expires.never", "never")
			: LocalDate.ofInstant(time, ZoneOffset.UTC).toString();
	}
}
