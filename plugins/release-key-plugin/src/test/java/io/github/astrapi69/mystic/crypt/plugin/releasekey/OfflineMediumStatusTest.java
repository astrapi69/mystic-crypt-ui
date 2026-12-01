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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.gnupg.MediumKey;
import io.github.astrapi69.mystic.crypt.gnupg.MediumSecret;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;

/**
 * {@link OfflineMediumStatus} reads the folder of an offline medium for the view. The medium here
 * was written by gpg itself, with the commands of the release-key steps.
 */
class OfflineMediumStatusTest
{

	@TempDir
	static Path directory;

	private static String release;

	private static Path medium;

	@BeforeAll
	static void writeTheMediumWithGpg() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			release = home.generate("Release Test <release@example.org>", "ed25519", "cert", "2y");
			home.addSubkey(release, "ed25519", "sign", "1y");
			medium = home.writeMedium(release, directory.resolve("medium"));
		}
	}

	@Test
	@DisplayName("a medium with every copy: one key with its primary secret part, and the line says so")
	void read_givesTheKeyOfAFullMedium()
	{
		MediumReport report = OfflineMediumStatus.read(medium.toString());

		assertFalse(report.failed(), report.message());
		assertEquals("1 key(s) in " + medium + ", owner trust present", report.message());
		assertEquals(1, report.keys().size());
		MediumKey key = report.keys().get(0);
		assertEquals(release.substring(release.length() - 16), key.keyId());
		assertEquals(release, key.fingerprint());
		assertEquals(MediumSecret.PRIMARY, key.secret());
		assertTrue(key.publicCopy(), "the public copy is on the medium");
		assertEquals(RevocationCertificate.VALID, key.revocationCertificate());
		assertNotNull(key.expires(), "the key was made to expire in two years");
	}

	@Test
	@DisplayName("spaces around the typed folder are not part of its name")
	void read_trimsTheTypedFolder()
	{
		MediumReport report = OfflineMediumStatus.read("  " + medium + " ");

		assertFalse(report.failed(), report.message());
		assertEquals(1, report.keys().size());
	}

	@Test
	@DisplayName("a folder without copies is read: no key, and the owner trust is missing")
	void read_ofAnEmptyFolder_saysNoKey() throws IOException
	{
		Path empty = Files.createDirectories(directory.resolve("empty"));

		MediumReport report = OfflineMediumStatus.read(empty.toString());

		assertFalse(report.failed(), report.message());
		assertEquals("0 key(s) in " + empty + ", owner trust missing", report.message());
		assertTrue(report.keys().isEmpty());
	}

	@Test
	@DisplayName("a folder that is not there fails, and the line names it once with the reason")
	void read_ofAMissingFolder_fails()
	{
		Path missing = directory.resolve("not-mounted");

		MediumReport report = OfflineMediumStatus.read(missing.toString());

		assertTrue(report.failed());
		assertTrue(report.keys().isEmpty());
		assertEquals("Could not read the offline medium " + missing + ": no folder there",
			report.message());
	}

	@Test
	@DisplayName("a name no path can have fails with the reason, instead of throwing out of the view")
	void read_ofANameThatIsNoPath_fails()
	{
		MediumReport report = OfflineMediumStatus.read("medium\0folder");

		assertTrue(report.failed());
		assertTrue(report.keys().isEmpty());
		assertTrue(report.message().startsWith("Could not read the offline medium "),
			report.message());
	}

	@ParameterizedTest(name = "typed: [{0}]")
	@NullSource
	@ValueSource(strings = { "", "   ", "\t" })
	@DisplayName("no folder named: nothing is read, and the line asks for one")
	void read_withoutAFolder_readsNothing(final String typed)
	{
		MediumReport report = OfflineMediumStatus.read(typed);

		assertFalse(report.failed(), "nothing was tried, so nothing failed");
		assertTrue(report.keys().isEmpty());
		assertEquals("No medium read yet: name the folder of a mounted offline medium",
			report.message());
	}
}
