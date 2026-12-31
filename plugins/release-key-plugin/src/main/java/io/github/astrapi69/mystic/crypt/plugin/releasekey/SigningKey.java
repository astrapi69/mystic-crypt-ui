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

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * A key of a GnuPG home that can be chosen for signing, a primary key or a subkey
 *
 * @param fingerprint
 *            the full fingerprint, upper case hex without spaces
 * @param primary
 *            whether it is the primary key of its certificate
 * @param algorithm
 *            the algorithm in the words gpg uses
 * @param expires
 *            when it expires, null when it does not
 * @param userId
 *            the first user ID of its certificate, empty when it has none
 * @param revoked
 *            since when it is revoked, null when it is not
 */
public record SigningKey(String fingerprint, boolean primary, String algorithm, Instant expires,
	String userId, Instant revoked) {

	/**
	 * A key that is not revoked
	 *
	 * @param fingerprint
	 *            the full fingerprint, upper case hex without spaces
	 * @param primary
	 *            whether it is the primary key of its certificate
	 * @param algorithm
	 *            the algorithm in the words gpg uses
	 * @param expires
	 *            when it expires, null when it does not
	 * @param userId
	 *            the first user ID of its certificate, empty when it has none
	 */
	SigningKey(final String fingerprint, final boolean primary, final String algorithm,
		final Instant expires, final String userId)
	{
		this(fingerprint, primary, algorithm, expires, userId, null);
	}

	/**
	 * The key of a certificate as one to choose
	 *
	 * @param ring
	 *            the certificate
	 * @param key
	 *            its key
	 * @return the key to choose
	 */
	static SigningKey of(final KeyRingState ring, final KeyState key)
	{
		return new SigningKey(key.fingerprint(), key.primary(), key.algorithm(), key.expires(),
			ring.userId(), key.revoked());
	}

	/**
	 * The line the key is chosen by: its fingerprint in groups, what it is, when it expires or
	 * since when it is revoked, and whose it says it is. It starts with the fingerprint, so a user
	 * ID that begins like HTML is shown as it is written
	 *
	 * @param today
	 *            the day a key counts as expired after, in UTC
	 * @return the line
	 */
	String label(final LocalDate today)
	{
		String kind = primary
			? ReleaseKeyMessages.getString("releasekey.sign.key.primary", "primary key")
			: ReleaseKeyMessages.getString("releasekey.sign.key.subkey", "subkey");
		String line = KeyRows.grouped(fingerprint) + ", " + algorithm + " " + kind + ", "
			+ expiry(today);
		return userId.isEmpty() ? line : line + ", " + PrintableText.neutralize(userId);
	}

	/**
	 * What the line in the list begins with, see {@link #label(LocalDate)}. The list compares it
	 * with a character typed in it, so the character chooses the key that begins with it
	 *
	 * @return the fingerprint in groups
	 */
	@Override
	public String toString()
	{
		return KeyRows.grouped(fingerprint);
	}

	private String expiry(final LocalDate today)
	{
		if (revoked != null)
		{
			return String.format(
				ReleaseKeyMessages.getString("releasekey.sign.key.revoked", "revoked %s"),
				KeyRows.dayOf(revoked));
		}
		if (expires == null)
		{
			return ReleaseKeyMessages.getString("releasekey.sign.key.never.expires",
				"never expires");
		}
		LocalDate day = LocalDate.ofInstant(expires, ZoneOffset.UTC);
		return String.format(day.isBefore(today)
			? ReleaseKeyMessages.getString("releasekey.sign.key.expired", "expired %s")
			: ReleaseKeyMessages.getString("releasekey.sign.key.expires", "expires %s"), day);
	}
}
