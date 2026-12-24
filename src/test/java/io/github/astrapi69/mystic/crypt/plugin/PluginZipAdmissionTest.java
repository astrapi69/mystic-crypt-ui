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
package io.github.astrapi69.mystic.crypt.plugin;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;

/**
 * What Install from Zip does with a chosen zip before the plugins directory sees it (#1093): the
 * copy that is judged is the copy that is installed, a signed zip passes, any other zip passes only
 * after the user accepted exactly its content. The keys are made at run time
 */
class PluginZipAdmissionTest
{

	@TempDir
	Path configuration;

	private Path chosen;

	private Path plugins;

	private DevelopmentPluginSigner signer;

	private PluginTrustSet trust;

	private PluginZipConsent consent;

	@BeforeEach
	void makeTheDirectoriesAndTheKey() throws Exception
	{
		chosen = Files.createDirectories(configuration.resolve("chosen"));
		plugins = Files.createDirectories(configuration.resolve("plugins"));
		signer = DevelopmentPluginSigner.withNewKey();
		trust = PluginTrustSet.of(signer.trustedKey());
		consent = PluginZipConsent.in(configuration);
	}

	@Test
	@DisplayName("a zip signed by a trusted key passes without a question and is installed with its signature")
	void examine_signedZip_passesAndInstallsWithItsSignature() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "signed-plugin", "signed");
		signer.sign(zip);

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertTrue(admission.passes());
			assertEquals(zip.getFileName().toString(), admission.fileName());
			assertFalse(admission.signingKeyFingerprint().isEmpty());
			admission.installInto(plugins.resolve(admission.fileName()));
		}

		assertArrayEquals(Files.readAllBytes(zip),
			Files.readAllBytes(plugins.resolve(zip.getFileName())));
		assertTrue(
			Files.isRegularFile(PluginZipTrust.signatureOf(plugins.resolve(zip.getFileName()))));
	}

	@Test
	@DisplayName("a zip with no signature does not pass and has no signer to show")
	void examine_unsignedZip_doesNotPass() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "unsigned-plugin", "x");

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertFalse(admission.passes());
			assertEquals("", admission.signingKeyFingerprint());
			assertEquals(64, admission.sha256().length());
		}
	}

	@Test
	@DisplayName("a zip signed by a key nobody trusts does not pass")
	void examine_zipOfAStranger_doesNotPass() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "stranger-plugin", "x");
		DevelopmentPluginSigner.withNewKey().sign(zip);

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertFalse(admission.passes());
		}
	}

	@Test
	@DisplayName("after the user accepted the content, the same content passes, and a changed zip of the same name does not")
	void accept_recordsTheContent_andOnlyThatContentPasses() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");
		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			admission.accept();
			assertTrue(consent.isAccepted(admission.sha256()));
		}
		try (PluginZipAdmission again = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertTrue(again.passes(), "the same content is not asked about twice");
		}

		PluginZipFixtures.zipOf(chosen, "mine-plugin", "changed after the consent");
		try (PluginZipAdmission changed = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertFalse(changed.passes());
		}
	}

	@Test
	@DisplayName("what is installed is the copy that was judged, though the chosen file changed after the judgement")
	void installInto_installsTheJudgedCopy_notTheChosenFile() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "signed-plugin", "judged");
		signer.sign(zip);
		Path target = plugins.resolve(zip.getFileName());

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			PluginZipFixtures.zipOf(chosen, "signed-plugin", "swapped after the judgement");
			admission.installInto(target);
		}

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);
		assertEquals(Standing.SIGNED, report.zips().getFirst().standing(),
			report.zips().toString());
		assertEquals("judged",
			Files.readString(plugins.resolve("signed-plugin-1.0.0/classes/payload.txt")));
	}

	@Test
	@DisplayName("a signature that lay beside an earlier zip of this name is removed when the new zip has none")
	void installInto_zipWithoutASignature_removesAStaleSignature() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");
		Path target = plugins.resolve(zip.getFileName());
		Files.writeString(PluginZipTrust.signatureOf(target), "stale");

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			admission.installInto(target);
		}

		assertFalse(Files.exists(PluginZipTrust.signatureOf(target)));
		assertTrue(Files.isRegularFile(target));
	}

	@Test
	@DisplayName("closing removes the copy")
	void close_removesTheJudgedCopy() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");
		PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent);
		Path copy = admission.judgedZip();
		assertTrue(Files.isRegularFile(copy));

		admission.close();

		assertFalse(Files.exists(copy));
	}

	@Test
	@DisplayName("something that is no file is refused")
	void examine_noFile_isRefused()
	{
		assertThrows(IOException.class,
			() -> PluginZipAdmission.examine(chosen.resolve("none.zip"), trust, consent));
	}

	@Test
	@DisplayName("a chosen zip larger than the cap is refused before it is copied")
	void examine_zipOverTheCap_isRefused() throws Exception
	{
		Path huge = chosen.resolve("huge-plugin-1.0.0.zip");
		try (RandomAccessFile file = new RandomAccessFile(huge.toFile(), "rw"))
		{
			file.setLength(256L * 1024 * 1024 + 1);
		}

		assertThrows(IOException.class, () -> PluginZipAdmission.examine(huge, trust, consent));
	}

	@Test
	@DisplayName("a signature file larger than the cap is refused before it is copied")
	void examine_signatureOverTheCap_isRefused() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "padded-plugin", "x");
		signer.sign(zip);
		Path signature = PluginZipTrust.signatureOf(zip);
		Files.writeString(signature, Files.readString(signature) + "\n".repeat(1024 * 1024 + 1));

		assertThrows(IOException.class, () -> PluginZipAdmission.examine(zip, trust, consent));
	}

	@Test
	@DisplayName("a consent record that cannot be read counts as no consent, as at the start, and does not stop the install")
	void examine_consentPathIsADirectory_isNoConsent() throws Exception
	{
		Files.createDirectory(configuration.resolve(PluginZipConsent.FILE_NAME));
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");

		try (PluginZipAdmission admission = assertDoesNotThrow(
			() -> PluginZipAdmission.examine(zip, trust, consent),
			"an unreadable consent record stopped the install"))
		{
			assertFalse(admission.passes());
		}
	}

	@Test
	@DisplayName("when the install fails after the user said yes, the acceptance is taken back and the copy that was put there is removed")
	void install_failureAfterTheCopy_withdrawsTheAcceptanceAndRemovesTheCopy() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");
		Path target = plugins.resolve(zip.getFileName());

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			IOException failed = assertThrows(IOException.class,
				() -> admission.install(target, true, () -> {
					throw new IOException("a name it owns is owned by another zip");
				}));

			assertEquals("a name it owns is owned by another zip", failed.getMessage());
			assertFalse(consent.isAccepted(admission.sha256()),
				"the acceptance outlived the install");
		}
		assertFalse(Files.exists(target), "the refused zip stays in the plugins directory");
		assertFalse(Files.exists(PluginZipTrust.signatureOf(target)));
	}

	@Test
	@DisplayName("when the install succeeds after the user said yes, the acceptance stays and the zip is installed")
	void install_success_keepsTheAcceptance() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");
		Path target = plugins.resolve(zip.getFileName());

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			admission.install(target, true, () -> {
			});

			assertTrue(consent.isAccepted(admission.sha256()));
		}
		assertArrayEquals(Files.readAllBytes(zip), Files.readAllBytes(target));
	}

	@Test
	@DisplayName("a failure after the copy leaves a zip that was there before in the plugins directory")
	void install_failureAfterTheCopy_keepsWhatWasThereBefore() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(chosen, "mine-plugin", "mine");
		Path target = plugins.resolve(zip.getFileName());
		Files.writeString(target, "an earlier zip");

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertThrows(IOException.class, () -> admission.install(target, true, () -> {
				throw new IOException("check failed");
			}));
		}

		assertTrue(Files.exists(target),
			"a file that was there before is not this install's to remove");
	}

	@Test
	@DisplayName("a failure between the signature and the zip leaves the old pair as it was")
	void installInto_failureBetweenTheFiles_keepsTheOldPair() throws Exception
	{
		Path oldZip = PluginZipFixtures.zipOf(chosen, "signed-plugin", "old");
		signer.sign(oldZip);
		Path target = plugins.resolve(oldZip.getFileName());
		Files.copy(oldZip, target);
		Files.copy(PluginZipTrust.signatureOf(oldZip), PluginZipTrust.signatureOf(target));
		byte[] oldBytes = Files.readAllBytes(target);
		byte[] oldSignature = Files.readAllBytes(PluginZipTrust.signatureOf(target));
		Path newZip = PluginZipFixtures.zipOf(chosen, "signed-plugin", "new");
		signer.sign(newZip);

		try (PluginZipAdmission admission = PluginZipAdmission.examine(newZip, trust, consent))
		{
			assertThrows(IOException.class, () -> admission.installInto(target, () -> {
				throw new IOException("the disk is full");
			}));
		}

		assertArrayEquals(oldBytes, Files.readAllBytes(target));
		assertArrayEquals(oldSignature, Files.readAllBytes(PluginZipTrust.signatureOf(target)),
			"the signature was replaced and the zip was not: the old zip no longer verifies");
	}
}
