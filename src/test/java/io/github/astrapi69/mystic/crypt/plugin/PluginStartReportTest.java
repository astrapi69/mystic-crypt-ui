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

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;

/** What an install adds to the report of the start (#1093) */
class PluginStartReportTest
{

	private static final Path ZIP = Path.of("plugins", "a-plugin-1.0.0.zip");

	private static ZipStatus refused(final Path zip)
	{
		return new ZipStatus(zip, Standing.NOT_LOADED, Reason.NO_SIGNATURE_FILE, "", "", "");
	}

	private static ZipStatus loaded(final Path zip)
	{
		return new ZipStatus(zip, Standing.SIGNED, Reason.NONE, "", "", "");
	}

	@Test
	@DisplayName("a loaded zip is added with its directory, and its directory is then loadable")
	void with_loadedZip_addsItsDirectory()
	{
		PluginStartReport report = PluginStartReport.NOT_CHECKED.with(loaded(ZIP));

		assertEquals(List.of(loaded(ZIP)), report.zips());
		assertTrue(report.isLoadable(PluginArchives.directoryOf(ZIP)));
	}

	@Test
	@DisplayName("a refused zip is added and its directory is not loadable")
	void with_refusedZip_addsNoDirectory()
	{
		PluginStartReport report = PluginStartReport.NOT_CHECKED.with(refused(ZIP));

		assertEquals(List.of(refused(ZIP)), report.zips());
		assertFalse(report.isLoadable(PluginArchives.directoryOf(ZIP)));
	}

	@Test
	@DisplayName("a new status of the same zip replaces the old one and drops the directory that no longer passes")
	void with_sameZipAgain_replacesTheStatusAndTheDirectory()
	{
		PluginStartReport loaded = PluginStartReport.NOT_CHECKED.with(loaded(ZIP));

		PluginStartReport refusedNow = loaded.with(refused(ZIP));

		assertEquals(List.of(refused(ZIP)), refusedNow.zips());
		assertFalse(refusedNow.isLoadable(PluginArchives.directoryOf(ZIP)));
	}

	@Test
	@DisplayName("a directory that was refused for having no zip is no longer refused when a zip stands beside it")
	void with_zipBesideARefusedDirectory_removesItFromTheRefusedOnes()
	{
		Path directory = PluginArchives.directoryOf(ZIP);
		PluginStartReport report = new PluginStartReport(List.of(), List.of(), List.of(directory));

		assertEquals(List.of(), report.with(loaded(ZIP)).refusedDirectories());
	}

	@Test
	@DisplayName("a path is loadable whether it is written absolute or relative, with dots or without")
	void isLoadable_comparesNormalizedAbsolutePaths()
	{
		PluginStartReport report = PluginStartReport.NOT_CHECKED.with(loaded(ZIP));

		assertTrue(report.isLoadable(Path.of("plugins", "x", "..", "a-plugin-1.0.0")));
		assertFalse(report.isLoadable(Path.of("plugins", "b-plugin-1.0.0")));
	}

	private static ZipStatus givingWay(final Path directory, final Reason reason,
		final String signingKeyFingerprint)
	{
		return new ZipStatus(ZIP, directory, Standing.NOT_LOADED, reason, "", "",
			signingKeyFingerprint);
	}

	@Test
	@DisplayName("a signed zip that gives way to a shipped plugin was left by an update, and Settings > Plugins does not name it")
	void notLoaded_signedCopyOfAShippedPlugin_isLeftOut()
	{
		ZipStatus copy = givingWay(PluginArchives.directoryOf(ZIP), Reason.SHIPPED_PLUGIN_LOADED,
			"0A1B");

		assertTrue(copy.leftByAnUpdate());
		assertFalse(copy.refused());
		assertEquals(List.of(), PluginStartReport.NOT_CHECKED.with(copy).notLoaded());
	}

	@Test
	@DisplayName("one the user accepted without a signature is somebody's own work, and is named without being a refusal")
	void notLoaded_acceptedCopyOfAShippedPlugin_isNamed()
	{
		ZipStatus own = givingWay(PluginArchives.directoryOf(ZIP), Reason.SHIPPED_PLUGIN_LOADED,
			"");

		assertFalse(own.leftByAnUpdate());
		assertFalse(own.refused());
		assertEquals(List.of(own), PluginStartReport.NOT_CHECKED.with(own).notLoaded());
	}

	@Test
	@DisplayName("a lower version is left by an update in the installation, and is named in the user's folder")
	void notLoaded_otherVersion_isNamedOnlyInTheUsersFolder()
	{
		ZipStatus shipped = givingWay(Path.of("cache", "a-plugin-1.0.0"),
			Reason.OTHER_VERSION_LOADED, "0A1B");
		ZipStatus own = givingWay(PluginArchives.directoryOf(ZIP), Reason.OTHER_VERSION_LOADED,
			"0A1B");

		assertTrue(shipped.leftByAnUpdate());
		assertFalse(own.leftByAnUpdate());
		assertEquals(List.of(), PluginStartReport.NOT_CHECKED.with(shipped).notLoaded());
		assertEquals(List.of(own), PluginStartReport.NOT_CHECKED.with(own).notLoaded());
	}

	@Test
	@DisplayName("a refused zip is no leftover, wherever it lies")
	void leftByAnUpdate_refusedZip_isNot()
	{
		ZipStatus shipped = givingWay(Path.of("cache", "a-plugin-1.0.0"),
			Reason.SIGNATURE_NOT_VALID, "");

		assertFalse(shipped.leftByAnUpdate());
		assertTrue(shipped.refused());
		assertEquals(List.of(shipped), PluginStartReport.NOT_CHECKED.with(shipped).notLoaded());
	}

	@Test
	@DisplayName("a zip unpacked into another folder is found by the directory it was unpacked into")
	void statusOfDirectory_unpackedElsewhere_isFoundThere()
	{
		Path cache = Path.of("cache", "a-plugin-1.0.0");
		ZipStatus shipped = new ZipStatus(ZIP, cache, Standing.SIGNED, Reason.NONE, "", "", "0A1B");
		PluginStartReport report = PluginStartReport.NOT_CHECKED.with(shipped);

		assertEquals(Optional.of(shipped), report.statusOfDirectory(cache));
		assertEquals(Optional.empty(), report.statusOfDirectory(PluginArchives.directoryOf(ZIP)));
		assertTrue(report.isLoadable(cache));
	}

	@Test
	@DisplayName("the reports of two folders are joined, the first one's entries first")
	void and_joinsEveryPart()
	{
		Path other = Path.of("own", "b-plugin-1.0.0.zip");
		PluginStartReport first = new PluginStartReport(List.of(loaded(ZIP)), List.of(Path.of("z")),
			List.of(Path.of("y")));
		PluginStartReport second = new PluginStartReport(List.of(refused(other)),
			List.of(Path.of("a")), List.of(Path.of("b")));

		assertEquals(
			new PluginStartReport(List.of(loaded(ZIP), refused(other)),
				List.of(Path.of("z"), Path.of("a")), List.of(Path.of("y"), Path.of("b"))),
			first.and(second));
	}
}
