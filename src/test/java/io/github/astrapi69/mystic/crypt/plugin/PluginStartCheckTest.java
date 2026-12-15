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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;

/**
 * The check at the start (#1093): what it loads, what it names and refuses, and that a refused zip
 * is not even unpacked. The keys are made at run time
 */
class PluginStartCheckTest
{

	@TempDir
	Path configuration;

	private Path plugins;

	private DevelopmentPluginSigner signer;

	private PluginTrustSet trust;

	private PluginZipConsent consent;

	@BeforeEach
	void makeTheDirectoryAndTheKey() throws Exception
	{
		plugins = Files.createDirectories(configuration.resolve("plugins"));
		signer = DevelopmentPluginSigner.withNewKey();
		trust = PluginTrustSet.of(signer.trustedKey());
		consent = PluginZipConsent.in(configuration);
	}

	@Test
	@DisplayName("a zip signed by a trusted key is unpacked and its directory is loadable")
	void run_signedZip_isLoadable() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "signed");
		signer.sign(zip);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		ZipStatus status = onlyStatusOf(report);
		assertEquals(Standing.SIGNED, status.standing(), status.detail());
		assertEquals(Reason.NONE, status.reason());
		assertEquals(List.of(PluginArchives.directoryOf(zip)), report.loadableDirectories());
		assertEquals("signed",
			Files.readString(plugins.resolve("signed-plugin-1.0.0/classes/payload.txt")));
		assertFalse(status.signingKeyFingerprint().isEmpty());
	}

	@Test
	@DisplayName("a zip with no signature is named with its reason, not unpacked and not loadable")
	void run_unsignedZip_isNotLoadedAndNotUnpacked() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "unsigned-plugin", "x");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		ZipStatus status = onlyStatusOf(report);
		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.NO_SIGNATURE_FILE, status.reason());
		assertEquals(List.of(), report.loadableDirectories());
		assertFalse(Files.exists(PluginArchives.directoryOf(zip)), "nothing was unpacked");
		assertEquals(List.of(status), report.notLoaded());
	}

	@Test
	@DisplayName("a zip signed by a key nobody trusts is not loaded, with the reason of the signature")
	void run_zipOfAStranger_isNotLoaded() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "stranger-plugin", "x");
		DevelopmentPluginSigner.withNewKey().sign(zip);

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.SIGNATURE_NOT_VALID, status.reason());
		assertFalse(Files.exists(PluginArchives.directoryOf(zip)));
	}

	@Test
	@DisplayName("with no trusted key at all, as in a host that embeds none, every zip is refused, signed or not")
	void run_emptyTrustSet_refusesEveryZip() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "x");
		signer.sign(zip);

		PluginStartReport report = PluginStartCheck.run(plugins, PluginTrustSet.EMPTY, consent);

		assertEquals(Reason.CANNOT_BE_CHECKED, onlyStatusOf(report).reason());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("a zip nobody signed that the user accepted is loaded, and shown as installed by the user")
	void run_acceptedZip_isLoadedAsInstalledByTheUser() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "mine-plugin", "mine");
		consent.accept(PluginZipTrust.judge(zip, trust).sha256());

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		ZipStatus status = onlyStatusOf(report);
		assertEquals(Standing.INSTALLED_BY_USER, status.standing());
		assertEquals(List.of(PluginArchives.directoryOf(zip)), report.loadableDirectories());
		assertTrue(Files.isRegularFile(plugins.resolve("mine-plugin-1.0.0/classes/payload.txt")));
	}

	@Test
	@DisplayName("consent holds for the accepted content only: a changed zip is refused again")
	void run_changedAcceptedZip_isRefusedAgain() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "mine-plugin", "mine");
		consent.accept(PluginZipTrust.judge(zip, trust).sha256());
		PluginZipFixtures.zipOf(plugins, "mine-plugin", "changed after the consent");

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.NO_SIGNATURE_FILE, status.reason());
	}

	@Test
	@DisplayName("a corrupt consent record accepts nothing")
	void run_corruptConsentRecord_acceptsNothing() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "mine-plugin", "mine");
		consent.accept(PluginZipTrust.judge(zip, trust).sha256());
		Files.writeString(configuration.resolve(PluginZipConsent.FILE_NAME), "garbage\n",
			StandardCharsets.US_ASCII);

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
	}

	@Test
	@DisplayName("a zip replaced by one that does not match its signature is refused, and the directory of the old one is no longer loadable")
	void run_replacedZip_oldDirectoryIsNotLoaded() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "first");
		signer.sign(zip);
		assertEquals(1, PluginStartCheck.run(plugins, trust, consent).loadableDirectories().size());

		PluginZipFixtures.zipOf(plugins, "signed-plugin", "replaced by something else");
		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(Reason.SIGNATURE_NOT_VALID, onlyStatusOf(report).reason());
		assertEquals(List.of(), report.loadableDirectories());
		assertEquals("first",
			Files.readString(plugins.resolve("signed-plugin-1.0.0/classes/payload.txt")),
			"the old directory is left as it is, only not loaded");
	}

	@Test
	@DisplayName("a file changed in an unpacked directory is replaced from the verified zip, not loaded as it is")
	void run_alteredDirectory_isUnpackedAgain() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "genuine");
		signer.sign(zip);
		PluginStartCheck.run(plugins, trust, consent);
		Path payload = plugins.resolve("signed-plugin-1.0.0/classes/payload.txt");
		Files.writeString(payload, "tampered");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(Standing.SIGNED, onlyStatusOf(report).standing());
		assertEquals("genuine", Files.readString(payload));
		assertEquals(1, report.loadableDirectories().size());
	}

	@Test
	@DisplayName("a file added to an unpacked directory is gone after the check")
	void run_addedFile_isRemoved() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "genuine");
		signer.sign(zip);
		PluginStartCheck.run(plugins, trust, consent);
		Path planted = plugins.resolve("signed-plugin-1.0.0/classes/Planted.class");
		Files.writeString(planted, "planted");

		PluginStartCheck.run(plugins, trust, consent);

		assertFalse(Files.exists(planted));
	}

	@Test
	@DisplayName("a directory unpacked by a release that recorded no digest of its content is unpacked again")
	void run_directoryWithoutADigestRecord_isUnpackedAgain() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "genuine");
		signer.sign(zip);
		PluginStartCheck.run(plugins, trust, consent);
		Path payload = plugins.resolve("signed-plugin-1.0.0/classes/payload.txt");
		Files.writeString(payload, "tampered");
		Files.delete(PluginArchives.filesRecordOf(PluginArchives.directoryOf(zip)));

		PluginStartCheck.run(plugins, trust, consent);

		assertEquals("genuine", Files.readString(payload));
	}

	@Test
	@DisplayName("a directory with no zip beside it is refused and named")
	void run_directoryWithoutAZip_isRefused() throws Exception
	{
		Path loose = Files.createDirectories(plugins.resolve("loose-plugin-1.0.0"));
		Files.writeString(loose.resolve("plugin.properties"),
			"plugin.id=loose-plugin\nplugin.version=1.0.0\n");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(loose), report.refusedDirectories());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("the directory of a refused zip is not listed as a loose directory twice")
	void run_directoryOfARefusedZip_isNotListedAsLoose() throws Exception
	{
		PluginZipFixtures.zipOf(plugins, "unsigned-plugin", "x");
		Files.createDirectories(plugins.resolve("unsigned-plugin-1.0.0"));

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(), report.refusedDirectories());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("a directory moved aside by a replacement is removed and is no loose directory")
	void run_movedAsideDirectory_isRemoved() throws Exception
	{
		Path aside = Files.createDirectories(
			plugins.resolve("." + "old-plugin-1.0.0" + PluginArchives.ASIDE_SUFFIX + "-1"));

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(), report.refusedDirectories());
		assertFalse(Files.exists(aside));
	}

	@Test
	@DisplayName("a jar in the plugins directory is no zip and is loaded by nothing")
	void run_jar_isNotLoadable() throws Exception
	{
		Files.writeString(plugins.resolve("some-plugin.jar"), "not a real jar");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(), report.zips());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("a plugins directory that does not exist has nothing to load")
	void run_missingDirectory_hasNothing() throws IOException
	{
		assertEquals(PluginStartReport.NOT_CHECKED,
			PluginStartCheck.run(configuration.resolve("none"), trust, consent));
	}

	@Test
	@DisplayName("two zips are judged on their own: the signed one loads and the unsigned one does not")
	void run_twoZips_areJudgedOnTheirOwn() throws Exception
	{
		Path signed = PluginZipFixtures.zipOf(plugins, "signed-plugin", "a");
		signer.sign(signed);
		PluginZipFixtures.zipOf(plugins, "unsigned-plugin", "b");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(2, report.zips().size());
		assertEquals(List.of(PluginArchives.directoryOf(signed)), report.loadableDirectories());
		assertEquals("unsigned-plugin-1.0.0.zip",
			report.notLoaded().getFirst().zip().getFileName().toString());
		assertTrue(report.statusOfDirectory(PluginArchives.directoryOf(signed)).isPresent());
	}

	private static ZipStatus onlyStatusOf(final PluginStartReport report)
	{
		assertEquals(1, report.zips().size(), report.zips().toString());
		return report.zips().getFirst();
	}
}
