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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;

/**
 * The check at the start with the plugins the application ships beside those of the user (#1612):
 * the shipped zips are unpacked into the cache and need a signature, and a zip of the user's
 * plugins directory gives way to the shipped plugin it holds
 */
class ShippedPluginsStartCheckTest
{

	private static final String ID = "obfuscation-plugin";

	@TempDir
	Path directory;

	private Path installed;

	private Path cache;

	private Path configuration;

	private Path own;

	private DevelopmentPluginSigner signer;

	private PluginTrustSet trust;

	private PluginZipConsent consent;

	@BeforeEach
	void makeTheFoldersAndTheKey() throws Exception
	{
		installed = Files.createDirectories(directory.resolve("installation/plugins"));
		cache = directory.resolve("home/.cache/mystic-crypt-ui/plugins");
		configuration = Files.createDirectories(directory.resolve("home/.config/mystic-crypt-ui"));
		own = Files.createDirectories(configuration.resolve("plugins"));
		signer = DevelopmentPluginSigner.withNewKey();
		trust = PluginTrustSet.of(signer.trustedKey());
		consent = PluginZipConsent.in(configuration);
	}

	private PluginStartReport check() throws IOException
	{
		return PluginStartCheck.run(own, Optional.of(new ShippedPlugins(installed, cache)), trust,
			consent);
	}

	private Path signed(final Path folder, final String id, final String version,
		final String content) throws IOException
	{
		Path zip = PluginZipFixtures.zipOfVersion(folder, id, version, content);
		signer.sign(zip);
		return zip;
	}

	private static ZipStatus statusOf(final PluginStartReport report, final Path zip)
	{
		return report.zips().stream().filter(status -> status.zip().equals(zip)).findFirst()
			.orElseThrow(() -> new AssertionError(zip + " is not in " + report.zips()));
	}

	private static List<String> namesIn(final Path folder) throws IOException
	{
		try (Stream<Path> entries = Files.list(folder))
		{
			return entries.map(entry -> entry.getFileName().toString()).sorted().toList();
		}
	}

	@Test
	@DisplayName("a shipped zip is unpacked into the cache, and nothing is written into the installation")
	void run_shippedZip_isUnpackedIntoTheCache() throws Exception
	{
		Path zip = signed(installed, ID, "1.0.0", "shipped");
		List<String> installedBefore = namesIn(installed);

		PluginStartReport report = check();

		assertEquals(Standing.SIGNED, statusOf(report, zip).standing(),
			statusOf(report, zip).detail());
		assertEquals(List.of(cache.resolve(ID + "-1.0.0")), report.loadableDirectories());
		assertEquals("shipped", Files.readString(cache.resolve(ID + "-1.0.0/classes/payload.txt")));
		assertEquals(installedBefore, namesIn(installed));
		assertEquals(List.of(), report.notLoaded());
		assertEquals(List.of(), report.refusedDirectories());
	}

	@Test
	@DisplayName("a user without a plugins directory gets the shipped plugins, as after the settings folder was deleted")
	void run_missingPluginsDirectory_shippedOnesAreLoadable() throws Exception
	{
		signed(installed, ID, "1.0.0", "shipped");
		Files.delete(own);

		assertEquals(List.of(cache.resolve(ID + "-1.0.0")), check().loadableDirectories());
	}

	@Test
	@DisplayName("without shipped plugins the user's own are checked as before")
	void run_noShippedPlugins_checksTheUsersOnes() throws Exception
	{
		Path mine = signed(own, "my-plugin", "1.0.0", "mine");

		PluginStartReport report = PluginStartCheck.run(own, Optional.empty(), trust, consent);

		assertEquals(PluginStartCheck.run(own, trust, consent), report);
		assertEquals(List.of(PluginArchives.directoryOf(mine)), report.loadableDirectories());
	}

	@Test
	@DisplayName("a plugin of the user is loaded beside the shipped one, from its own folder")
	void run_ownPluginBesideAShippedOne_bothAreLoadable() throws Exception
	{
		signed(installed, ID, "1.0.0", "shipped");
		Path mine = signed(own, "my-plugin", "1.0.0", "mine");

		assertEquals(List.of(cache.resolve(ID + "-1.0.0"), PluginArchives.directoryOf(mine)),
			check().loadableDirectories());
	}

	@ParameterizedTest(name = "the copy has version {0}, the shipped plugin 1.1.0")
	@ValueSource(strings = { "1.0.0", "1.1.0", "2.0.0" })
	@DisplayName("a signed copy of a shipped plugin in the user's folder gives way whatever its version, and nothing is said about it")
	void run_signedCopyOfAShippedPlugin_givesWaySilently(final String version) throws Exception
	{
		signed(installed, ID, "1.1.0", "shipped");
		Path copy = signed(own, ID, version, "copy");

		PluginStartReport report = check();

		assertEquals(List.of(cache.resolve(ID + "-1.1.0")), report.loadableDirectories());
		ZipStatus status = statusOf(report, copy);
		assertEquals(Reason.SHIPPED_PLUGIN_LOADED, status.reason());
		assertTrue(status.leftByAnUpdate());
		assertEquals(List.of(), report.notLoaded(), "Settings > Plugins has no row for it");
		assertEquals(List.of(), report.refusedZips(), "and the start gives no notice");
		assertFalse(Files.exists(PluginArchives.directoryOf(copy)), "it is not even unpacked");
	}

