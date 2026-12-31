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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * Which subkeys of a release key are offered a later expiry, read from a home gpg wrote
 */
class ExtendableSubkeysTest
{

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static String signing;

	private static String encrypting;

	private static String expired;

	private static String withoutASubkey;

	@TempDir
	Path directory;

	@BeforeAll
	static void writeTheHomeWithGpg() throws Exception
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		signing = addSubkey("ed25519", "sign", "1y");
		String revoked = addSubkey("ed25519", "sign", "1y");
		home.revokeSubkey(release, revoked);
		addSubkey("ed25519", "sign", "0");
		encrypting = addSubkey("cv25519", "encr", "1y");
		expired = addSubkey("ed25519", "sign", "seconds=1");
		withoutASubkey = home.generate("Other Test <other@example.org>", "ed25519", "sign,cert",
			"1y");
		Thread.sleep(2000);
	}

	private static String addSubkey(final String algorithm, final String usage, final String expiry)
		throws IOException
	{
		home.addSubkey(release, algorithm, usage, expiry);
		return home.listKeys().stream().map(ListedKey::fingerprint).toList().getLast();
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	private static SigningKey primaryKey(final String fingerprint)
	{
		return new SigningKey(fingerprint, true, "ed25519", null, "");
	}

	@Test
	@DisplayName("the subkeys that expire are offered, an expired one and one that encrypts too, a "
		+ "revoked one and one that never expires are not")
	void of_offersWhatCanBeExtended()
	{
		ExtendableSubkeys subkeys = ExtendableSubkeys.of(home.directory(), primaryKey(release));

		assertEquals(List.of(signing, encrypting, expired),
			subkeys.keys().stream().map(SigningKey::fingerprint).toList());
		assertTrue(subkeys.keys().stream().noneMatch(SigningKey::primary));
		subkeys.keys().forEach(
			key -> assertNotNull(key.expires(), "the day it expires now is what is replaced"));
		assertEquals("3 subkey(s) that expire and are not revoked", subkeys.message());
	}

	@Test
	@DisplayName("the only subkey there is comes chosen, of several and of none nobody chooses for "
		+ "the user")
	void preferred_isTheOnlyOne()
	{
		SigningKey one = new SigningKey(signing, false, "ed25519", null, "");
		SigningKey other = new SigningKey(expired, false, "ed25519", null, "");

		assertSame(one, new ExtendableSubkeys(List.of(one), "").preferred());
		assertNull(new ExtendableSubkeys(List.of(one, other), "").preferred());
		assertNull(new ExtendableSubkeys(List.of(), "").preferred());
	}

	@Test
	@DisplayName("a key without a subkey says so, though its primary key expires")
	void of_saysThatThereIsNone()
	{
		assertEquals(
			new ExtendableSubkeys(List.of(),
				"The key has no subkey that expires and is not revoked"),
			ExtendableSubkeys.of(home.directory(), primaryKey(withoutASubkey)));
	}

	@Test
	@DisplayName("no release key has no subkeys, and nothing is said about it")
	void of_isEmptyWithoutAReleaseKey()
	{
		assertEquals(new ExtendableSubkeys(List.of(), ""),
			ExtendableSubkeys.of(home.directory(), null));
	}

	@Test
	@DisplayName("a key that is gone and a home that cannot be read say why there is none")
	void of_saysWhyNothingWasRead() throws IOException
	{
		Path empty = Files.createDirectory(directory.resolve("empty"));

		assertEquals(
			new ExtendableSubkeys(List.of(),
				"Could not read the GnuPG home " + empty + ": the key " + KeyRows.grouped(release)
					+ " is not in " + empty + " any more"),
			ExtendableSubkeys.of(empty, primaryKey(release)));

		Path missing = directory.resolve("missing");
		ExtendableSubkeys unreadable = ExtendableSubkeys.of(missing, primaryKey(release));
		assertEquals(List.of(), unreadable.keys());
		assertTrue(
			unreadable.message().startsWith("Could not read the GnuPG home " + missing + ": "),
			unreadable.message());
	}
}
