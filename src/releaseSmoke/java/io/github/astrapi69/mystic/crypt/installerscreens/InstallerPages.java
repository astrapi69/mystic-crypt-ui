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
package io.github.astrapi69.mystic.crypt.installerscreens;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import io.github.astrapi69.mystic.crypt.installerscreens.agent.ScreenLanguage;

/**
 * The pages of the IzPack installer on Linux, as {@code install.xml} declares them, and the file
 * names their screenshots get. The expectation is read from the installer's own description, so a
 * change to the installer (a German language pack, a panel only Windows shows) changes what the run
 * requires and the harness stays as it is.
 */
final class InstallerPages
{

	/** The language selection dialog, which IzPack shows before the first panel. */
	static final String LANGUAGE_DIALOG = "LanguageDialog";

	/**
	 * The dialog the target panel opens when the chosen directory does not exist yet: IzPack's
	 * {@code PathInputPanel.checkCreateDirectory} asks "the directory will be created" unless the
	 * panel's configuration option {@code ShowCreateDirectoryMessage} is {@code false}.
	 */
	static final String CREATE_DIRECTORY_DIALOG = "TargetPanel-createdir";

	private static final String TARGET_PANEL = "TargetPanel";

	private InstallerPages()
	{
	}

	/**
	 * The screenshot files a complete run on Linux writes, in the order the pages appear
	 *
	 * @param installXml
	 *            the installer description, {@code src/main/izpack/install.xml}
	 * @return the file names, numbered from 01
	 * @throws IOException
	 *             if the file cannot be read or parsed, or declares a panel whose condition cannot
	 *             be decided here
	 */
	static List<String> expectedFileNames(final Path installXml) throws IOException
	{
		return expectedFileNames(installXml, ScreenLanguage.of("eng"));
	}

	/**
	 * The screenshot files a complete run on Linux writes in a language, in the order the pages
	 * appear
	 *
	 * @param installXml
	 *            the installer description, {@code src/main/izpack/install.xml}
	 * @param language
	 *            the language the run walks the installer in
	 * @return the file names, numbered from 01, with the language in front unless it is English
	 * @throws IOException
	 *             if the file cannot be read or parsed, declares a panel whose condition cannot be
	 *             decided here, or has no language pack of the language
	 */
	static List<String> expectedFileNames(final Path installXml, final ScreenLanguage language)
		throws IOException
	{
		InstallDescription description = InstallDescription.read(installXml);
		if (!description.hasLanguagePack(language.iso3()))
		{
			throw new IOException(installXml + " has no language pack " + language.iso3()
				+ ", so the installer cannot be walked in that language");
		}
		List<String> pages = new ArrayList<>();
		if (description.languagePackCount() > 1)
		{
			pages.add(LANGUAGE_DIALOG);
		}
		for (InstallDescription.Panel panel : description.panels())
		{
			if (!panel.runsOnLinux())
			{
				continue;
			}
			pages.add(panel.name());
			if (TARGET_PANEL.equals(panel.name()))
			{
				pages.add(CREATE_DIRECTORY_DIALOG);
			}
		}
		List<String> fileNames = new ArrayList<>();
		for (int index = 0; index < pages.size(); index++)
		{
			fileNames.add(language.fileName(index + 1, pages.get(index)));
		}
		return fileNames;
	}

	/**
	 * The file name of a page's screenshot
	 *
	 * @param number
	 *            the position of the page, from 1
	 * @param page
	 *            the page's name
	 * @return {@code NN-page.png}
	 */
	static String fileName(final int number, final String page)
	{
		return ScreenLanguage.of("eng").fileName(number, page);
	}

	/**
	 * The page a screenshot file belongs to
	 *
	 * @param fileName
	 *            a name made by {@link #fileName(int, String)}
	 * @return the page's name
	 */
	static String pageOf(final String fileName)
	{
		return ScreenLanguage.pageOf(fileName);
	}

	/**
	 * Compares what the run was to capture with what the agent reported
	 *
	 * @param expected
	 *            the file names of {@link #expectedFileNames(Path)}
	 * @param reported
	 *            the file names the agent captured, in its order
	 * @return what differs, or an empty string when both lists are the same
	 */
	static String difference(final List<String> expected, final List<String> reported)
	{
		if (expected.equals(reported))
		{
			return "";
		}
		List<String> missing = new ArrayList<>(expected);
		missing.removeAll(reported);
		List<String> unexpected = new ArrayList<>(reported);
		unexpected.removeAll(expected);
		return "expected " + expected.size() + " pages " + expected + ", captured "
			+ reported.size() + " " + reported + "; missing " + missing + ", unexpected "
			+ unexpected;
	}
}
