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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.gnupg.OfflineMedium;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.RevocationCertificateMaking.CertificateMaker;

/**
 * The window that makes a revocation certificate: what it starts with, what it asks and when, and
 * what it says. The last test makes one in the hardened process of the application, and gpg revokes
 * the key with it
 */
class RevocationCertificatePanelTest
{

	private static final long TIMEOUT_SECONDS = 120;

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static Path primaryKeyFile;

	@TempDir
	Path otherPlace;

	@TempDir
	File configurationDirectory;

	private Path certificateFile;

	/** What the window asked, in the order it asked */
	private final List<String> asked = new ArrayList<>();

	@BeforeAll
	static void writeTheHomeWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		Path medium = home.writeMedium(release, homes.resolve("medium"));
		primaryKeyFile = medium.resolve(release.substring(release.length() - 16) + "-secret.asc");
		home.takePrimaryOffline(release);
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@BeforeEach
	void configureTheHome() throws IOException
	{
		certificateFile = otherPlace.resolve("release-key-revoke.asc");
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(),
			Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home.directory().toString()));
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	/** For the cases in which no certificate may be made */
	private static CertificateMaker makingNothing()
	{
		return (request, passphrase) -> {
			throw new AssertionError("no certificate is made here");
		};
	}

	private RevocationCertificatePanel window(final CertificateMaker maker, final char[] passphrase)
		throws Exception
	{
		return EventThread.get(() -> new RevocationCertificatePanel(maker, (parent, request) -> {
			asked.add("passphrase of " + request.primaryKeyFingerprint());
			return Optional.ofNullable(passphrase);
		}));
	}

	private void fill(final RevocationCertificatePanel panel) throws Exception
	{
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		EventThread.type(panel, "txtCertificateFile", certificateFile.toString());
	}

	@Test
	@DisplayName("the window opens with the only key of the configured home, and proposes no file "
		+ "beside the primary key")
	void opening_proposesNoFileBesideThePrimaryKey() throws Exception
	{
		RevocationCertificatePanel panel = window(makingNothing(), null);

		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		assertEquals(release, panel.getModelObject().getPrimaryKey().fingerprint());
		assertEquals("", EventThread.textOf(panel, "txtCertificateFile"));
		assertEquals("", panel.getModelObject().getCertificateFile());
	}

	@Test
	@DisplayName("something that is missing is said before anybody is asked for a passphrase")
	void missingFile_asksForNoPassphrase() throws Exception
	{
		RevocationCertificatePanel panel = window(makingNothing(), home.passphrase());
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		EventThread.press(panel, "btnMakeCertificate");

		assertEquals("No revocation certificate was made",
			EventThread.textOf(panel, "lblCertificateResult"));
		assertEquals("choose the new file for the certificate",
			EventThread.textOf(panel, "txtCertificateDetails"));
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("a cancelled passphrase makes nothing")
	void cancelling_makesNothing() throws Exception
	{
		RevocationCertificatePanel panel = window(makingNothing(), null);
		fill(panel);

		EventThread.press(panel, "btnMakeCertificate");

		assertEquals(List.of("passphrase of " + release), asked);
		assertEquals("No revocation certificate was made",
			EventThread.textOf(panel, "lblCertificateResult"));
		assertEquals("no passphrase was given", EventThread.textOf(panel, "txtCertificateDetails"));
		assertTrue(EventThread.isEnabled(panel, "btnMakeCertificate"));
	}

	@Test
	@DisplayName("the button is off while the certificate is made, and a failure is shown")
	void failing_isShownAndTheButtonComesBack() throws Exception
	{
		CountDownLatch looked = new CountDownLatch(1);
		RevocationCertificatePanel panel = window((request, passphrase) -> {
			await(looked);
			throw new IOException("the process could not be started");
		}, home.passphrase());
		fill(panel);

		EventThread.press(panel, "btnMakeCertificate");
		assertEquals("Making the certificate, this takes a few seconds",
			EventThread.textOf(panel, "lblCertificateResult"));
		assertFalse(EventThread.isEnabled(panel, "btnMakeCertificate"));
		looked.countDown();
		EventThread.awaitEnabled(panel, "btnMakeCertificate");

		assertEquals("No revocation certificate was made",
			EventThread.textOf(panel, "lblCertificateResult"));
		assertEquals("the process could not be started",
			EventThread.textOf(panel, "txtCertificateDetails"));
	}

	private static void await(final CountDownLatch latch) throws IOException
	{
		try
		{
			assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "the test looked in time");
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new IOException("interrupted while the test looked", interrupted);
		}
	}

	@Test
	@DisplayName("the hardened process makes the certificate, the medium's reader finds it valid, "
		+ "and gpg revokes the key with it only once the colon is gone")
	void making_writesACertificateGpgRevokesTheKeyWith() throws Exception
	{
		byte[] before = Files.readAllBytes(primaryKeyFile);
		char[] passphrase = home.passphrase();
		RevocationCertificatePanel panel = window(
			KeyMaintenanceOfTheApplication.load()::makeRevocationCertificate, passphrase);
		fill(panel);

		EventThread.press(panel, "btnMakeCertificate");
		EventThread.awaitEnabled(panel, "btnMakeCertificate");

		String details = EventThread.textOf(panel, "txtCertificateDetails");
		assertEquals("The revocation certificate is in " + certificateFile,
			EventThread.textOf(panel, "lblCertificateResult"), details);
		assertTrue(details.contains(release) && details.contains("the key is not revoked"),
			details);
		assertTrue(panel.getModelObject().getReport().done());
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten once it was used");
		assertArrayEquals(before, Files.readAllBytes(primaryKeyFile));
		Files.copy(
			primaryKeyFile.resolveSibling(release.substring(release.length() - 16) + "-public.asc"),
			otherPlace.resolve("release-key-public.asc"));
		assertEquals(RevocationCertificate.VALID,
			OfflineMedium.read(otherPlace).keys().getFirst().revocationCertificate());
		try (ThrowawayGnuPgHome others = ThrowawayGnuPgHome.create(homes.resolve("others")))
		{
			others.importKeys(home.exportPublicKey(release));
			assertFalse("r".equals(others.validityOf(release)), "the key itself is not revoked");
			others.importKeys(Files.readString(certificateFile, StandardCharsets.US_ASCII)
				.replace(":-----BEGIN", "-----BEGIN").getBytes(StandardCharsets.US_ASCII));
			assertEquals("r", others.validityOf(release));
		}
	}
}
