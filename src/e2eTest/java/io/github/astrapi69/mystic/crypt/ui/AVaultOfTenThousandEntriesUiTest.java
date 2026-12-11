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
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JTextComponentFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.app.file.xml.SampleVaults;
import io.github.astrapi69.mystic.crypt.app.file.xml.TenThousandEntries;

/**
 * A vault of 10,000 entries in the window (#1112): the vault the unit test
 * {@code AVaultOfTenThousandEntriesTest} saves and opens below the window, here signed in to,
 * searched from the toolbar, one entry changed in its edit dialog and the vault saved from the
 * menu. The file is then read back through the application's own sign-in path: the changed entry
 * comes back changed and every other entry as it was.
 * <p>
 * The times of the four steps are printed as one {@code MEASURED #1112 window} line, which the
 * result file of this class keeps. They are not asserted: the steps wait for the window, which the
 * machine's load decides, and the unit test asserts the limits of the steps below the window.
 * <p>
 * It runs in the release gate and by hand, not in every end-to-end run (the maintainer's decision
 * of 2026-12-10): its tag is left out of the end-to-end suite unless the build is given
 * {@code -PreleaseGate} (gradle/testing.gradle).
 */
@Tag("release-gate")
class AVaultOfTenThousandEntriesUiTest extends AbstractUiTest
{

	/** The name of the toolbar's search field */
	private static final String TOOLBAR_SEARCH = "global.toolbar.menu.file.search.database";

	@Test
	@DisplayName("a vault of 10,000 entries is signed in to, searched from the toolbar, one entry changed and saved from the menu, and read back")
	void isSearchedChangedAndSavedInTheWindow() throws Exception
	{
		char[] masterPassword = TestPasswords.throwawayChars();
		String termOfTheLastEntry = "needle-" + UUID.randomUUID();
		String lastTitle = TenThousandEntries.titleOf(TenThousandEntries.ENTRIES);
		String changedTitle = lastTitle + " changed in the window";
		Written written = write(masterPassword, termOfTheLastEntry);

		long started = System.nanoTime();
		ApplicationSteps application = signInWithExistingDatabase(written.vault(),
			new String(masterPassword));
		FrameFixture frame = application.showMainFrame();
		Duration signIn = since(started);

		started = System.nanoTime();
		JTextComponentFixture searchField = frame.textBox(TOOLBAR_SEARCH);
		GuiActionRunner.execute(() -> searchField.target().setText(termOfTheLastEntry));
		robot.waitForIdle();
		Duration search = since(started);
		assertEquals(TenThousandEntries.nameOfGroup(TenThousandEntries.GROUPS),
			application.selectedTreeNodeName(),
			"the toolbar search selects the group of the one entry that holds the term");

		started = System.nanoTime();
		application.selectEntryRowByTitle(frame, lastTitle);
		application.openTheEditDialog(frame).typeTitle(changedTitle).ok();
		Duration change = since(started);

		started = System.nanoTime();
		application.saveDatabase();
		Duration save = since(started);

		List<String> readBack = SampleVaults
			.entryLines(SampleVaults.open(written.vault(), masterPassword));

		System.out.println("MEASURED #1112 window entries=" + written.lines().size() + " file="
			+ written.vault().length() + " bytes | sign-in to the main window " + signIn.toMillis()
			+ " ms | toolbar search to the selected group " + search.toMillis()
			+ " ms | select, edit and close the entry " + change.toMillis()
			+ " ms | save from the menu " + save.toMillis() + " ms");

		assertIterableEquals(withTitleChanged(written.lines(), lastTitle, changedTitle), readBack,
			"the changed entry comes back changed, every other entry as it was");
	}

	/**
	 * Builds the vault and saves it through the application's own save path. The model stays in
	 * here, so that the application signs in to the file and not to a vault this test still holds
	 */
	private Written write(final char[] masterPassword, final String termOfTheLastEntry)
	{
		ApplicationModelBean model = TenThousandEntries.model(termOfTheLastEntry);
		List<String> lines = SampleVaults.entryLines(model);
		File vault = SampleVaults.save(model, tempHome, masterPassword);
		return new Written(vault, lines);
	}

	/**
	 * The lines the vault holds once the entry with the given title has the new one, sorted as
	 * {@link SampleVaults#entryLines} sorts them
	 */
	private static List<String> withTitleChanged(final List<String> lines, final String title,
		final String newTitle)
	{
		String before = " title=" + title + " userName=";
		String after = " title=" + newTitle + " userName=";
		assertEquals(1, lines.stream().filter(line -> line.contains(before)).count(),
			"exactly one entry has the title " + title);
		return lines.stream().map(line -> line.replace(before, after)).sorted().toList();
	}

	private static Duration since(final long started)
	{
		return Duration.ofNanos(System.nanoTime() - started);
	}

	private record Written(File vault, List<String> lines) {
	}
}
