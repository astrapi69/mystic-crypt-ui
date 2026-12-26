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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * TC-0184: the signature check of the checksum plugin with nothing made for the test (#1257,
 * #1427). The installer of a published release as users download it, the signature published beside
 * it, the release key this application embeds and the fingerprint SECURITY.md publishes, checked in
 * the window the Plugins menu opens.
 * <p>
 * {@code signedRelease} in {@code gradle.properties} names the release,
 * {@code scripts/fetch-release-jar.sh --with-signature} fetches it. <b>Missing files fail in CI,
 * which fetches them before the suite, and skip locally</b>, the rule decided in #402 for the
 * release jars of the compatibility tests.
 */
class PublishedReleaseSignatureUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The subkey the installers are signed with, as release-workflow.md and gpg name it */
	private static final String RELEASE_SIGNING_SUBKEY = "6D67 F844 2A6F CC96 BD7C 1B5E 9FCF 7C97 10E2 BD8D";

	@Test
	@DisplayName("the installer of a published release checks out against the release key and the fingerprint of "
		+ "SECURITY.md, its signature is none for another file")
	void aPublishedInstallerChecksOutAgainstTheReleaseKey() throws Exception
	{
		File installer = requirePublishedInstaller();
		String fingerprint = publishedFingerprint();
		installPluginRequiringItBuilt(CHECKSUM_ZIP);
		File databaseFile = new File(tempHome, "published-signature.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		SignatureCheckSteps check = SignatureCheckSteps.open(robot, application,
			application.showMainFrame());
		File releaseKey = new File("src/main/resources/plugin-trust/release-key.asc");

		check.choose(installer, releaseKey, fingerprint);

		assertEquals("the signature is valid and made by the key with the expected fingerprint",
			check.verify(), installer.getName());
		assertEquals(installer.getAbsolutePath() + ".asc", check.signatureFile(),
			"the signature published beside the installer was taken and named");
		String signer = check.signer();
		assertTrue(signer.contains("Primary key: " + fingerprint), signer);
		assertTrue(signer.contains("Signing subkey: " + RELEASE_SIGNING_SUBKEY), signer);

		File anotherFile = new File(tempHome, "another-file.sha256");
		Files.writeString(anotherFile.toPath(), "not what the release key signed\n",
			StandardCharsets.UTF_8);
		check.choose(anotherFile, releaseKey, fingerprint);

		String refused = check.verify();
		assertTrue(refused.startsWith("the signature is NOT valid: "), refused);
	}

	/** The published installer with its signature beside it: failed in CI, skipped locally */
	private static File requirePublishedInstaller()
	{
		File installer = new File(System.getProperty("mystic.crypt.ui.signed.installer", ""));
		if (installer.isFile() && new File(installer.getPath() + ".asc").isFile())
		{
			return installer;
		}
		String reason = "the published installer " + installer + " and its .asc are not both "
			+ "there. 'make signed-release' downloads them (needs network)";
		if ("true".equals(System.getenv("GITHUB_ACTIONS")))
		{
			throw new AssertionError(reason + ". CI fetches them before the suite, so their "
				+ "absence here is a broken step, not a skip (#1427)");
		}
		Assumptions.abort("SKIPPED locally: " + reason + ". In CI this fails (#1427)");
		return installer;
	}

	/** The release key's fingerprint as SECURITY.md publishes it, in groups of four digits */
	private static String publishedFingerprint() throws IOException
	{
		Matcher published = Pattern
			.compile("\\| release key \\| `([0-9A-F]{4}(?: [0-9A-F]{4}){9})` \\|")
			.matcher(Files.readString(Path.of("SECURITY.md"), StandardCharsets.UTF_8));
		assertTrue(published.find(), "SECURITY.md publishes the release key's fingerprint");
		return published.group(1);
	}
}