	@Test
	@DisplayName("the directory an earlier release unpacked the copy into is no loose directory")
	void run_directoryOfTheCopy_isNotRefusedAsLoose() throws Exception
	{
		Path copy = signed(own, ID, "1.0.0", "copy");
		PluginStartCheck.run(own, trust, consent);
		assertTrue(Files.isDirectory(PluginArchives.directoryOf(copy)), "the precondition");
		signed(installed, ID, "1.0.0", "shipped");

		PluginStartReport report = check();

		assertEquals(List.of(), report.refusedDirectories());
		assertEquals(List.of(cache.resolve(ID + "-1.0.0")), report.loadableDirectories());
	}

	@Test
	@DisplayName("a zip the user accepted without a signature gives way too, and Settings > Plugins names it, without a notice")
	void run_acceptedZipOfAShippedPlugin_givesWayAndIsNamed() throws Exception
	{
		signed(installed, ID, "1.0.0", "shipped");
		Path mine = PluginZipFixtures.zipOfVersion(own, ID, "9.0.0", "my own build");
		consent.accept(PluginZipTrust.judge(mine, trust).sha256());

		PluginStartReport report = check();

		assertEquals(List.of(cache.resolve(ID + "-1.0.0")), report.loadableDirectories());
		assertEquals(Reason.SHIPPED_PLUGIN_LOADED, statusOf(report, mine).reason());
		assertEquals(List.of(statusOf(report, mine)), report.notLoaded());
		assertEquals(List.of(), report.refusedZips());
	}

	@Test
	@DisplayName("a shipped zip that was changed is refused and told, and the signed copy in the user's folder is loaded")
	void run_changedShippedZip_leavesThePluginToTheCopy() throws Exception
	{
		Path shipped = signed(installed, ID, "1.0.0", "shipped");
		PluginZipFixtures.zipOfVersion(installed, ID, "1.0.0", "changed after it was signed");
		Path copy = signed(own, ID, "1.0.0", "copy");

		PluginStartReport report = check();

		assertEquals(Reason.SIGNATURE_NOT_VALID, statusOf(report, shipped).reason());
		assertEquals(List.of(statusOf(report, shipped)), report.refusedZips());
		assertEquals(List.of(PluginArchives.directoryOf(copy)), report.loadableDirectories());
		assertFalse(Files.exists(cache.resolve(ID + "-1.0.0")), "nothing of it is unpacked");
	}

	@Test
	@DisplayName("a shipped zip needs a signature: that the user accepted its content does not count")
	void run_unsignedShippedZip_isRefusedInSpiteOfConsent() throws Exception
	{
		Path shipped = PluginZipFixtures.zipOfVersion(installed, ID, "1.0.0", "unsigned");
		consent.accept(PluginZipTrust.judge(shipped, trust).sha256());

		PluginStartReport report = check();

		assertEquals(Reason.NO_SIGNATURE_FILE, statusOf(report, shipped).reason());
		assertEquals(List.of(), report.loadableDirectories());
	}

	@Test
	@DisplayName("a file changed in the cache is replaced from the shipped zip")
	void run_alteredCache_isUnpackedAgain() throws Exception
	{
		signed(installed, ID, "1.0.0", "genuine");
		check();
		Path payload = cache.resolve(ID + "-1.0.0/classes/payload.txt");
		Files.writeString(payload, "tampered");

		check();

		assertEquals("genuine", Files.readString(payload));
	}

	@Test
	@DisplayName("an update that leaves the older zip in the installation loads the newer one, and nothing is said about the older")
	void run_twoVersionsInTheInstallation_loadsTheHigherSilently() throws Exception
	{
		Path older = signed(installed, ID, "1.0.0", "older");
		signed(installed, ID, "1.1.0", "newer");

		PluginStartReport report = check();

		assertEquals(List.of(cache.resolve(ID + "-1.1.0")), report.loadableDirectories());
		assertEquals(Reason.OTHER_VERSION_LOADED, statusOf(report, older).reason());
		assertEquals(List.of(), report.notLoaded());
	}

	@Test
	@DisplayName("what the cache holds of a zip that is gone from the installation is removed, with its two records")
	void run_cacheOfAnEarlierVersion_isRemoved() throws Exception
	{
		Path older = signed(installed, ID, "1.0.0", "older");
		check();
		assertEquals(3, namesIn(cache).size(), "the precondition: a directory and two records");
		Files.delete(older);
		Files.delete(PluginZipTrust.signatureOf(older));
		signed(installed, ID, "1.1.0", "newer");

		check();

		Path directoryOfTheNewer = cache.resolve(ID + "-1.1.0");
		assertEquals(Stream
			.of(directoryOfTheNewer, PluginArchives.recordOf(directoryOfTheNewer),
				PluginArchives.filesRecordOf(directoryOfTheNewer))
			.map(entry -> entry.getFileName().toString()).sorted().toList(), namesIn(cache));
	}

	@Test
	@DisplayName("an entry of the cache that holds a link stays, and so does what the link leads to")
	void run_linkInTheCache_isNotFollowedByTheRemoval() throws Exception
	{
		Path elsewhere = Files.createDirectories(directory.resolve("elsewhere"));
		Path precious = Files.writeString(elsewhere.resolve("precious.txt"), "keep me");
		Files.createDirectories(cache);
		try
		{
			Files.createSymbolicLink(cache.resolve("old-plugin-1.0.0"), elsewhere);
		}
		catch (IOException | UnsupportedOperationException | SecurityException noLinks)
		{
			Assumptions.abort("this file system or user cannot make symbolic links: " + noLinks);
		}
		signed(installed, ID, "1.0.0", "shipped");

		PluginStartReport report = check();

		assertEquals("keep me", Files.readString(precious));
		assertEquals(List.of(cache.resolve(ID + "-1.0.0")), report.loadableDirectories());
	}
}
