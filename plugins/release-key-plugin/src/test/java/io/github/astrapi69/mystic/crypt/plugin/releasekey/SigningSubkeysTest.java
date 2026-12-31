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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.openpgp.signing.SubkeyRevocationReason;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * Which subkeys of a release key are offered to be revoked for which reason, and which of them can
 * sign, read from a home gpg wrote
 */
class SigningSubkeysTest
{

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	/** A subkey that signs, the one another one takes the place of */
	private static String replaced;

	/** One that was revoked because another one took its place */
	private static String revoked;

	/** One that was revoked because somebody else may have it */
	private static String inOtherHands;

	private static String expired;

	/** The subkey that takes the place of the other one */
	private static String current;

	private static String withoutASubkey;

	@TempDir
	Path directory;

	@BeforeAll
	static void writeTheHomeWithGpg() throws Exception
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		replaced = addSubkey("ed25519", "sign", "1y");
		revoked = addSubkey("ed25519", "sign", "1y");
		home.revokeSubkey(release, revoked);
		inOtherHands = addSubkey("ed25519", "sign", "1y");
		home.revokeSubkey(release, inOtherHands, SubkeyRevocationReason.COMPROMISED);
		addSubkey("cv25519", "encr", "1y");
		expired = addSubkey("ed25519", "sign", "seconds=1");
		current = addSubkey("ed25519", "sign", "1y");
		withoutASubkey = home.generate("Other Test <other@example.org>", "ed25519", "sign,cert",
			"0");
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
	@DisplayName("the subkeys that sign are offered, an expired one too, a revoked one and one that "
		+ "encrypts are not")
	void of_offersWhatCanBeRevoked()
	{
		SigningSubkeys subkeys = SigningSubkeys.of(home.directory(), primaryKey(release));

		assertEquals(List.of(replaced, expired, current),
			subkeys.keys().stream().map(SigningKey::fingerprint).toList());
		assertTrue(subkeys.keys().stream().noneMatch(SigningKey::primary));
		assertEquals("3 subkey(s) that sign and are not revoked", subkeys.message());
	}

	@Test
	@DisplayName("one that was only replaced is offered again once somebody else may have it, one that "
		+ "was in other hands already is not")
	void of_offersAReplacedSubkeyOnceMore()
	{
		SigningSubkeys subkeys = SigningSubkeys.of(home.directory(), primaryKey(release),
			RevocationReason.IN_OTHER_HANDS);

		assertEquals(List.of(replaced, revoked, expired, current),
			subkeys.keys().stream().map(SigningKey::fingerprint).toList());
		assertEquals(List.of(revoked), subkeys.keys().stream().filter(key -> key.revoked() != null)
			.map(SigningKey::fingerprint).toList());
		assertEquals(Set.of(replaced, current), subkeys.signing());
		assertEquals("4 subkey(s) that sign and whose signatures still count", subkeys.message());
	}

	@Test
	@DisplayName("neither an expired subkey nor a revoked one can sign, and the primary key does not "
		+ "count")
	void of_saysWhichCanSign()
	{
		SigningSubkeys subkeys = SigningSubkeys.of(home.directory(), primaryKey(release));

		assertEquals(Set.of(replaced, current), subkeys.signing());
	}

	@Test
	@DisplayName("revoking one of two subkeys that can sign leaves one, revoking the only one leaves "
		+ "none")
	void leavesNoneThatSigns_countsTheOthers()
	{
		SigningKey one = new SigningKey(replaced, false, "ed25519", null, "");
		SigningKey other = new SigningKey(current, false, "ed25519", null, "");

		assertFalse(new SigningSubkeys(List.of(one, other), Set.of(replaced, current), "")
			.leavesNoneThatSigns(one));
		assertFalse(
			new SigningSubkeys(List.of(one, other), Set.of(current), "").leavesNoneThatSigns(one));
		assertTrue(
			new SigningSubkeys(List.of(one, other), Set.of(replaced), "").leavesNoneThatSigns(one));
		assertTrue(new SigningSubkeys(List.of(one, other), Set.of(), "").leavesNoneThatSigns(one));
	}

	@Test
	@DisplayName("a key without a subkey that signs says so")
	void of_saysThatThereIsNone()
	{
		SigningSubkeys subkeys = SigningSubkeys.of(home.directory(), primaryKey(withoutASubkey));

		assertEquals(List.of(), subkeys.keys());
		assertEquals("The key has no subkey that signs and is not revoked", subkeys.message());
		assertEquals("The key has no subkey that signs and whose signatures still count",
			SigningSubkeys
				.of(home.directory(), primaryKey(withoutASubkey), RevocationReason.IN_OTHER_HANDS)
				.message());
	}

	@Test
	@DisplayName("no release key has no subkeys, and nothing is said about it")
	void of_isEmptyWithoutAReleaseKey()
	{
		assertEquals(new SigningSubkeys(List.of(), Set.of(), ""),
			SigningSubkeys.of(home.directory(), null));
	}

	@Test
	@DisplayName("a key that is gone and a home that cannot be read say why there is none")
	void of_saysWhyNothingWasRead() throws IOException
	{
		Path empty = Files.createDirectory(directory.resolve("empty"));

		SigningSubkeys gone = SigningSubkeys.of(empty, primaryKey(release));
		assertEquals(List.of(), gone.keys());
		assertEquals("Could not read the GnuPG home " + empty + ": the key "
			+ KeyRows.grouped(release) + " is not in " + empty + " any more", gone.message());

		Path missing = directory.resolve("missing");
		SigningSubkeys unreadable = SigningSubkeys.of(missing, primaryKey(release));
		assertEquals(List.of(), unreadable.keys());
		assertTrue(
			unreadable.message().startsWith("Could not read the GnuPG home " + missing + ": "),
			unreadable.message());
	}
}
