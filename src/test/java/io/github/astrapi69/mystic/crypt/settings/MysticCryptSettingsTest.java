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

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.clipboard.ClipboardClearDecision;
import io.github.astrapi69.mystic.crypt.lock.IdleLockDecision;
import io.github.astrapi69.swing.enumeration.FrameMode;

/**
 * Unit test for {@link MysticCryptSettings}: defaults, JSON round-trip and the missing-file
 * fallback
 */
class MysticCryptSettingsTest
{

	@Test
	void freshSettingsHaveSensibleDefaults()
	{
		MysticCryptSettings settings = new MysticCryptSettings();
		assertEquals("FlatLaf Light", settings.getLookAndFeel());
		assertEquals("en", settings.getLanguage());
		assertEquals(FrameMode.APPLICATION_PANEL, settings.getViewMode(),
			"the default view has to be the one the application always showed after signing in");
		assertTrue(settings.isTooltipsEnabled(), "tooltips must be on by default");
		assertEquals(IdleLockDecision.DEFAULT_CLOSE_LOCKED_MINUTES,
			settings.getCloseLockedAfterMinutes(),
			"and a locked vault is closed after another fifteen, so walking away costs at most "
				+ "half an hour of decrypted vault rather than the rest of the day (#242)");
		assertEquals(IdleLockDecision.DEFAULT_TIMEOUT_MINUTES, settings.getAutoLockMinutes(),
			"the automatic lock is ON by default: an open vault used to stay open for as long as the "
				+ "application ran, and the case a password manager has to survive is the one where "
				+ "nobody remembers to lock it (#241)");
		assertEquals(ClipboardClearDecision.DEFAULT_CLEAR_AFTER_SECONDS,
			settings.getClipboardClearSeconds(),
			"a copied secret is readable by every other process until something clears it, so this "
				+ "is ON by default too (#352)");
	}

	@Test
	@DisplayName("saving when locking is off until somebody asks for it")
	void savingWhenLockingIsOffByDefault()
	{
		assertFalse(new MysticCryptSettings().isSaveWhenLocking(),
			"a timer that commits a change the user has not decided about takes the choice away, "
				+ "so the old behaviour is available but not the default (#304)");
	}

	@Test
	void savedSettingsRoundTripThroughTheConfigurationDirectory(
		@TempDir File configurationDirectory)
	{
		MysticCryptSettings settings = new MysticCryptSettings("Metal", "de",
			FrameMode.DESKTOP_PANE, false, 30, true, 45, 10, false, MetalThemeChoice.STEEL,
			InterfaceLanguage.ENGLISH);
		settings.save(configurationDirectory);
		assertTrue(new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).exists(),
			"saving must write the settings json");

