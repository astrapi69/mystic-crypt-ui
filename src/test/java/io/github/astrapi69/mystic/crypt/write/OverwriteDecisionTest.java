/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.write;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.Document;
import javax.swing.text.View;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The display-free half of the overwrite question (#300): whether one has to be asked at all, and
 * in which words.
 */
class OverwriteDecisionTest
{

	@Test
	@DisplayName("a file that is not there needs no question")
	void nothingToReplaceMeansNothingToAsk(@TempDir File directory)
	{
		assertFalse(OverwriteDecision.needsAnAnswer(new File(directory, "not-there.mcrdb")));
		assertFalse(OverwriteDecision.needsAnAnswer(null), "and a missing target is not a target");
	}

	@Test
	@DisplayName("a directory is not something this question can answer")
	void aDirectoryIsNotAFileToReplace(@TempDir File directory)
	{
		assertFalse(OverwriteDecision.needsAnAnswer(directory),
			"asking 'replace this?' about a directory would promise something the writer cannot "
				+ "do, and the write fails for a different reason anyway");
	}

	@Test
	@DisplayName("an existing file is what the question exists for")
	void anExistingFileNeedsAnAnswer(@TempDir File directory) throws Exception
	{
		File target = new File(directory, "already-there.mcrdb");
		Files.writeString(target.toPath(), "somebody's database");

		assertTrue(OverwriteDecision.needsAnAnswer(target));
	}

	@Test
	@DisplayName("the irreplaceable case says what is lost, the derived case does not")
	void theWordsFollowWhatTheFileHolds()
	{
		String vault = OverwriteDecision.messageFor(DataClass.IRREPLACEABLE,
			"somebody-elses.mcrdb");
		String derived = OverwriteDecision.messageFor(DataClass.DERIVED, "download.bin.sha256");

		assertTrue(vault.contains("somebody-elses.mcrdb"), "the file is named, not described");
		assertTrue(vault.contains("nothing can produce it again"),
			"a vault has nothing behind it, and the question has to say so: that is the whole "
				+ "difference between the two halves of the rule");
		assertTrue(derived.contains("download.bin.sha256"), "the derived case names it too");
		assertFalse(derived.contains("nothing can produce it again"),
			"a checksum can be recomputed, and dressing that up as a loss teaches people to click "
				+ "through the warning that matters");
	}

	@Test
	@DisplayName("the title says which decision is being taken")
	void theTitleDistinguishesTheTwoCases()
	{
		assertEquals("Replace this database?", OverwriteDecision.titleFor(DataClass.IRREPLACEABLE));
		assertEquals("Replace this key file?", OverwriteDecision.titleFor(DataClass.PRIVATE_KEY));
		assertEquals("Replace the existing file?", OverwriteDecision.titleFor(DataClass.DERIVED));
	}

	@Test
	@DisplayName("a private key is asked about as irreplaceable, as a key file and not as a database")
	void aPrivateKeyIsIrreplaceable()
	{
		String key = OverwriteDecision.messageFor(DataClass.PRIVATE_KEY, "id_ed25519.pem");

		assertTrue(key.contains("id_ed25519.pem"), "the file is named");
		assertTrue(key.contains("nothing can produce it again"),
			"a private key cannot be made again, any more than a vault (#882)");
		assertTrue(DataClass.PRIVATE_KEY.isIrreplaceable());
		assertTrue(DataClass.IRREPLACEABLE.isIrreplaceable());
		assertFalse(DataClass.DERIVED.isIrreplaceable());
	}

	/**
	 * The key of each text of the question and of the placeholder in a failed save, with what it
	 * says in English and in German
	 */
	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', textBlock = """
		overwrite.title.database           | Replace this database?     | Diese Datenbank ersetzen?
		overwrite.title.key.file           | Replace this key file?     | Diese Schlüsseldatei ersetzen?
		overwrite.title.file               | Replace the existing file? | Die vorhandene Datei ersetzen?
		dialog.save.failed.no.file         | no file is set for this database | für diese Datenbank ist keine Datei festgelegt
		""")
	@DisplayName("every text of the question is in the English and in the German file (#150)")
	void everyText_isInBothBundles(final String key, final String english, final String german)
	{
		assertEquals(english, bundle(Locale.ROOT).getString(key));
		assertEquals(german, bundle(Locale.GERMAN).getString(key));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "overwrite.message", "overwrite.message.irreplaceable" })
	@DisplayName("the question names the file in both languages (#150)")
	void theQuestion_namesTheFileInBothLanguages(final String key)
	{
		for (Locale language : List.of(Locale.ROOT, Locale.GERMAN))
		{
			String question = String.format(bundle(language).getString(key), "100% mine.pem");
			assertTrue(question.contains("'100% mine.pem'"), question);
		}
	}

	/**
	 * Up to 8.18.2 the second name showed a question without the words "already exists" and
	 * "Replace it?" (GHSA-qg44-54rf-54v6)
	 */
	@ParameterizedTest(name = "[{0}]")
	@ValueSource(strings = { "report.asc", "old.asc<br>is no longer needed.<!--.asc",
			"<b>bold</b>.asc", "Tom &amp; Jerry.asc", "a</div><div>Done.</div><div hidden>.asc" })
	@DisplayName("a name made of markup changes no word of the question")
	void aNameMadeOfMarkup_changesNoWordOfTheQuestion(final String name) throws Exception
	{
		assertEquals(List.of("'" + name + "' already exists.", "Replace it?"),
			linesShown(OverwriteDecision.messageFor(DataClass.DERIVED, name)));
		assertEquals(
			List.of("'" + name + "' already exists.",
				"Replacing it destroys what it holds, and nothing can produce it again.",
				"Replace it?"),
			linesShown(OverwriteDecision.messageFor(DataClass.PRIVATE_KEY, name)));
	}

	/** The lines a label shows for a text in markup */
	private static List<String> linesShown(final String message) throws Exception
	{
		Document shown = ((View)new JLabel(message).getClientProperty(BasicHTML.propertyKey))
			.getDocument();
		return shown.getText(0, shown.getLength()).lines().map(String::strip)
			.filter(line -> !line.isEmpty()).toList();
	}

	private static ResourceBundle bundle(final Locale language)
	{
		return ResourceBundle.getBundle("ui.messages", language,
			ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT));
	}
}
