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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
	@DisplayName("with no trusted key at all, as in a host whose embedded certificate is missing, every zip is refused, signed or not")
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

	@Test
	@DisplayName("of two versions of one plugin only the higher one is loadable, and the other is not refused")
	void run_twoVersionsOfOnePlugin_onlyTheHigherIsLoadable() throws Exception
	{
		Path older = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.0.0", "old");
		Path newer = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.1.0", "new");
		signer.sign(older);
		signer.sign(newer);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(PluginArchives.directoryOf(newer)), report.loadableDirectories());
		ZipStatus gaveWay = report.notLoaded().getFirst();
		assertEquals(older, gaveWay.zip());
		assertEquals(Reason.OTHER_VERSION_LOADED, gaveWay.reason());
		assertEquals("1.1.0: signed-plugin-1.1.0.zip", gaveWay.detail());
		assertEquals(List.of(), report.refusedZips(), "an update leaves nothing to tell");
		assertEquals(List.of(), report.refusedDirectories(),
			"the directory of the old version is no loose one");
	}

	@ParameterizedTest(name = "{0} and {1}: {2} is loaded")
	@CsvSource({ "1.9.0, 1.10.0, 1.10.0", "2.0.0, 1.99.99, 2.0.0", "1.1.0-rc.1, 1.1.0, 1.1.0",
			"1.0.0, latest, 1.0.0", "beta, latest, beta" })
	@DisplayName("versions are compared by SemVer and not as text; one that is none gives way")
	void run_twoVersions_theHigherBySemVerIsLoadable(final String one, final String other,
		final String loaded) throws Exception
	{
		signer.sign(PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", one, "one"));
		signer.sign(PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", other, "other"));

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(plugins.resolve("signed-plugin-" + loaded)),
			report.loadableDirectories());
	}

	@Test
	@DisplayName("of two zips of the same plugin and version the first by name is loadable")
	void run_sameVersionTwice_theFirstByNameIsLoadable() throws Exception
	{
		Path first = PluginZipFixtures.zipNamed(plugins, "a.zip", "signed-plugin", "a");
		Path second = PluginZipFixtures.zipNamed(plugins, "b.zip", "signed-plugin", "b");
		signer.sign(first);
		signer.sign(second);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(PluginArchives.directoryOf(first)), report.loadableDirectories());
		assertEquals(Reason.OTHER_VERSION_LOADED, report.notLoaded().getFirst().reason());
	}

	@Test
	@DisplayName("a higher version nobody signed does not displace the signed lower one")
	void run_unsignedHigherVersion_doesNotDisplaceTheSignedOne() throws Exception
	{
		Path signed = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.0.0", "genuine");
		signer.sign(signed);
		Path planted = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "9.0.0", "planted");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(PluginArchives.directoryOf(signed)), report.loadableDirectories());
		assertEquals(List.of(planted), report.refusedZips().stream().map(ZipStatus::zip).toList());
	}

	@Test
	@DisplayName("another plugin beside two versions of one is loadable as before")
	void run_twoVersionsAndAnotherPlugin_theOtherIsLoadable() throws Exception
	{
		Path other = PluginZipFixtures.zipOfVersion(plugins, "other-plugin", "1.0.0", "other");
		signer.sign(other);
		signer.sign(PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.0.0", "old"));
		Path newer = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.1.0", "new");
		signer.sign(newer);

		assertEquals(List.of(PluginArchives.directoryOf(other), PluginArchives.directoryOf(newer)),
			PluginStartCheck.run(plugins, trust, consent).loadableDirectories());
	}

	@ParameterizedTest(name = "plugin.requires={0}")
	@ValueSource(strings = { "^999.0.0", ">=999.0.0", "<0.0.1", "not a range" })
	@DisplayName("a signed zip made for another version of the plugin API is refused and not unpacked")
	void run_zipForAnotherApiVersion_isRefused(final String requires) throws Exception
	{
		Path zip = PluginZipFixtures.zipThatRequires(plugins, "signed-plugin", "1.0.0", requires);
		signer.sign(zip);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(), report.loadableDirectories());
		assertEquals(List.of(zip), report.refusedZips().stream().map(ZipStatus::zip).toList());
		assertFalse(Files.exists(PluginArchives.directoryOf(zip)));
		ZipStatus status = report.zips().getFirst();
		assertEquals(Reason.API_VERSION_DOES_NOT_FIT, status.reason());
		assertEquals(
			"plugin.requires=" + requires + ", API " + PluginApiVersion.ofThisApplication(),
			status.detail());
	}

	@Test
	@DisplayName("a signed zip that holds no plugin is refused as unreadable, since it says nothing about the API it needs")
	void run_signedZipWithoutADescriptor_isRefusedAsUnreadable() throws Exception
	{
		Path zip = plugins.resolve("no-plugin-1.0.0.zip");
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip)))
		{
			out.putNextEntry(new ZipEntry("readme.txt"));
			out.closeEntry();
		}
		signer.sign(zip);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(), report.loadableDirectories());
		assertEquals(Reason.UNREADABLE, report.refusedZips().getFirst().reason());
	}

	@Test
	@DisplayName("a higher version made for another version of the plugin API does not displace the one that fits, and is told")
	void run_higherVersionForAnotherApi_doesNotDisplaceTheFittingOne() throws Exception
	{
		Path fitting = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.0.0", "fits");
		Path tooNew = PluginZipFixtures.zipThatRequires(plugins, "signed-plugin", "2.0.0",
			"^999.0.0");
		signer.sign(fitting);
		signer.sign(tooNew);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(PluginArchives.directoryOf(fitting)), report.loadableDirectories());
		assertEquals(List.of(tooNew), report.refusedZips().stream().map(ZipStatus::zip).toList());
	}

	@Test
	@DisplayName("a lower version made for an earlier plugin API is what an update left behind, and nothing to tell")
	void run_lowerVersionForAnotherApi_givesWayToTheFittingOne() throws Exception
	{
		Path older = PluginZipFixtures.zipThatRequires(plugins, "signed-plugin", "1.0.0", "<0.0.1");
		Path newer = PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "2.0.0", "fits");
		signer.sign(older);
		signer.sign(newer);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(PluginArchives.directoryOf(newer)), report.loadableDirectories());
		assertEquals(Reason.OTHER_VERSION_LOADED, report.notLoaded().getFirst().reason());
		assertEquals(List.of(), report.refusedZips());
	}

	@Test
	@DisplayName("a zip swapped after it was judged is not what is unpacked: the directory holds the content that was judged")
	void run_zipSwappedAfterJudging_unpacksWhatWasJudged() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "judged");
		signer.sign(zip);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent, judgedZip -> {
			try
			{
				PluginZipFixtures.zipOf(plugins, "signed-plugin", "swapped");
			}
			catch (IOException failed)
			{
				throw new UncheckedIOException(failed);
			}
		});

		assertEquals(Standing.SIGNED, onlyStatusOf(report).standing());
		assertEquals("judged",
			Files.readString(plugins.resolve("signed-plugin-1.0.0/classes/payload.txt")),
			"what runs is what the signature covers");
	}

	@Test
	@DisplayName("a directory that became a link to another place is refused, whatever its digest record says, and the link is left alone")
	void run_directoryThatIsALink_isRefused() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "genuine");
		signer.sign(zip);
		PluginStartCheck.run(plugins, trust, consent);
		Path directory = PluginArchives.directoryOf(zip);
		Path elsewhere = Files.createDirectories(configuration.resolve("elsewhere"));
		Files.writeString(elsewhere.resolve("plugin.properties"),
			"plugin.id=signed-plugin\nplugin.version=1.0.0\n");
		String digestOfAnEmptyTree = PluginDirectoryDigest
			.of(Files.createDirectories(configuration.resolve("empty")));
		deleteTree(directory);
		linkOrSkip(directory, elsewhere);
		Files.writeString(PluginArchives.filesRecordOf(directory), digestOfAnEmptyTree + "\n");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		ZipStatus status = onlyStatusOf(report);
		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals("UNSAFE_DIRECTORY", status.reason().name());
		assertEquals(List.of(), report.loadableDirectories());
		assertTrue(Files.isSymbolicLink(directory), "the link is not followed or removed");
		assertTrue(Files.isRegularFile(elsewhere.resolve("plugin.properties")));
	}

	@Test
	@DisplayName("a directory that holds a link anywhere is refused, though its digest record was rewritten to match")
	void run_directoryWithALinkInside_isRefused() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "signed-plugin", "genuine");
		signer.sign(zip);
		PluginStartCheck.run(plugins, trust, consent);
		Path directory = PluginArchives.directoryOf(zip);
		Path elsewhere = Files.createDirectories(configuration.resolve("elsewhere"));
		linkOrSkip(directory.resolve("classes/link"), elsewhere);
		Files.writeString(PluginArchives.filesRecordOf(directory),
			PluginDirectoryDigest.of(directory) + "\n");

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		ZipStatus status = onlyStatusOf(report);
		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals("UNSAFE_DIRECTORY", status.reason().name());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("a zip whose directory name is the name of another zip's digest record is refused together with that zip")
	void run_zipNamedLikeADigestRecord_isRefusedWithTheOtherOne() throws Exception
	{
		Path plain = PluginZipFixtures.zipNamed(plugins, "x-1.0.0.zip", "x-plugin", "plain");
		signer.sign(plain);
		Path clashing = PluginZipFixtures.zipNamed(plugins, "x-1.0.0.files.zip", "y-plugin",
			"clashing");
		signer.sign(clashing);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(2, report.notLoaded().size(), report.zips().toString());
		assertEquals("NAME_CLASH", report.notLoaded().getFirst().reason().name());
		assertEquals(List.of(), report.loadableDirectories());
		assertFalse(Files.exists(PluginArchives.directoryOf(plain)), "nothing was unpacked");
		assertFalse(Files.exists(PluginArchives.directoryOf(clashing)), "nothing was unpacked");
	}

	@Test
	@DisplayName("a zip whose directory name ends in .files loads when no other zip claims a name of it")
	void run_zipWithADotFilesName_loadsWhenAlone() throws Exception
	{
		Path alone = PluginZipFixtures.zipNamed(plugins, "x-1.0.0.files.zip", "y-plugin", "alone");
		signer.sign(alone);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(Standing.SIGNED, onlyStatusOf(report).standing());
		assertEquals(List.of(PluginArchives.directoryOf(alone)), report.loadableDirectories());
	}

	@Test
	@DisplayName("two zips that differ only in the case of .zip map onto one directory and are both refused")
	void run_zipAndZipInCapitals_areBothRefused() throws Exception
	{
		Path lower = PluginZipFixtures.zipNamed(plugins, "foo-1.0.0.zip", "foo-plugin", "lower");
		signer.sign(lower);
		Path upper = plugins.resolve("foo-1.0.0.ZIP");
		Files.copy(lower, upper);
		Files.copy(PluginZipTrust.signatureOf(lower), PluginZipTrust.signatureOf(upper));
		try (var listing = Files.list(plugins))
		{
			Assumptions.assumeTrue(
				listing.filter(entry -> entry.getFileName().toString().endsWith("zip")
					|| entry.getFileName().toString().endsWith("ZIP")).count() == 2,
				"a file system that tells foo.zip from foo.ZIP");
		}

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(2, report.notLoaded().size(), report.zips().toString());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("a zip larger than the cap is refused as unreadable and is not judged")
	void run_zipOverTheCap_isUnreadable() throws Exception
	{
		Path huge = plugins.resolve("huge-plugin-1.0.0.zip");
		try (RandomAccessFile file = new RandomAccessFile(huge.toFile(), "rw"))
		{
			file.setLength(256L * 1024 * 1024 + 1);
		}

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.UNREADABLE, status.reason(), status.detail());
	}

	@Test
	@DisplayName("a signature file larger than the cap is refused as unreadable, even when its first part is a good signature")
	void run_signatureOverTheCap_isUnreadable() throws Exception
	{
		Path zip = PluginZipFixtures.zipOf(plugins, "padded-plugin", "x");
		signer.sign(zip);
		Path signature = PluginZipTrust.signatureOf(zip);
		Files.writeString(signature, Files.readString(signature) + "\n".repeat(1024 * 1024 + 1),
			StandardCharsets.US_ASCII);

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.UNREADABLE, status.reason(), status.detail());
	}

	@Test
	@DisplayName("a named pipe called like a zip is refused at once and does not hang the start")
	void run_pipeNamedLikeAZip_isRefusedWithoutHanging() throws Exception
	{
		Path pipe = plugins.resolve("pipe-plugin-1.0.0.zip");
		Process made = new ProcessBuilder("mkfifo", pipe.toString()).inheritIO().start();
		Assumptions.assumeTrue(made.waitFor() == 0 && Files.exists(pipe), "mkfifo is available");
		AtomicReference<PluginStartReport> report = new AtomicReference<>();
		Thread start = new Thread(() -> {
			try
			{
				report.set(PluginStartCheck.run(plugins, trust, consent));
			}
			catch (IOException failed)
			{
				throw new UncheckedIOException(failed);
			}
		});
		start.setDaemon(true);
		start.start();
		start.join(10_000);
		boolean hung = start.isAlive();
		if (hung)
		{
			// let the blocked open of the reader go, so that the test JVM ends
			Files.newOutputStream(pipe).close();
			start.join(10_000);
		}

		assertFalse(hung, "the start waited for a pipe to be written to");
		ZipStatus status = onlyStatusOf(report.get());
		assertEquals(Reason.UNREADABLE, status.reason(), status.detail());
	}

	@Test
	@DisplayName("a zip called like another zip's file is refused together with it, and neither file is touched")
	void run_zipNamedLikeAnotherZip_isRefusedWithTheOtherOne() throws Exception
	{
		Path file = PluginZipFixtures.zipNamed(plugins, "x.zip", "x-plugin", "file");
		signer.sign(file);
		Path clashing = PluginZipFixtures.zipNamed(plugins, "x.zip.zip", "y-plugin", "clashing");
		signer.sign(clashing);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(Reason.NAME_CLASH, Reason.NAME_CLASH),
			report.zips().stream().map(ZipStatus::reason).toList(), report.zips().toString());
		assertTrue(Files.isRegularFile(file), "the zip x.zip is still a file");
		assertTrue(Files.isRegularFile(clashing));
	}

	@Test
	@DisplayName("a zip called like another zip's signature file is refused together with it, and the signature stays")
	void run_zipNamedLikeAnotherZipsSignature_isRefusedWithTheOtherOne() throws Exception
	{
		Path file = PluginZipFixtures.zipNamed(plugins, "x.zip", "x-plugin", "file");
		signer.sign(file);
		Path clashing = PluginZipFixtures.zipNamed(plugins, "x.zip.asc.zip", "y-plugin",
			"clashing");
		signer.sign(clashing);

		PluginStartReport report = PluginStartCheck.run(plugins, trust, consent);

		assertEquals(List.of(Reason.NAME_CLASH, Reason.NAME_CLASH),
			report.zips().stream().map(ZipStatus::reason).toList(), report.zips().toString());
		assertTrue(Files.isRegularFile(PluginZipTrust.signatureOf(file)),
			"the signature of x.zip is still a file");
	}

	@Test
	@DisplayName("an unexpected exception while one zip is checked refuses that zip and the other zips are still checked")
	void run_exceptionInOneZip_doesNotStopTheOthers() throws Exception
	{
		Path first = PluginZipFixtures.zipOf(plugins, "a-plugin", "a");
		signer.sign(first);
		Path second = PluginZipFixtures.zipOf(plugins, "b-plugin", "b");
		signer.sign(second);

		PluginStartReport report = assertDoesNotThrow(
			() -> PluginStartCheck.run(plugins, trust, consent, judged -> {
				if (judged.equals(first))
				{
					throw new IllegalStateException("the library failed in an unexpected way");
				}
			}), "one zip's failure ended the check of all");

		assertEquals(Standing.NOT_LOADED, report.zips().get(0).standing());
		assertEquals(Standing.SIGNED, report.zips().get(1).standing());
		assertEquals(List.of(PluginArchives.directoryOf(second)), report.loadableDirectories());
	}

	@Test
	@DisplayName("a zip that is a link is refused as unreadable, its content is not judged")
	void run_zipThatIsALink_isRefused() throws Exception
	{
		Path elsewhere = Files.createDirectories(configuration.resolve("elsewhere"));
		Path real = PluginZipFixtures.zipOf(elsewhere, "linked-plugin", "x");
		signer.sign(real);
		Path link = plugins.resolve(real.getFileName());
		linkOrSkip(link, real);
		Files.copy(PluginZipTrust.signatureOf(real), PluginZipTrust.signatureOf(link));

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.UNREADABLE, status.reason(), status.detail());
	}

	@Test
	@DisplayName("a signature file that is a link is refused as unreadable, the zip beside it is not loaded")
	void run_signatureThatIsALink_isRefused() throws Exception
	{
		Path elsewhere = Files.createDirectories(configuration.resolve("elsewhere"));
		Path zip = PluginZipFixtures.zipOf(plugins, "linked-plugin", "x");
		signer.sign(zip);
		Path signature = PluginZipTrust.signatureOf(zip);
		Path real = Files.move(signature, elsewhere.resolve(signature.getFileName()));
		linkOrSkip(signature, real);

		ZipStatus status = onlyStatusOf(PluginStartCheck.run(plugins, trust, consent));

		assertEquals(Standing.NOT_LOADED, status.standing());
		assertEquals(Reason.UNREADABLE, status.reason(), status.detail());
	}

	private static void linkOrSkip(final Path link, final Path target)
	{
		try
		{
			Files.createSymbolicLink(link, target);
		}
		catch (IOException | UnsupportedOperationException | SecurityException noLinks)
		{
			Assumptions.abort("this file system or user cannot make symbolic links: " + noLinks);
		}
	}

	private static void deleteTree(final Path root) throws IOException
	{
		try (var walk = Files.walk(root))
		{
			for (Path entry : walk.sorted(java.util.Comparator.reverseOrder()).toList())
			{
				Files.delete(entry);
			}
		}
	}

	private static ZipStatus onlyStatusOf(final PluginStartReport report)
	{
		assertEquals(1, report.zips().size(), report.zips().toString());
		return report.zips().getFirst();
	}
}
