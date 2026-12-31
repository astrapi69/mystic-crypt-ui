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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;
import io.github.astrapi69.mystic.crypt.settings.PluginsSettingsPanel.PluginTableModel;

/**
 * What Settings > Plugins shows of the check at the start (#1093): a row per zip that is not
 * loaded, with the reason in the trust column, and a row per directory no verified zip stands
 * beside
 */
class PluginsSettingsPanelTrustTest
{

	private static final Path ZIP = Path.of("plugins", "checksum-plugin-1.0.0.zip");

	@Test
	@DisplayName("a zip that is not loaded is a row of its own with its reason, and no plugin")
	void notLoadedZip_isARowWithItsReason()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(new ZipStatus(ZIP, Standing.NOT_LOADED, Reason.NO_SIGNATURE_FILE, "", "", "")),
			List.of(), List.of());

		PluginTableModel model = new PluginTableModel(List.of(), report);

		assertEquals(1, model.getRowCount());
		assertEquals(4, model.getColumnCount());
		assertEquals("checksum-plugin-1.0.0.zip", model.getValueAt(0, 0));
		assertEquals("not loaded", model.getValueAt(0, 2));
		assertEquals("no signature file beside the zip", model.getValueAt(0, 3));
		assertNull(model.getPluginAt(0), "no plugin stands behind the row, so nothing is enabled");
	}

	@Test
	@DisplayName("the detail of a refusal is in the row, after the reason, so a failed signature says why")
	void notLoadedZip_showsTheDetailOfTheRefusalAfterTheReason()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(new ZipStatus(ZIP, Standing.NOT_LOADED, Reason.SIGNATURE_NOT_VALID,
				"the signature was made by key 0A1B, which is not pinned", "", "")),
			List.of(), List.of());

		PluginTableModel model = new PluginTableModel(List.of(), report);

		assertEquals(
			"the signature does not fit this zip or is by a key that is not trusted"
				+ " (the signature was made by key 0A1B, which is not pinned)",
			model.getValueAt(0, 3));
	}

	@Test
	@DisplayName("a plugin made for another version of the plugin API is named with the range it asks for and the version there is")
	void zipForAnotherApiVersion_showsTheRangeAndTheVersion()
	{
		PluginStartReport report = new PluginStartReport(
			List.of(new ZipStatus(ZIP, Standing.NOT_LOADED, Reason.API_VERSION_DOES_NOT_FIT,
				"plugin.requires=^2.0.0, API 1.0.0", "", "")),
			List.of(), List.of());

		PluginTableModel model = new PluginTableModel(List.of(), report);

		assertEquals(
			"made for another version of the plugin API" + " (plugin.requires=^2.0.0, API 1.0.0)",
			model.getValueAt(0, 3));
	}

	@Test
	@DisplayName("a directory without a verified zip is a row of its own")
	void refusedDirectory_isARow()
	{
		PluginStartReport report = new PluginStartReport(List.of(), List.of(),
			List.of(Path.of("plugins", "loose-plugin-1.0.0")));

		PluginTableModel model = new PluginTableModel(List.of(), report);

		assertEquals(1, model.getRowCount());
		assertEquals("loose-plugin-1.0.0", model.getValueAt(0, 0));
		assertEquals("not loaded", model.getValueAt(0, 2));
		assertEquals("folder without a verified zip", model.getValueAt(0, 3));
	}

	@Test
	@DisplayName("every reason has a text of its own, and none is empty")
	void everyReasonButNone_hasAText()
	{
		for (Reason reason : Reason.values())
		{
			String text = PluginTableModel.reasonText(reason);
			assertEquals(reason == Reason.NONE, text.isEmpty(), reason + " -> '" + text + "'");
		}
	}

	@Test
	@DisplayName("without a report the model is what it was: no trust column text, no extra row")
	void noReport_addsNothing()
	{
		PluginTableModel model = new PluginTableModel(List.of());

		assertEquals(0, model.getRowCount());
		assertEquals("Trust", model.getColumnName(3));
	}
}
