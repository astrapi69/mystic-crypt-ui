/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
import java.util.ArrayList;
import java.util.List;

import io.github.astrapi69.mystic.crypt.gnupg.MediumKey;
import io.github.astrapi69.mystic.crypt.gnupg.MediumSecret;

/**
 * The rows of the offline media table: one per key that has a copy on the medium, found by the long
 * key id its file names start with. Dates are days in UTC.
 */
final class MediumRows
{

	/** The table's column names, in the order every row fills them */
	static final List<String> COLUMNS = List.of(
		ReleaseKeyMessages.getString("releasekey.medium.column.key.id", "key id"),
		ReleaseKeyMessages.getString("releasekey.column.fingerprint", "fingerprint"),
		ReleaseKeyMessages.getString("releasekey.medium.column.secret", "secret copy"),
		ReleaseKeyMessages.getString("releasekey.medium.column.public", "public copy"),
		ReleaseKeyMessages.getString("releasekey.column.revocation", "revocation certificate"),
		ReleaseKeyMessages.getString("releasekey.column.expires", "expires"));

	private MediumRows()
	{
	}

	/**
	 * The rows for the given keys
	 *
	 * @param keys
	 *            the keys with a copy on the medium
	 * @param today
	 *            the day a key counts as expired after
	 * @return one row per key, each with one value per column
	 */
	static List<List<String>> of(final List<MediumKey> keys, final LocalDate today)
	{
		List<List<String>> rows = new ArrayList<>();
		for (MediumKey key : keys)
		{
			rows.add(rowOf(key, today));
		}
		return rows;
	}

	private static List<String> rowOf(final MediumKey key, final LocalDate today)
	{
		// the library names no fingerprint when neither the secret nor the public copy could be
		// read; the expiry was then not read either, and "never" would be a statement about it
		boolean nothingRead = key.fingerprint().isEmpty();
		return List.of(key.keyId(),
			nothingRead
				? ReleaseKeyMessages.getString("releasekey.medium.fingerprint.unreadable",
					"(unreadable)")
				: KeyRows.grouped(key.fingerprint()),
			secretOf(key.secret()),
			key.publicCopy()
				? ReleaseKeyMessages.getString("releasekey.medium.public.present", "present")
				: ReleaseKeyMessages.getString("releasekey.medium.public.missing", "missing"),
			KeyRows.revocationOf(key.revocationCertificate()),
			nothingRead
				? ReleaseKeyMessages.getString("releasekey.medium.expires.unknown", "unknown")
				: KeyRows.expiryOf(key.expires(), today));
	}

	private static String secretOf(final MediumSecret secret)
	{
		return switch (secret)
		{
			case PRIMARY -> ReleaseKeyMessages.getString("releasekey.medium.secret.primary",
				"primary key");
			case STUB -> ReleaseKeyMessages.getString("releasekey.medium.secret.stub", "stub only");
			case NONE -> ReleaseKeyMessages.getString("releasekey.medium.secret.none", "no copy");
			case UNREADABLE -> ReleaseKeyMessages.getString("releasekey.medium.secret.unreadable",
				"unreadable");
		};
	}
}
