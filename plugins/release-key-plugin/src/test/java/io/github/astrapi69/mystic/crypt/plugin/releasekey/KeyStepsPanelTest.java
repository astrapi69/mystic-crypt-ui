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

import static io.github.astrapi69.mystic.crypt.plugin.releasekey.NamedComponents.named;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.RecordingHostWindow.OpenedTool;

/**
 * The window that leads through the steps: what it lists, what it says of a step, and which window
 * it opens for it
 */
class KeyStepsPanelTest
{

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	private final RecordingHostWindow application = new RecordingHostWindow();

	private Path emptyHome;

	private KeyStepsPanel panel;

	@BeforeEach
	void openTheWindowForAHomeOfItsOwn() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		emptyHome = Files.createDirectory(directory.resolve("home"));
		configure(emptyHome);
		panel = EventThread.get(() -> new KeyStepsPanel(application));
	}

	private void configure(final Path home) throws IOException
	{
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(),
			Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home.toString()));
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private void choose(final KeyOccasion occasion) throws Exception
	{
		SwingUtilities.invokeAndWait(
			() -> named(panel, "cmbOccasion", JComboBox.class).setSelectedItem(occasion));
	}

	private void chooseStep(final int row) throws Exception
	{
		SwingUtilities.invokeAndWait(
			() -> named(panel, "tblSteps", JTable.class).setRowSelectionInterval(row, row));
	}

	/** The rows of the table, each as its cells one after the other */
	private List<List<Object>> rows() throws Exception
	{
		return EventThread.get(() -> {
			JTable table = named(panel, "tblSteps", JTable.class);
			List<List<Object>> rows = new ArrayList<>();
			for (int row = 0; row < table.getRowCount(); row++)
			{
				rows.add(List.of(table.getValueAt(row, 0), table.getValueAt(row, 1),
					table.getValueAt(row, 2)));
			}
			return rows;
		});
	}

	private void assertShown(final KeyStep step) throws Exception
	{
		assertEquals(step, panel.getModelObject().chosenStep());
		assertEquals(step.text(), EventThread.textOf(panel, "lblStepResult"));
		assertEquals(step.why(), EventThread.textOf(panel, "txtStepDetails"));
	}

	@Test
	@DisplayName("it opens with the steps for a later expiry, the first of them chosen and explained")
	void opening_listsTheStepsForALaterExpiry() throws Exception
	{
		assertEquals(
			List.of(List.of(1, "Give the subkey a later expiry", "Extend the Expiry of a Subkey"),
				List.of(2, "Import the file of the step before into GnuPG",
					"Import a File into GnuPG"),
				List.of(3, "Publish the public key", "Publish the Public Key"),
				List.of(4, "Copy the secret keys onto both offline media", "Copy Secret Keys"),
				List.of(5, "Look at both media once more, and lock them away",
					"Release Key Offline Media")),
			rows());
		assertShown(KeyStep.EXTEND);
		assertEquals("No key is in " + emptyHome, EventThread.textOf(panel, "txtReleaseKey"));
	}

	@Test
	@DisplayName("another occasion lists its own steps from the first one on, whichever was chosen before")
	void anotherOccasion_listsItsOwnSteps() throws Exception
	{
		chooseStep(4);
		assertShown(KeyStep.CHECK_THE_MEDIA);

		choose(KeyOccasion.NEW_SUBKEY);

		assertEquals(KeyOccasion.NEW_SUBKEY.steps().stream().map(KeyStep::text).toList(),
			rows().stream().map(row -> row.get(1)).toList());
		assertShown(KeyStep.CERTIFICATE);

		chooseStep(9);
		choose(KeyOccasion.LATER_EXPIRY);

		assertEquals(5, rows().size());
		assertShown(KeyStep.EXTEND);
	}

	@ParameterizedTest
	@EnumSource(KeyOccasion.class)
	@DisplayName("the button opens the window of the chosen step, and a copy and a revocation are set to what the step is for")
	void theButton_opensTheWindowOfTheStep(final KeyOccasion occasion) throws Exception
	{
		choose(occasion);
		for (int row = 0; row < occasion.steps().size(); row++)
		{
			chooseStep(row);
			EventThread.press(panel, "btnOpenStep");
		}

		assertEquals(rows().stream().map(row -> row.get(2)).toList(),
			application.openedTools().stream().map(OpenedTool::title).toList());
		assertEquals(
			occasion.steps().stream().filter(step -> step.title().equals("Copy Secret Keys"))
				.map(step -> step == KeyStep.BUILD_SERVER
					? CopyPurpose.BUILD_SERVER
					: CopyPurpose.OFFLINE_MEDIA)
				.toList(),
			application.openedTools().stream().map(OpenedTool::tool)
				.filter(KeyCopyPanel.class::isInstance)
				.map(tool -> ((KeyCopyPanel)tool).getModelObject().getPurpose()).toList());
		assertEquals(
			occasion.steps().stream().filter(step -> step.title().equals("Revoke a Subkey"))
				.map(step -> step == KeyStep.REVOKE_AT_ONCE
					? RevocationReason.IN_OTHER_HANDS
					: RevocationReason.REPLACED)
				.toList(),
			application.openedTools().stream().map(OpenedTool::tool)
				.filter(RevokeSubkeyPanel.class::isInstance)
				.map(tool -> ((RevokeSubkeyPanel)tool).getModelObject().getReason()).toList());
	}

	@Test
	@DisplayName("no step can be typed over")
	void theSteps_cannotBeEdited() throws Exception
	{
		assertFalse(EventThread.get(() -> named(panel, "tblSteps", JTable.class).editCellAt(0, 1)));
	}

	@Test
	@DisplayName("Read Again reads the home and the settings as they are now")
	void readAgain_readsTheHomeAndTheSettings() throws Exception
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("other-home")))
		{
			String release = home.generate("Release Test <release@example.org>", "ed25519",
				"sign,cert", "0");
			configure(home.directory());

			EventThread.press(panel, "btnReadReleaseKey");

			assertTrue(EventThread.textOf(panel, "txtReleaseKey")
				.startsWith(KeyRows.grouped(release) + ", ed25519 primary key"));
			assertEquals(List.of(), application.openedTools(), "reading opens nothing");
		}
	}
}
