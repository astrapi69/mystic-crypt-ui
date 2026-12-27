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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JComboBoxFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.StartupSignal;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;

/**
 * The language of the application, chosen in the General tab of the settings and spoken from the
 * next start on (#150). Up to 8.14 the tab stored a choice nothing read (#885), so what a settings
 * file of that time holds is part of this test: "de" was somebody's choice, "en" stood in every
 * file and says nothing. Every start is a JVM of its own on the same {@code user.home}
 */
class TheChosenLanguageUiTest extends AbstractUiTest
{

	private static final long PROBE_TIMEOUT_SECONDS = 150;

	private static final String GERMAN = "Anmeldedaten eingeben / Abbrechen";

	private static final String ENGLISH = "Enter your credentials / Cancel";

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@Test
	@DisplayName("Deutsch chosen in the settings is the language of the next start, and the system's language is what is chosen before")
	void theLanguageChosenInTheSettings_isSpokenFromTheNextStartOn() throws Exception
	{
		File databaseFile = new File(tempHome, "language-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		DialogFixture settings = application.openSettingsDialog();
		application.selectSettingsTab(settings, "General");
		JComboBoxFixture languages = settings.comboBox("cmbLanguage");

		assertEquals(List.of("System language", "English", "Deutsch"),
			List.of(languages.contents()));
		assertEquals("System language", languages.selectedItem());
		languages.selectItem("Deutsch");
		robot.waitForIdle();
		settings.button("btnCloseSettings").click();
		robot.waitForIdle();

		assertEquals(GERMAN, textsOfAStart("en", "US"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("what a settings file says about the language")
	@CsvSource(delimiter = '|', quoteCharacter = '`', value = {
			"a German choice of 8.14 on an English system | {\"language\":\"de\"} | en | US | "
				+ GERMAN,
			"the en every file up to 8.18 has, on a German system | {\"language\":\"en\"} | de | DE | "
				+ GERMAN,
			"English chosen on a German system | {\"interfaceLanguage\":\"ENGLISH\"} | de | DE | "
				+ ENGLISH,
			"the system's language chosen on a German system | {\"interfaceLanguage\":\"SYSTEM\"} | de | DE | "
				+ GERMAN,
			"a language this version does not know | {\"interfaceLanguage\":\"KLINGON\"} | en | US | "
				+ ENGLISH })
	void aStart_speaksWhatTheSettingsFileSays(final String name, final String json,
		final String systemLanguage, final String systemCountry, final String expected)
		throws Exception
	{
		File configurationDirectory = new File(tempHome, ".config/mystic-crypt-ui");
		Files.createDirectories(configurationDirectory.toPath());
		Files.writeString(
			new File(configurationDirectory, MysticCryptSettings.JSON_FILENAME).toPath(), json);

		assertEquals(expected, textsOfAStart(systemLanguage, systemCountry), name);
	}

	/** Starts the application on a system of the given language and gives what it shows */
	private String textsOfAStart(final String language, final String country) throws Exception
	{
		File outputFile = new File(tempHome, "language-probe-output.txt");
		Process process = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-cp",
			System.getProperty("java.class.path"), "-Duser.home=" + tempHome.getAbsolutePath(),
			"-Djava.io.tmpdir=" + System.getProperty("java.io.tmpdir"),
			"-Dstdout.encoding=" + StandardCharsets.UTF_8, "-D" + StartupSignal.PROPERTY + "=true",
			"-Duser.language=" + language, "-Duser.country=" + country,
			StartedLanguageProbe.class.getName()).redirectErrorStream(true)
				.redirectOutput(outputFile).start();
		boolean finished = process.waitFor(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		if (!finished)
		{
			process.destroyForcibly();
		}
		String output = Files.readString(outputFile.toPath());
		assertTrue(finished,
			"the probe did not finish in " + PROBE_TIMEOUT_SECONDS + " s: " + output);
		assertEquals(0, process.exitValue(), "the probe failed: " + output);
		return output.lines().filter(line -> line.startsWith(StartedLanguageProbe.OUTPUT_PREFIX))
			.map(line -> line.substring(StartedLanguageProbe.OUTPUT_PREFIX.length())).findFirst()
			.orElseThrow(() -> new IllegalStateException("the probe printed no texts: " + output));
	}
}
