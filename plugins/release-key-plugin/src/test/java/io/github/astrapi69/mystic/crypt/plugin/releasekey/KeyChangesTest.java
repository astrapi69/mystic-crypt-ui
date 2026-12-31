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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;

/**
 * What is different about the keys of a GnuPG home once gpg took a file, and the words for it
 */
class KeyChangesTest
{

	private static final Instant CREATED = Instant.parse("2026-10-10T09:22:23Z");

	private static final Instant EXPIRY = Instant.parse("2028-10-09T09:22:23Z");

	private static final Instant LATER = Instant.parse("2030-10-08T09:22:23Z");

	private static final String PRIMARY = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String SUBKEY = "89ABCDEF0123456789ABCDEF0123456789ABCDEF";

	private static KeyState primaryKey(final SecretPart secret, final Instant revoked)
	{
		return new KeyState(PRIMARY, true, "ed25519", "SC", CREATED, null, secret, revoked, false);
	}

	private static KeyState subkey(final Instant expires, final SecretPart secret,
		final Instant revoked)
	{
		return new KeyState(SUBKEY, false, "ed25519", "S", CREATED, expires, secret, revoked,
			false);
	}

	/** The same key, once somebody else may have it */
	private static KeyState inOtherHands(final KeyState key)
	{
		return new KeyState(key.fingerprint(), key.primary(), key.algorithm(), key.usage(),
			key.created(), key.expires(), key.secret(), LATER, true);
	}

	private static List<KeyRingState> ringOf(final KeyState... keys)
	{
		return List.of(new KeyRingState(PRIMARY, "", List.of(keys), RevocationCertificate.ABSENT));
	}

	static Stream<Arguments> aSubkeyBeforeAndAfterwards()
	{
		KeyState here = subkey(EXPIRY, SecretPart.HERE, null);
		KeyState offline = subkey(EXPIRY, SecretPart.OFFLINE, null);
		KeyState revoked = subkey(EXPIRY, SecretPart.HERE, LATER);
		return Stream.of(Arguments.of("its public part arrives", null, offline, "new"),
			Arguments.of("it arrives with its secret part", null, here,
				"new, with its secret part"),
			Arguments.of("it arrives revoked", null, subkey(EXPIRY, SecretPart.OFFLINE, LATER),
				"new, revoked"),
			Arguments
				.of("its secret part joins the public one", offline, here, "with its secret part"),
			Arguments.of("it is revoked", here, revoked, "revoked"),
			Arguments.of("it arrives in other hands", null, inOtherHands(offline),
				"new, revoked, nothing it signed counts any more"),
			Arguments.of("somebody else may have it", here, inOtherHands(here),
				"revoked, nothing it signed counts any more"),
			Arguments.of("somebody else may have it after all", revoked, inOtherHands(here),
				"nothing it signed counts any more"),
			Arguments.of("it was in other hands before", inOtherHands(here), inOtherHands(here),
				"there already"),
			Arguments.of("an older copy arrives", inOtherHands(here), revoked, "there already"),
			Arguments.of("it expires later", here, subkey(LATER, SecretPart.HERE, null),
				"expires on 2030-10-08"),
			Arguments.of("it does not expire any more", here, subkey(null, SecretPart.HERE, null),
				"does not expire any more"),
			Arguments.of("everything at once", offline, subkey(LATER, SecretPart.HERE, LATER),
				"with its secret part, expires on 2030-10-08, revoked"),
			Arguments.of("it is as it was", here, here, "there already"),
			Arguments.of("it was revoked before", revoked, revoked, "there already"),
			Arguments.of("the file has only its public part", here, offline, "there already"));
	}

	@ParameterizedTest(name = "{0}: {3}")
	@MethodSource("aSubkeyBeforeAndAfterwards")
	@DisplayName("a subkey is named with what is different about it")
	void lineOf_saysWhatIsDifferent(final String description, final KeyState before,
		final KeyState after, final String expected)
	{
		KeyState primary = primaryKey(SecretPart.OFFLINE, null);

		List<KeyChange> changes = KeyChanges.between(
			before == null ? ringOf(primary) : ringOf(primary, before), ringOf(primary, after));

		assertEquals(
			List.of("primary key " + KeyRows.grouped(PRIMARY) + " [SC]: there already",
				"subkey " + KeyRows.grouped(SUBKEY) + " [S]: " + expected),
			changes.stream().map(KeyChanges::lineOf).toList());
		assertEquals(!"there already".equals(expected), changes.getLast().changed());
	}

	@Test
	@DisplayName("a home that is empty knows no key before, and one of another certificate is not "
		+ "looked for in the file")
	void between_comparesTheKeysThatAreThereAfterwards()
	{
		List<KeyRingState> file = ringOf(primaryKey(SecretPart.HERE, null));

		assertTrue(KeyChanges.between(List.of(), file).getFirst().added());
		assertEquals(List.of(),
			KeyChanges.between(ringOf(subkey(EXPIRY, SecretPart.HERE, null)), List.of()));
	}

	@Test
	@DisplayName("the secret part of a primary key that arrives and the revocation of one are told "
		+ "apart from those of a subkey, and from what was there before")
	void aPrimaryKey_isWarnedAbout()
	{
		KeyChange arrives = changeOf(null, primaryKey(SecretPart.HERE, null));
		KeyChange ends = changeOf(primaryKey(SecretPart.HERE, null),
			primaryKey(SecretPart.HERE, LATER));
		KeyChange subkeyArrivesRevoked = changeOf(null, subkey(EXPIRY, SecretPart.HERE, LATER));
		KeyChange nothing = changeOf(primaryKey(SecretPart.HERE, LATER),
			primaryKey(SecretPart.HERE, LATER));
		KeyChange reachesFurther = changeOf(primaryKey(SecretPart.HERE, LATER),
			inOtherHands(primaryKey(SecretPart.HERE, LATER)));

		assertTrue(arrives.bringsAPrimaryKey());
		assertFalse(arrives.endsAPrimaryKey());
		assertTrue(ends.endsAPrimaryKey());
		assertFalse(ends.bringsAPrimaryKey());
		assertFalse(
			subkeyArrivesRevoked.bringsAPrimaryKey() || subkeyArrivesRevoked.endsAPrimaryKey());
		assertFalse(nothing.bringsAPrimaryKey() || nothing.endsAPrimaryKey());
		assertTrue(reachesFurther.endsAPrimaryKey());
	}

	private static KeyChange changeOf(final KeyState before, final KeyState after)
	{
		return KeyChanges.between(before == null ? List.of() : ringOf(before), ringOf(after))
			.getFirst();
	}
}
