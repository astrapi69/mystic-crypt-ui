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

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import io.github.astrapi69.mystic.crypt.gnupg.KeyState;

/**
 * The sentence that says that the release key is about to expire (#642). A key is worth it from a
 * number of days before its last day to as many days after it: one that expired longer ago was
 * replaced or given up, and naming it again and again would hide the one that matters.
 */
final class ExpiryWarning
{

	private ExpiryWarning()
	{
	}

	/**
	 * What to say about a release key
	 *
	 * @param report
	 *            what the GnuPG home said about it
	 * @param days
	 *            how many days before and after its last day a key is named
	 * @param today
	 *            the day to count from
	 * @return the sentence, the reason when the key could not be read, empty when no key is about
	 *         to expire
	 */
	static Optional<String> of(final StatusReport report, final int days, final LocalDate today)
	{
		if (report.failed())
		{
			return Optional.of(report.message());
		}
		List<KeyState> expiring = report.certificates().stream()
			.flatMap(ring -> ring.keys().stream())
			.filter(key -> key.expires() != null
				&& Math.abs(ChronoUnit.DAYS.between(today, KeyRows.dayOf(key.expires()))) <= days)
			.toList();
		return switch (expiring.size())
		{
			case 0 -> Optional.empty();
			case 1 -> Optional.of(aboutTheOne(expiring.getFirst(), today));
			default -> Optional.of(aboutAll(expiring));
		};
	}

	private static String aboutTheOne(final KeyState key, final LocalDate today)
	{
		LocalDate lastDay = KeyRows.dayOf(key.expires());
		String sentence = lastDay.isBefore(today)
			? ReleaseKeyMessages.getString("releasekey.expiry.expired",
				"The release key: the %1$s %2$s expired on %3$s")
			: ReleaseKeyMessages.getString("releasekey.expiry.expires",
				"The release key: the %1$s %2$s expires on %3$s");
		return String.format(sentence,
			key.primary()
				? ReleaseKeyMessages.getString("releasekey.expiry.primary", "primary key")
				: ReleaseKeyMessages.getString("releasekey.expiry.subkey", "subkey"),
			KeyRows.grouped(key.fingerprint()), lastDay);
	}

	private static String aboutAll(final List<KeyState> expiring)
	{
		LocalDate first = expiring.stream().map(key -> KeyRows.dayOf(key.expires()))
			.min(LocalDate::compareTo).orElseThrow();
		return String.format(
			ReleaseKeyMessages.getString("releasekey.expiry.several",
				"The release key: %1$d of its keys expire soon or have expired, the first on %2$s"),
			expiring.size(), first);
	}
}
