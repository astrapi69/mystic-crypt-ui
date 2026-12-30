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
package io.github.astrapi69.mystic.crypt.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;

/** What the user is told at the start about the plugins the check refused (#1093) */
class PluginStartNoticeTest
{

	@Test
	@DisplayName("when every zip is loaded there is nothing to tell")
	void textOf_nothingRefused_isEmpty()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(new ZipStatus(Path.of("plugins", "ok-plugin-1.0.0.zip"), Standing.SIGNED,
				Reason.NONE, "", "abc", "def")),
			List.of(Path.of("plugins", "ok-plugin-1.0.0")), List.of());

		assertEquals(Optional.empty(), PluginStartNotice.textOf(report));
		assertEquals(Optional.empty(), PluginStartNotice.textOf(PluginStartReport.NOT_CHECKED));
	}

	@Test
	@DisplayName("a refused zip is named with its reason, and a loaded zip is not named")
	void textOf_refusedZip_namesTheZipAndTheReason()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(
				new ZipStatus(Path.of("plugins", "ok-plugin-1.0.0.zip"), Standing.SIGNED,
					Reason.NONE, "", "abc", "def"),
				new ZipStatus(Path.of("plugins", "checksum-plugin-1.0.0.zip"), Standing.NOT_LOADED,
					Reason.NO_SIGNATURE_FILE, "", "abc", "")),
			List.of(Path.of("plugins", "ok-plugin-1.0.0")), List.of());

		String text = PluginStartNotice.textOf(report).orElse("");

		assertTrue(text.contains("checksum-plugin-1.0.0.zip"), text);
		assertTrue(text.contains("no signature file beside the zip"), text);
		assertFalse(text.contains("ok-plugin-1.0.0"), text);
	}

	@Test
	@DisplayName("a zip that gave way to a newer version of its plugin is nothing to tell")
	void textOf_otherVersionLoaded_isEmpty()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(
				new ZipStatus(Path.of("plugins", "checksum-plugin-1.0.0.zip"), Standing.NOT_LOADED,
					Reason.OTHER_VERSION_LOADED, "1.1.0: checksum-plugin-1.1.0.zip", "abc", "def"),
				new ZipStatus(Path.of("plugins", "checksum-plugin-1.1.0.zip"), Standing.SIGNED,
					Reason.NONE, "", "abd", "def")),
			List.of(Path.of("plugins", "checksum-plugin-1.1.0")), List.of());

		assertTrue(PluginStartNotice.textOf(report).isEmpty());
	}

	@Test
	@DisplayName("a zip that gave way to the plugin the application ships is nothing to tell")
	void textOf_shippedPluginLoaded_isEmpty()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(new ZipStatus(Path.of("plugins", "checksum-plugin-1.0.0.zip"),
				Standing.NOT_LOADED, Reason.SHIPPED_PLUGIN_LOADED, "checksum-plugin", "abc", "")),
			List.of(), List.of());

		assertTrue(PluginStartNotice.textOf(report).isEmpty());
	}

	@Test
	@DisplayName("a folder without a verified zip is named")
	void textOf_refusedDirectory_isNamed()
	{
		PluginStartReport report = new PluginStartReport(List.of(), List.of(),
			List.of(Path.of("plugins", "loose-plugin-1.0.0")));

		String text = PluginStartNotice.textOf(report).orElse("");

		assertTrue(text.contains("loose-plugin-1.0.0"), text);
		assertTrue(text.contains("folder without a verified zip"), text);
	}

	@Test
	@DisplayName("a long list names the first ten and counts the rest")
	void textOf_manyRefused_namesTenAndCountsTheRest()
	{
		List<ZipStatus> zips = new ArrayList<>();
		for (int number = 1; number <= 12; number++)
		{
			zips.add(new ZipStatus(Path.of("plugins", "p" + number + "-plugin-1.0.0.zip"),
				Standing.NOT_LOADED, Reason.NO_SIGNATURE_FILE, "", "", ""));
		}

		String text = PluginStartNotice.textOf(new PluginStartReport(zips, List.of(), List.of()))
			.orElse("");

		assertTrue(text.contains("p1-plugin-1.0.0.zip") && text.contains("p10-plugin-1.0.0.zip"),
			text);
		assertFalse(text.contains("p11-plugin-1.0.0.zip"), text);
		assertTrue(text.contains("and 2 more"), text);
	}
}