		MysticCryptSettings loaded = MysticCryptSettings.load(configurationDirectory);
		assertEquals(FrameMode.DESKTOP_PANE, loaded.getViewMode(),
			"the chosen view did not survive the round trip");
		assertEquals("Metal", loaded.getLookAndFeel());
		assertEquals("de", loaded.getLanguage());
		assertEquals(45, loaded.getCloseLockedAfterMinutes(),
			"and so does the timeout that bounds how long a LOCKED vault stays decrypted (#242)");
		assertEquals(30, loaded.getAutoLockMinutes(),
			"a configured idle timeout has to survive the round trip, or the setting is a dialog "
				+ "that changes nothing");
		assertEquals(10, loaded.getClipboardClearSeconds(),
			"and so does the clipboard-clear interval (#352)");
		assertFalse(loaded.isTooltipsEnabled(),
			"the chosen tooltips preference did not survive the round trip");
		assertFalse(loaded.isRememberKeyFiles(),
			"the choice not to remember key files did not survive the round trip (#997)");
		assertEquals(MetalThemeChoice.STEEL, loaded.getMetalTheme(),
			"the theme of Metal did not survive the round trip (#1065)");
		assertEquals(InterfaceLanguage.ENGLISH, loaded.getInterfaceLanguage(),
			"the chosen language did not survive the round trip, or the tag of 8.14 won over it "
				+ "(#150)");
	}

	@Test
	@DisplayName("key files are remembered as they always were, also for a settings file that lacks the field")
	void keyFilesAreRememberedByDefault_andForASettingsFileWrittenBefore(
		@TempDir File configurationDirectory) throws Exception
	{
		assertTrue(new MysticCryptSettings().isRememberKeyFiles());
		java.nio.file.Files.writeString(
			new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).toPath(),
			"{\"lookAndFeel\":\"Metal\",\"autoLockMinutes\":7}");

		MysticCryptSettings loaded = MysticCryptSettings.load(configurationDirectory);

		assertEquals("Metal", loaded.getLookAndFeel());
		assertTrue(loaded.isRememberKeyFiles(), "a file without the field keeps today's behaviour");
	}

	@Test
	void loadingFromAnEmptyDirectoryReturnsDefaults(@TempDir File configurationDirectory)
	{
		MysticCryptSettings loaded = MysticCryptSettings.load(configurationDirectory);
		assertEquals("FlatLaf Light", loaded.getLookAndFeel());
		assertEquals("en", loaded.getLanguage());
	}

	/**
	 * The language the General tab stored up to 8.14, which nothing read (#885), is the language
	 * the application speaks now that the setting is back (#150), and a save does not lose it
	 */
	@Test
	void aSettingsFileOfEightFourteen_keepsItsLanguageThroughASave(
		@TempDir File configurationDirectory) throws Exception
	{
		File settingsFile = new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME);
		// the shape 8.14 wrote, with the language its General tab stored
		Files.writeString(settingsFile.toPath(),
			"{ \"lookAndFeel\": \"FlatLaf Dark\", \"language\": \"de\", "
				+ "\"viewMode\": \"APPLICATION_PANEL\" }");

		MysticCryptSettings loaded = MysticCryptSettings.load(configurationDirectory);
		assertEquals("de", loaded.getLanguage(), "the stored language is still readable");
		assertEquals(InterfaceLanguage.GERMAN, loaded.getInterfaceLanguage(),
			"and is the choice it was meant to be");

		loaded.save(configurationDirectory);

		String savedJson = Files.readString(settingsFile.toPath());
		assertTrue(savedJson.contains("\"language\""),
			"a save keeps the language key in the file: " + savedJson);
		assertEquals("de", MysticCryptSettings.load(configurationDirectory).getLanguage(),
			"the language survives the save round trip");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "{ \"language\": \"en\" }", "{ \"interfaceLanguage\": null }",
			"{ \"interfaceLanguage\": \"KLINGON\" }", "{}" })
	@DisplayName("without a choice of the language the application speaks that of the system")
	void withoutAChoice_theLanguageIsThatOfTheSystem(final String json,
		@TempDir File configurationDirectory) throws Exception
	{
		Files.writeString(
			new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).toPath(), json);

		assertEquals(InterfaceLanguage.SYSTEM,
			MysticCryptSettings.load(configurationDirectory).getInterfaceLanguage());
	}

	@ParameterizedTest(name = "a settings file that says {0} for the view mode opens the default view")
	@ValueSource(strings = { "\"viewMode\": null,", "\"viewMode\": \"NO_SUCH_MODE\",", "" })
	@DisplayName("a view mode this version cannot read is the default view, not a crash")
	void aViewModeThisVersionCannotReadIsTheDefaultView(final String viewModeEntry,
		@TempDir File configurationDirectory) throws Exception
	{
		Files.writeString(
			new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).toPath(),
			"{ " + viewModeEntry + " \"lookAndFeel\": \"Metal\", \"language\": \"de\" }");

		MysticCryptSettings loaded = MysticCryptSettings.load(configurationDirectory);

		assertEquals(FrameMode.APPLICATION_PANEL, loaded.getViewMode(),
			"an unreadable view mode has to fall back to the default view");
		assertEquals("Metal", loaded.getLookAndFeel(),
			"the rest of the file has to survive an unreadable view mode");
	}

	/**
	 * A settings file in Windows-1252, a hand edit or another tool's, reads with its umlauts, for
	 * display and for a change, and the next save writes it in UTF-8 (#1081). file-worker 21 reads
	 * strictly, which made the loader for a change refuse it and the loader for display show
	 * defaults.
	 */
	@Test
	@DisplayName("a settings file in Windows-1252 is read with its umlauts, and the next save writes it in UTF-8")
	void aSettingsFileInWindows1252_isReadWithItsUmlauts_andTheNextSaveWritesUtf8(
		@TempDir File configurationDirectory) throws Exception
	{
		File settingsFile = new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME);
		Files.write(settingsFile.toPath(),
			"{ \"lookAndFeel\": \"Metal\", \"language\": \"J\u00fcrgen\" }"
				.getBytes(Charset.forName("windows-1252")));

		MysticCryptSettings forDisplay = MysticCryptSettings.load(configurationDirectory);
		assertEquals("Metal", forDisplay.getLookAndFeel());
		assertEquals("J\u00fcrgen", forDisplay.getLanguage(), "the umlaut is read");
		MysticCryptSettings forAChange = MysticCryptSettings.loadForUpdate(configurationDirectory);
		assertEquals("J\u00fcrgen", forAChange.getLanguage(),
			"a change starts from what the file holds");

		forAChange.save(configurationDirectory);

		String writtenBack = StandardCharsets.UTF_8.newDecoder()
			.decode(ByteBuffer.wrap(Files.readAllBytes(settingsFile.toPath()))).toString();
		assertTrue(writtenBack.contains("J\u00fcrgen"),
			"the next save writes the file in UTF-8: " + writtenBack);
	}

	@Test
	@DisplayName("a settings file that cannot be read is kept aside by the next save, which writes the settings anew")
	void anUnreadableSettingsFile_isKeptAsideByTheNextSave(@TempDir File configurationDirectory)
		throws Exception
	{
		File settingsFile = new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME);
		byte[] broken = "{ \"lookAndFeel\": \"Metal\", ".getBytes(StandardCharsets.UTF_8);
		Files.write(settingsFile.toPath(), broken);
		java.util.List<io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.Notice> told = new java.util.ArrayList<>();
		io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.listen(told::add);
		try
		{
			MysticCryptSettings settings = MysticCryptSettings.load(configurationDirectory);
			assertEquals("FlatLaf Light", settings.getLookAndFeel(), "the defaults are used");
			settings.save(configurationDirectory);
		}
		finally
		{
			io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.listen(null);
		}

		File[] keptAside = configurationDirectory
			.listFiles((directory, name) -> name.startsWith("settings.json.unreadable-"));
		assertEquals(1, keptAside.length, "the old file is kept beside the new one");
		assertTrue(java.util.Arrays.equals(broken, Files.readAllBytes(keptAside[0].toPath())),
			"with its bytes unchanged");
		assertEquals("FlatLaf Light",
			MysticCryptSettings.load(configurationDirectory).getLookAndFeel(),
			"the new file reads back");
		assertEquals(1, told.size(), "the user is told once: " + told);
	}

	@Test
	@DisplayName("key files may be written when there is no settings file or the setting is on, and not when it is off or the file cannot be read")
	void rememberKeyFilesForWriting_failsClosed(@TempDir File configurationDirectory)
		throws Exception
	{
		assertTrue(MysticCryptSettings.rememberKeyFilesForWriting(configurationDirectory));
		MysticCryptSettings settings = new MysticCryptSettings();
		settings.save(configurationDirectory);
		assertTrue(MysticCryptSettings.rememberKeyFilesForWriting(configurationDirectory));
		settings.setRememberKeyFiles(false);
		settings.save(configurationDirectory);
		assertFalse(MysticCryptSettings.rememberKeyFilesForWriting(configurationDirectory));
		java.nio.file.Files.writeString(
			new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).toPath(),
			"{ not json");
		// the notice this publishes is taken here, so it does not wait for the next test's listener
		java.util.List<io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.Notice> told = new java.util.ArrayList<>();
		io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.listen(told::add);
		try
		{
			assertFalse(MysticCryptSettings.rememberKeyFilesForWriting(configurationDirectory),
				"an unreadable settings file may say off, so nothing is written");
		}
		finally
		{
			io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.listen(null);
		}
		assertEquals(1, told.size(), "and the user is told: " + told);
	}

	@Test
	@DisplayName("a settings file that cannot be read keeps key files from being remembered and tells the user once")
	void anUnreadableSettingsFile_keepsKeyFilesFromBeingRemembered_andTellsOnce(
		@TempDir File configurationDirectory) throws Exception
	{
		java.nio.file.Files.writeString(
			new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).toPath(),
			"{ not json");
		java.util.List<io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.Notice> told = new java.util.ArrayList<>();
		io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.listen(told::add);
		try
		{
			assertFalse(MysticCryptSettings.rememberKeyFilesForWriting(configurationDirectory));
			assertFalse(MysticCryptSettings.rememberKeyFilesForWriting(configurationDirectory));
		}
		finally
		{
			io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.listen(null);
		}
		assertEquals(java.util.List.of(
			new io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices.KeyFilesNotRemembered(
				new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME))),
			told, "the user is told once, with the file");
	}
}
