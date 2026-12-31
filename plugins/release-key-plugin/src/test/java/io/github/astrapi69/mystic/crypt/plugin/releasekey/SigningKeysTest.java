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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;

/**
 * Which keys of a GnuPG home are offered for signing, and the line each is chosen by
 */
class SigningKeysTest
{

	private static final String FINGERPRINT = "6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D";

	private static final String GROUPED = KeyRows.grouped(FINGERPRINT);

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

	@TempDir
	Path directory;

	@Test
	@DisplayName("only the signing subkey is offered when the primary key is offline")
	void in_offersOnlyWhatCanSignHere() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			String release = home.generate("Release Test <release@example.org>", "ed25519",
				"sign,cert", "0");
			home.addSubkey(release, "cv25519", "encr", "0");
			home.addSubkey(release, "ed25519", "sign", "1y");
			home.takePrimaryOffline(release);

			SigningKeys signingKeys = SigningKeys.in(home.directory());

			String subkey = home.listKeys().stream()
				.filter(key -> !key.primary() && key.capabilities().equals("s")).findFirst()
				.orElseThrow().fingerprint();
			assertEquals(List.of(subkey),
				signingKeys.keys().stream().map(SigningKey::fingerprint).toList());
			assertEquals("Release Test <release@example.org>",
				signingKeys.keys().getFirst().userId());
			assertEquals("1 signing key(s) in " + home.directory(), signingKeys.message());
		}
	}

	@Test
	@DisplayName("a home whose only signing key is offline offers none and says so")
	void in_saysThatNoKeyCanSign() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			home.takePrimaryOffline(
				home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0"));

			SigningKeys signingKeys = SigningKeys.in(home.directory());

			assertEquals(List.of(), signingKeys.keys());
			assertEquals(
				"No key in " + home.directory()
					+ " is marked for signing and has its secret part there",
				signingKeys.message());
		}
	}

	@Test
	@DisplayName("a key on a smartcard is not offered, since it cannot sign here, and the line says "
		+ "so")
	void in_saysThatAKeyOnASmartcardIsNotOffered() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			home.takePrimaryOffline(
				home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0"));
			Files.writeString(home.directory().resolve("private-keys-v1.d").resolve("card.key"),
				"(20:shadowed-private-key(3:ecc))");

			SigningKeys signingKeys = SigningKeys.in(home.directory());

			assertEquals(List.of(), signingKeys.keys());
			assertEquals(
				"No key in " + home.directory()
					+ " is marked for signing and has its secret part there. Not offered: 1 whose "
					+ "secret part was not found there, for example because it is on a smartcard",
				signingKeys.message());
		}
	}

	@Test
	@DisplayName("a home that cannot be read offers none and says why")
	void in_saysWhyAHomeCannotBeRead()
	{
		Path missing = directory.resolve("no-such-home");

		SigningKeys signingKeys = SigningKeys.in(missing);

		assertEquals(List.of(), signingKeys.keys());
		assertTrue(
			signingKeys.message().startsWith("Could not read the GnuPG home " + missing + ": "),
			signingKeys.message());
	}

	@Test
	@DisplayName("a home whose key box is cut off offers none and says that it could not be read")
	void in_saysThatADamagedKeyBoxCannotBeRead() throws IOException
	{
		Files.write(directory.resolve("pubring.kbx"), new byte[] { 0, 0 });

		SigningKeys signingKeys = SigningKeys.in(directory);

		assertEquals(List.of(), signingKeys.keys());
		assertTrue(
			signingKeys.message().startsWith("Could not read the GnuPG home " + directory + ": "),
			signingKeys.message());
	}

	static Stream<Arguments> keysOfARing()
	{
		return Stream.of(Arguments.of("signs, secret here", "S", SecretPart.HERE, true),
			Arguments.of("signs and certifies, secret here", "SC", SecretPart.HERE, true),
			Arguments.of("signs, secret not found", "S", SecretPart.UNKNOWN, false),
			Arguments.of("signs, secret offline", "S", SecretPart.OFFLINE, false),
			Arguments.of("encrypts only", "E", SecretPart.HERE, false),
			Arguments.of("certifies only", "C", SecretPart.HERE, false),
			Arguments.of("no usage", "", SecretPart.HERE, false));
	}

	@ParameterizedTest(name = "{0}: offered {3}")
	@MethodSource("keysOfARing")
	void of_offersAKeyThatSignsWhenItsSecretIsHere(final String description, final String usage,
		final SecretPart secret, final boolean offered)
	{
		KeyState key = new KeyState(FINGERPRINT, false, "rsa4096", usage,
			Instant.parse("2026-10-10T09:22:23Z"), null, secret);

		List<SigningKey> keys = SigningKeys.of(List.of(new KeyRingState(FINGERPRINT, "Release Test",
			List.of(key), RevocationCertificate.VALID)));

		assertEquals(offered ? 1 : 0, keys.size());
	}

	static Stream<Arguments> labels()
	{
		String owner = "Release Test <release@example.org>";
		return Stream.of(
			Arguments.of("a subkey without expiry", false, null, owner,
				GROUPED + ", rsa4096 subkey, never expires, " + owner),
			Arguments.of("a primary key", true, null, owner,
				GROUPED + ", rsa4096 primary key, never expires, " + owner),
			Arguments.of("expires tomorrow", false, "2026-12-26T00:00:00Z", owner,
				GROUPED + ", rsa4096 subkey, expires 2026-12-26, " + owner),
			Arguments.of("expires today", false, "2026-12-25T23:59:59Z", owner,
				GROUPED + ", rsa4096 subkey, expires 2026-12-25, " + owner),
			Arguments.of("expired yesterday", false, "2026-12-24T23:59:59Z", owner,
				GROUPED + ", rsa4096 subkey, expired 2026-12-24, " + owner),
			Arguments.of("no user ID", false, null, "",
				GROUPED + ", rsa4096 subkey, never expires"),
			Arguments.of("a user ID that turns the reading direction", false, null, "a\u202Eb",
				GROUPED + ", rsa4096 subkey, never expires, a?b"),
			Arguments.of("a user ID written like HTML", false, null, "<html><b>x",
				GROUPED + ", rsa4096 subkey, never expires, <html><b>x"));
	}

	@Test
	void label_saysSinceWhenAKeyIsRevoked_inThePlaceOfItsExpiry()
	{
		SigningKey key = new SigningKey(FINGERPRINT, false, "rsa4096",
			Instant.parse("2028-12-31T00:00:00Z"), "", Instant.parse("2026-12-24T23:59:59Z"));

		assertEquals(GROUPED + ", rsa4096 subkey, revoked 2026-12-24", key.label(TODAY));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("labels")
	void label_startsWithTheFingerprint(final String description, final boolean primary,
		final String expires, final String userId, final String expected)
	{
		SigningKey key = new SigningKey(FINGERPRINT, primary, "rsa4096",
			expires == null ? null : Instant.parse(expires), userId);

		assertEquals(expected, key.label(TODAY));
	}
}
