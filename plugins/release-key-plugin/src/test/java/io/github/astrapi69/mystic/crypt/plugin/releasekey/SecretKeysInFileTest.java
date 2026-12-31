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
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * What a file with secret keys holds, read without a passphrase from files gpg wrote
 */
class SecretKeysInFileTest
{

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static ListedKey subkey;

	/** Written while the home had the secret part of the primary key */
	private static Path withThePrimaryKey;

	/** Written once the primary key was offline */
	private static Path withoutThePrimaryKey;

	private static Path publicKey;

	@TempDir
	Path directory;

	@BeforeAll
	static void writeTheFilesWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(release, "ed25519", "sign", "1y");
		subkey = home.listKeys().stream().filter(key -> !key.primary()).findFirst().orElseThrow();
		String keyId = release.substring(release.length() - 16);
		Path medium = home.writeMedium(release, homes.resolve("medium"));
		withThePrimaryKey = medium.resolve(keyId + "-secret.asc");
		publicKey = medium.resolve(keyId + "-public.asc");
		home.takePrimaryOffline(release);
		withoutThePrimaryKey = home.writeMedium(release, homes.resolve("second"))
			.resolve(keyId + "-secret.asc");
	}

	/** A home that is not there, as on a computer without gpg */
	private static Path noHome()
	{
		return homes.resolve("no-home");
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@Test
	@DisplayName("the primary key comes before its subkey, each with what it is for, when it "
		+ "expires and its secret part")
	void aWholeKey_isListedWithItsSubkey()
	{
		SecretKeysInFile read = SecretKeysInFile.in(withThePrimaryKey.toString(), noHome());

		assertEquals(
			List.of(new SecretKeyInFile(release, release, "SC", null, true),
				new SecretKeyInFile(subkey.fingerprint(), release, "S", subkey.expires(), true)),
			read.keys());
		assertEquals("2 key(s) in the file, 2 with the secret part", read.message());
		assertTrue(read.keys().getFirst().primary());
		assertFalse(read.keys().getLast().primary());
	}

	@Test
	@DisplayName("a primary key that is offline is listed as a stub")
	void aStub_isListedWithoutItsSecretPart()
	{
		SecretKeysInFile read = SecretKeysInFile.in(" " + withoutThePrimaryKey + " ", noHome());

		assertEquals(List.of(release, subkey.fingerprint()),
			read.keys().stream().map(SecretKeyInFile::fingerprint).toList());
		assertEquals(List.of(false, true),
			read.keys().stream().map(SecretKeyInFile::secretHere).toList());
		assertEquals("2 key(s) in the file, 1 with the secret part", read.message());
	}

	@Test
	@DisplayName("a subkey that has expired or is revoked is listed, and it is for nothing any more")
	void aSubkeyThatNoLongerCounts_isForNothing() throws Exception
	{
		try (ThrowawayGnuPgHome used = ThrowawayGnuPgHome.create(directory.resolve("used")))
		{
			String key = used.generate("Used Test <used@example.org>", "ed25519", "sign,cert", "0");
			used.addSubkey(key, "ed25519", "sign", "1y");
			used.revokeSubkey(key, used.listKeys().getLast().fingerprint());
			used.addSubkey(key, "ed25519", "sign", "seconds=1");
			used.addSubkey(key, "ed25519", "sign", "1y");
			Thread.sleep(2000);

			List<SecretKeyInFile> read = SecretKeysInFile
				.in(used.writeMedium(key, directory.resolve("used-medium"))
					.resolve(key.substring(key.length() - 16) + "-secret.asc").toString(), noHome())
				.keys();

			assertEquals(List.of("SC", "", "", "S"),
				read.stream().map(SecretKeyInFile::usage).toList(),
				"the primary key, the revoked subkey, the expired one and the one in use");
			assertTrue(read.stream().allMatch(SecretKeyInFile::secretHere));
			assertEquals(Set.of(read.getLast().fingerprint()),
				KeyCopying.proposedKeys(CopyPurpose.BUILD_SERVER, read));
		}
	}

	@Test
	@DisplayName("a later expiry and a revocation the GnuPG home learned of since the file was written "
		+ "count, and so does the expired subkey that was given a new day")
	void whatTheHomeLearnedSince_counts() throws Exception
	{
		try (ThrowawayGnuPgHome used = ThrowawayGnuPgHome.create(directory.resolve("used")))
		{
			String key = used.generate("Used Test <used@example.org>", "ed25519", "sign,cert", "0");
			used.addSubkey(key, "ed25519", "sign", "1y");
			used.addSubkey(key, "ed25519", "sign", "seconds=1");
			List<String> subkeys = used.listKeys().stream().filter(listed -> !listed.primary())
				.map(ListedKey::fingerprint).toList();
			String file = secretKeyFileOf(used, key);
			used.setExpiryOfSubkey(key, subkeys.getLast(), "3y");
			used.revokeSubkey(key, subkeys.getFirst());
			Thread.sleep(2000);

			SecretKeysInFile alone = SecretKeysInFile.in(file, noHome());
			SecretKeysInFile withTheHome = SecretKeysInFile.in(file, used.directory());

			assertEquals(List.of("SC", "S", ""), usagesOf(alone));
			assertEquals(List.of("SC", "", "S"), usagesOf(withTheHome));
			assertEquals(expiryOf(used, subkeys.getLast()), withTheHome.keys().getLast().expires());
			assertEquals(Set.of(subkeys.getLast()),
				KeyCopying.proposedKeys(CopyPurpose.BUILD_SERVER, withTheHome.keys()));
			assertEquals(Map.of(), alone.publicKeys());
			assertEquals(Set.of(key), withTheHome.publicKeys().keySet());
			assertEquals("3 key(s) in the file, 3 with the secret part. Use and expiry are as "
				+ used.directory() + " has them now", withTheHome.message());
		}
	}

	private String secretKeyFileOf(final ThrowawayGnuPgHome used, final String key)
		throws IOException
	{
		return used.writeMedium(key, directory.resolve("used-medium"))
			.resolve(key.substring(key.length() - 16) + "-secret.asc").toString();
	}

	private static List<String> usagesOf(final SecretKeysInFile read)
	{
		return read.keys().stream().map(SecretKeyInFile::usage).toList();
	}

	private static Instant expiryOf(final ThrowawayGnuPgHome used, final String fingerprint)
		throws IOException
	{
		return used.listKeys().stream().filter(key -> key.fingerprint().equals(fingerprint))
			.findFirst().orElseThrow().expires();
	}

	@Test
	@DisplayName("a subkey the GnuPG home does not know yet is listed as the file says it, and one of "
		+ "another key is no reason to say anything of the home")
	void aSubkeyTheHomeLacks_isListedAsTheFileSaysIt() throws IOException
	{
		try (ThrowawayGnuPgHome used = ThrowawayGnuPgHome.create(directory.resolve("used"));
			ThrowawayGnuPgHome another = ThrowawayGnuPgHome.create(directory.resolve("another")))
		{
			String key = used.generate("Used Test <used@example.org>", "ed25519", "sign,cert", "0");
			another.importKeys(used.exportPublicKey(key));
			used.addSubkey(key, "ed25519", "sign", "1y");
			String file = secretKeyFileOf(used, key);

			SecretKeysInFile read = SecretKeysInFile.in(file, another.directory());

			assertEquals(SecretKeysInFile.in(file, noHome()).keys(), read.keys());
			assertEquals(List.of("SC", "S"), usagesOf(read));
			assertEquals(2, read.publicKeys().get(key).getKeys().size(), "both keys are in it");
			assertEquals("2 key(s) in the file, 2 with the secret part",
				SecretKeysInFile.in(withThePrimaryKey.toString(), another.directory()).message());
		}
	}

	@Test
	@DisplayName("a GnuPG home that cannot be read is said, and the keys are listed as the file says "
		+ "them")
	void anUnreadableHome_isSaid() throws IOException
	{
		Path damaged = Files.createDirectory(directory.resolve("damaged"));
		Files.writeString(damaged.resolve("pubring.kbx"), "no key box");

		SecretKeysInFile read = SecretKeysInFile.in(withThePrimaryKey.toString(), damaged);

		assertEquals(SecretKeysInFile.in(withThePrimaryKey.toString(), noHome()).keys(),
			read.keys());
		assertTrue(read.message().startsWith(
			"2 key(s) in the file, 2 with the secret part. Could not read the GnuPG home " + damaged
				+ ": "),
			read.message());
		assertEquals(Map.of(), read.publicKeys());
	}

	@Test
	@DisplayName("no file named is no failure")
	void blank_readsNothing()
	{
		SecretKeysInFile read = SecretKeysInFile.in(" ", noHome());

		assertEquals(List.of(), read.keys());
		assertEquals("No file read yet: name a file with secret keys", read.message());
	}

	@Test
	@DisplayName("a public key holds no secret one")
	void aPublicKey_isRefused()
	{
		assertUnreadable(publicKey, "it holds no OpenPGP secret key");
	}

	@Test
	@DisplayName("a folder is no file")
	void aFolder_isRefused()
	{
		assertUnreadable(directory, "it is no file");
	}

	@Test
	@DisplayName("a file above one megabyte is not read")
	void aLargeFile_isRefused() throws IOException
	{
		assertUnreadable(Files.write(directory.resolve("large.asc"), new byte[1024 * 1024 + 1]),
			"it is too large for a file of keys");
	}

	@Test
	@DisplayName("a file that is no key is said to be unreadable, whatever the parser makes of it")
	void somethingElse_isRefused() throws IOException
	{
		Path notes = Files.writeString(directory.resolve("notes.txt"), "no key\n");
		Path cutOff = Files.writeString(directory.resolve("cut.asc"),
			Files.readString(withThePrimaryKey).substring(0, 150));

		for (Path file : List.of(notes, cutOff))
		{
			SecretKeysInFile read = SecretKeysInFile.in(file.toString(), noHome());

			assertEquals(List.of(), read.keys());
			assertTrue(read.message().startsWith("Could not read " + file + ": "), read.message());
		}
	}

	private static void assertUnreadable(final Path file, final String reason)
	{
		SecretKeysInFile read = SecretKeysInFile.in(file.toString(), noHome());

		assertEquals(List.of(), read.keys());
		assertEquals("Could not read " + file + ": " + reason, read.message());
	}
}
