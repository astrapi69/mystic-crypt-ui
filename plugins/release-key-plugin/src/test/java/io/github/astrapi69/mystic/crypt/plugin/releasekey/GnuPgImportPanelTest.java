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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The window that hands a file to gpg: what it starts with, when and where it asks, and what it
 * says. gpg takes the file in the last test
 */
class GnuPgImportPanelTest
{

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome source;

	private static String release;

	private static Path secretKeyFile;

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	/** The configured home, empty at first */
	private ThrowawayGnuPgHome target;

	@BeforeAll
	static void writeTheFileWithGpg() throws IOException
	{
		source = ThrowawayGnuPgHome.create(homes.resolve("source"));
		release = source.generate("Release Test <release@example.org>", "ed25519", "sign,cert",
			"0");
		secretKeyFile = source.writeMedium(release, homes.resolve("medium"))
			.resolve(release.substring(release.length() - 16) + "-secret.asc");
	}

	@AfterAll
	static void stopTheAgentOfTheSource() throws IOException
	{
		source.close();
	}

	@BeforeEach
	void configureTheHome() throws IOException
	{
		target = ThrowawayGnuPgHome.create(directory.resolve("target"));
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(),
			Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, target.directory().toString()));
	}

	@AfterEach
	void restoreTheConfigurationDirectory() throws IOException
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
		target.close();
	}

	private static GnuPgImportPanel window(final ImportQuestions questions) throws Exception
	{
		return EventThread.get(() -> new GnuPgImportPanel(new GnuPgProgram(), questions));
	}

	private static void importTheKeys(final GnuPgImportPanel panel) throws Exception
	{
		EventThread.type(panel, "txtImportFile", secretKeyFile.toString());
		EventThread.press(panel, "btnImportFile");
		EventThread.awaitEnabled(panel, "btnImportFile");
	}

	private static void assertShown(final GnuPgImportPanel panel, final String message,
		final String details) throws Exception
	{
		assertEquals(message, EventThread.textOf(panel, "lblImportResult"));
		assertEquals(details, EventThread.textOf(panel, "txtImportDetails"));
		assertEquals(message, panel.getModelObject().getReport().message());
	}

	@Test
	@DisplayName("the window opens with the configured home, and a missing file is said without a "
		+ "question")
	void missingFile_asksNothing() throws Exception
	{
		GnuPgImportPanel panel = window((parent, proposal) -> {
			throw new AssertionError("nobody is asked here");
		});

		assertEquals(target.directory().toString(), EventThread.textOf(panel, "txtImportHome"));
		EventThread.press(panel, "btnImportFile");

		assertShown(panel, "Nothing was imported", "choose the file gpg is to take");
		assertTrue(EventThread.isEnabled(panel, "btnImportFile"));
	}

	@Test
	@DisplayName("the question comes on the event dispatch thread, with the window it belongs to, "
		+ "while the button is off")
	void theQuestion_isAskedWhereDialogsAre() throws Exception
	{
		AtomicReference<GnuPgImportPanel> asking = new AtomicReference<>();
		AtomicBoolean onTheEventThread = new AtomicBoolean();
		AtomicBoolean buttonOn = new AtomicBoolean(true);
		GnuPgImportPanel panel = window((parent, proposal) -> {
			asking.set((GnuPgImportPanel)parent);
			onTheEventThread.set(SwingUtilities.isEventDispatchThread());
			buttonOn.set(NamedComponents.named(parent, "btnImportFile", JButton.class).isEnabled());
			return false;
		});

		importTheKeys(panel);

		assertEquals(panel, asking.get());
		assertTrue(onTheEventThread.get());
		assertFalse(buttonOn.get());
		assertShown(panel, "Nothing was imported", "the import was cancelled");
	}

	@Test
	@DisplayName("a question that cannot be asked imports nothing, and says why")
	void aQuestionThatFails_importsNothing() throws Exception
	{
		GnuPgImportPanel panel = window((parent, proposal) -> {
			throw new IllegalStateException("no dialog here");
		});

		importTheKeys(panel);

		assertShown(panel, "Nothing was imported",
			"java.lang.IllegalStateException: no dialog here");
		assertEquals(List.of(), target.listKeys());
	}

	@Test
	@DisplayName("gpg takes the file into the home once the user said so")
	void importing_letsGpgTakeTheFile() throws Exception
	{
		GnuPgImportPanel panel = window((parent, proposal) -> true);

		importTheKeys(panel);

		assertShown(panel, "gpg took the file into " + target.directory(),
			"primary key " + KeyRows.grouped(release) + " [SC]: new, with its secret part");
		assertTrue(panel.getModelObject().getReport().done());
		assertEquals(List.of(release),
			target.listKeys().stream().filter(ThrowawayGnuPgHome.ListedKey::secretHere)
				.map(ThrowawayGnuPgHome.ListedKey::fingerprint).toList());
	}
}
