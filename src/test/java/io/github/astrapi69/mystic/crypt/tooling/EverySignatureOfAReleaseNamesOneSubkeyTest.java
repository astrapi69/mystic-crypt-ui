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
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The tag, the installer and the SBOM of a release are signed with one subkey of the release key,
 * and its fingerprint stands in several files: in {@code gradle.properties} for the tag, in the two
 * commands of release-workflow.md the maintainer signs the files with, in the two checks of a
 * signed installer, and in SECURITY.md for whoever checks a release. A new subkey changes them all,
 * or a release is signed with one key and checked against another.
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

	@Test
	@DisplayName("SECURITY.md publishes the subkey a release is signed with")
	void theSecurityPolicyPublishesTheSameSubkey() throws IOException
	{
		assertEquals(only("scripts/verify-installer.sh", "^release_subkey=\"([0-9A-F]{40})\"$", 1),
			only("SECURITY.md", "^\\| release signing subkey \\| `([0-9A-F ]{49})`", 1).replace(" ",
				""));
	}

	/**
	 * What a changed task would do wrong shows only on the day of a release: without the ! gpg
	 * signs with another subkey, with --force git moves a tag that is there, and with an ignored
	 * exit code a missing key looks like a signed tag. So the task is compared as a whole; what its
	 * command does with a key is measured by {@code scripts/release_signature_test.py}.
	 */
	@Test
	@DisplayName("the task signs with the fingerprint as it stands, moves no tag and fails when git does")
	void theTaskIsTheOneTheSignatureWasMeasuredWith() throws IOException
	{
		String task = Files.readString(Path.of("gradle/tagging.gradle"), StandardCharsets.UTF_8)
			.lines().filter(line -> !line.startsWith("//")).map(String::strip)
			.filter(line -> !line.isEmpty()).collect(Collectors.joining("\n"));

		assertEquals(
			"""
				def releaseKey = providers.gradleProperty('releaseKeyFingerprint')
				tasks.register('tagRelease', Exec) {
				description = "Tags the current head with the project's version, signed with the release key."
				commandLine 'git', '-c', 'gpg.format=openpgp', 'tag', '--sign', '--local-user', releaseKey.get(),
				"RELEASE-${project.version}", '-m', "New release in version ${project.version}"
				}""",
			task);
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
