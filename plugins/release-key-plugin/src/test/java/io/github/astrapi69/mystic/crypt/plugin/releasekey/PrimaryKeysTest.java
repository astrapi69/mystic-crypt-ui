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
import static org.junit.jupiter.api.Assertions.assertNull;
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

/**
 * Which primary keys of a GnuPG home are offered, and the one the window starts with
 */
class PrimaryKeysTest
{

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static String other;

	@TempDir
	Path directory;

	@BeforeAll
	static void writeTheHomeWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		other = home.generate("Other Test <other@example.org>", "ed25519", "sign,cert", "0");
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(release, "ed25519", "sign", "1y");
		home.takePrimaryOffline(release);
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@Test
	@DisplayName("a primary key whose secret part is offline is offered, a subkey is not")
	void in_offersThePrimaryKeysAlone()
	{
		PrimaryKeys primaryKeys = PrimaryKeys.in(home.directory(), "");

		assertEquals(List.of(other, release).stream().sorted().toList(),
			primaryKeys.keys().stream().map(SigningKey::fingerprint).sorted().toList());
		assertTrue(primaryKeys.keys().stream().allMatch(SigningKey::primary));
		assertEquals("2 primary key(s) in " + home.directory(), primaryKeys.message());
		assertNull(primaryKeys.preferred(), "nobody but the user can say which one is meant");
	}

	@Test
	@DisplayName("the configured release key is the one to start with, by its fingerprint or its "
		+ "long key id")
	void in_prefersTheConfiguredReleaseKey()
	{
		assertEquals(release, PrimaryKeys.in(home.directory(), release).preferred().fingerprint());
		assertEquals(release,
			PrimaryKeys.in(home.directory(), release.substring(release.length() - 16)).preferred()
				.fingerprint());
	}

	@Test
	@DisplayName("a configured key that is not in the home chooses no other one")
	void in_choosesNoOtherKeyForAConfiguredOneThatIsMissing()
	{
		assertNull(PrimaryKeys.in(home.directory(), "0".repeat(40)).preferred());
	}

	@Test
	@DisplayName("the only key of a home is the one to start with when none is configured")
	void in_prefersTheOnlyKey() throws IOException
	{
		try (ThrowawayGnuPgHome single = ThrowawayGnuPgHome.create(directory.resolve("single")))
		{
			single.importKeys(home.exportPublicKey(release));

			PrimaryKeys primaryKeys = PrimaryKeys.in(single.directory(), "");

			assertEquals(release, primaryKeys.preferred().fingerprint());
			assertEquals("1 primary key(s) in " + single.directory(), primaryKeys.message());
			assertNull(PrimaryKeys.in(single.directory(), other).preferred(),
				"another key is configured, so the only one is not the one that is meant");
		}
	}

	@Test
	@DisplayName("a home without a key says so")
	void in_saysThatThereIsNoKey() throws IOException
	{
		Path empty = Files.createDirectory(directory.resolve("empty"));

		PrimaryKeys primaryKeys = PrimaryKeys.in(empty, "");

		assertEquals(List.of(), primaryKeys.keys());
		assertNull(primaryKeys.preferred());
		assertEquals("No key is in " + empty, primaryKeys.message());
	}

	@Test
	@DisplayName("a home that cannot be read offers none and says why")
	void in_saysWhyAHomeCannotBeRead()
	{
		Path missing = directory.resolve("no-such-home");

		PrimaryKeys primaryKeys = PrimaryKeys.in(missing, "");

		assertEquals(List.of(), primaryKeys.keys());
		assertTrue(
			primaryKeys.message().startsWith("Could not read the GnuPG home " + missing + ": "),
			primaryKeys.message());
	}

	@Test
	@DisplayName("a home whose key box is cut off offers none and says that it could not be read")
	void in_saysThatADamagedKeyBoxCannotBeRead() throws IOException
	{
		Files.write(directory.resolve("pubring.kbx"), new byte[] { 0, 0 });

		PrimaryKeys primaryKeys = PrimaryKeys.in(directory, "");

		assertEquals(List.of(), primaryKeys.keys());
		assertTrue(
			primaryKeys.message().startsWith("Could not read the GnuPG home " + directory + ": "),
			primaryKeys.message());
	}
}
