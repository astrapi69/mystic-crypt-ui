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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * What is said of the release key before the first step, read from homes gpg wrote
 */
class ReleaseKeySituationTest
{

	private static final String USER_ID = "Release Test <release@example.org>";

	private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

	@TempDir
	Path directory;

	@Test
	@DisplayName("the key is named with every subkey that signs and the day it expires, a revoked one is not")
	void theReleaseKey_isNamedWithItsSubkeysThatSign() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			String release = home.generate(USER_ID, "ed25519", "sign,cert", "0");
			home.addSubkey(release, "ed25519", "sign", "1y");
			home.addSubkey(release, "cv25519", "encr", "1y");
			home.addSubkey(release, "ed25519", "sign", "2y");
			List<ListedKey> subkeys = home.listKeys().stream().filter(key -> !key.primary())
				.toList();
			home.revokeSubkey(release, subkeys.getFirst().fingerprint());

			assertEquals(
				List.of(
					KeyRows.grouped(release) + ", ed25519 primary key, never expires, " + USER_ID,
					"1 subkey(s) that sign and are not revoked",
					KeyRows.grouped(subkeys.getLast().fingerprint()) + ", ed25519 subkey, expires "
						+ LocalDate.ofInstant(subkeys.getLast().expires(), ZoneOffset.UTC) + ", "
						+ USER_ID),
				ReleaseKeySituation.of(home.directory(), "", TODAY).lines().toList());
		}
	}

	@Test
	@DisplayName("a release key without a subkey that signs says so")
	void aKeyWithoutASubkey_saysSo() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			String release = home.generate(USER_ID, "ed25519", "sign,cert", "0");

			assertEquals(
				List.of(
					KeyRows.grouped(release) + ", ed25519 primary key, never expires, " + USER_ID,
					"The key has no subkey that signs and is not revoked"),
				ReleaseKeySituation.of(home.directory(), release, TODAY).lines().toList());
		}
	}

	@Test
	@DisplayName("of several keys the settings have to name one, and a home without a key has none to name")
	void ofSeveralKeys_theSettingsHaveToNameOne() throws IOException
	{
		Path empty = Files.createDirectory(directory.resolve("empty"));
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			home.generate(USER_ID, "ed25519", "sign,cert", "0");
			String other = home.generate("Other Test <other@example.org>", "ed25519", "sign,cert",
				"0");

			assertEquals(
				List.of("2 primary key(s) in " + home.directory(),
					"Which one is your release key? Name it in the settings of this plugin."),
				ReleaseKeySituation.of(home.directory(), "", TODAY).lines().toList());
			assertTrue(ReleaseKeySituation.of(home.directory(), other, TODAY)
				.startsWith(KeyRows.grouped(other)));
		}
		assertEquals("No key is in " + empty, ReleaseKeySituation.of(empty, "", TODAY));
	}

	@Test
	@DisplayName("a home that cannot be read says why")
	void aHomeThatCannotBeRead_saysWhy()
	{
		Path missing = directory.resolve("no-such-home");

		String situation = ReleaseKeySituation.of(missing, "", TODAY);

		assertTrue(situation.startsWith("Could not read the GnuPG home " + missing + ": "),
			situation);
		assertEquals(1, situation.lines().count(), "no question about a key that was not read");
	}
}
