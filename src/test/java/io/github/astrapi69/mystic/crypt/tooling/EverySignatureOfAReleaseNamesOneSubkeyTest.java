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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The tag, the installer and the SBOM of a release are signed with one subkey of the release key,
 * and its fingerprint stands in several files: in {@code gradle.properties} for the tag, in the two
 * commands of release-workflow.md the maintainer signs the files with, and in the two checks of a
 * signed installer. A new subkey changes them all, or a release is signed with one key and checked
 * against another.
 */
class EverySignatureOfAReleaseNamesOneSubkeyTest
{

	@Test
	@DisplayName("the tag and both signing commands name the subkey the installer is checked against, with the ! that keeps gpg from choosing another one")
	void everySigningCommandNamesTheSubkeyTheInstallerIsCheckedAgainst() throws IOException
	{
		String signedWith = only("scripts/verify-installer.sh",
			"^release_subkey=\"([0-9A-F]{40})\"$", 1) + "!";

		assertEquals(signedWith, releaseKeyFingerprint());
		assertEquals(signedWith, only(".claude/rules/release-workflow.md",
			"gpg --armor --detach-sign --local-user '([^']+)'", 2));
	}

	@Test
	@DisplayName("the release smoke checks the installer against the same subkey as verify-installer")
	void theReleaseSmokeChecksAgainstTheSameSubkey() throws IOException
	{
		assertEquals(only("scripts/verify-installer.sh", "^release_subkey=\"([0-9A-F]{40})\"$", 1),
			only(".github/workflows/release-smoke.yml", "--subkey ([0-9A-F]{40})", 1));
	}

	private static String releaseKeyFingerprint() throws IOException
	{
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(Path.of("gradle.properties"),
			StandardCharsets.UTF_8))
		{
			properties.load(reader);
		}
		return properties.getProperty("releaseKeyFingerprint");
	}

	/** The one value the pattern finds in the file, as often as expected */
	private static String only(final String file, final String pattern, final int times)
		throws IOException
	{
		List<String> found = Pattern.compile(pattern, Pattern.MULTILINE)
			.matcher(Files.readString(Path.of(file), StandardCharsets.UTF_8)).results()
			.map(value -> value.group(1)).toList();
		assertEquals(times, found.size(), file + " names " + found);
		assertEquals(1, found.stream().distinct().count(), file + " names " + found);
		return found.get(0);
	}
}
