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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;

/**
 * Compares the keys of a GnuPG home before and after gpg took a file, and says it in words
 */
final class KeyChanges
{

	private KeyChanges()
	{
	}

	/**
	 * Compares every key that is there afterwards with what the home knew of it before
	 *
	 * @param before
	 *            the certificates before
	 * @param after
	 *            the certificates afterwards, or those of a file the home may take
	 * @return one entry for each key of them, a primary key before its subkeys
	 */
	static List<KeyChange> between(final List<KeyRingState> before, final List<KeyRingState> after)
	{
		Map<String, KeyState> known = before.stream().flatMap(ring -> ring.keys().stream()).collect(
			Collectors.toMap(KeyState::fingerprint, Function.identity(), (first, again) -> first));
		return after.stream().flatMap(ring -> ring.keys().stream())
			.map(key -> changeOf(known.get(key.fingerprint()), key)).toList();
	}

	private static KeyChange changeOf(final KeyState before, final KeyState after)
	{
		boolean secretHere = after.secret() == SecretPart.HERE;
		boolean revoked = after.revoked() != null;
		return before == null
			? new KeyChange(after, true, secretHere, revoked, after.revokedForEverythingSigned(),
				false)
			: new KeyChange(after, false, secretHere && before.secret() != SecretPart.HERE,
				revoked && before.revoked() == null,
				after.revokedForEverythingSigned() && !before.revokedForEverythingSigned(),
				!Objects.equals(before.expires(), after.expires()));
	}

	/**
	 * A key with what is different about it
	 *
	 * @param change
	 *            the key
	 * @return the line
	 */
	static String lineOf(final KeyChange change)
	{
		KeyState key = change.key();
		return String.format("%s %s [%s]: %s",
			key.primary()
				? ReleaseKeyMessages.getString("releasekey.import.key.primary", "primary key")
				: ReleaseKeyMessages.getString("releasekey.import.key.subkey", "subkey"),
			KeyRows.grouped(key.fingerprint()), key.usage(), remarkOn(change));
	}

	private static String remarkOn(final KeyChange change)
	{
		if (!change.changed())
		{
			return ReleaseKeyMessages.getString("releasekey.import.change.none", "there already");
		}
		return List
			.of(change.added()
				? ReleaseKeyMessages.getString("releasekey.import.change.added", "new")
				: "",
				change.secretAdded()
					? ReleaseKeyMessages.getString("releasekey.import.change.secret",
						"with its secret part")
					: "",
				change.expiryChanged() ? expiryOf(change.key()) : "",
				change.revokedNow()
					? ReleaseKeyMessages.getString("releasekey.import.change.revoked", "revoked")
					: "",
				change.nothingCountsNow()
					? ReleaseKeyMessages.getString("releasekey.import.change.nothing.counts",
						"nothing it signed counts any more")
					: "")
			.stream().filter(remark -> !remark.isEmpty()).collect(Collectors.joining(", "));
	}

	private static String expiryOf(final KeyState key)
	{
		return key.expires() == null
			? ReleaseKeyMessages.getString("releasekey.import.change.no.expiry",
				"does not expire any more")
			: String.format(
				ReleaseKeyMessages.getString("releasekey.import.change.expiry", "expires on %s"),
				KeyRows.dayOf(key.expires()));
	}
}
