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

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.mystic.crypt.app.file.JsonFileStore;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;

/**
 * What the user was already told about refused plugins, so that the notice at the start
 * ({@link PluginStartNotice}) names each refused zip once and not at every start (the maintainer's
 * decision of 2026-12-28).
 * <p>
 * It is a memo of the application, kept as {@value #JSON_FILENAME} in the configuration directory,
 * and no setting: it holds the name of every refused zip that was told with its SHA-256, so a zip
 * that changed is told again. Where the check took no SHA-256, because the zip cannot be read or
 * shares its name with another one, that reason stands there instead, and {@value #A_FOLDER} for a
 * refused folder: these are told again only when the reason changes. A zip that was loaded or gone
 * in between is new when it is refused again.
 * <p>
 * It only decides what the notice says. What is loaded is decided by the check at the start, which
 * does not read this file, and Settings &gt; Plugins lists every refused plugin each time. A memo
 * that is missing or cannot be read counts as nothing told, so the user is told again.
 */
final class ToldPluginRefusals
{

	/** The name of the file in the configuration directory */
	static final String JSON_FILENAME = "toldPluginRefusals.json";

	/** What stands in place of the SHA-256 for a folder without a verified zip */
	static final String A_FOLDER = "FOLDER";

	private static final Logger LOGGER = Logger.getLogger(ToldPluginRefusals.class.getName());

	/** Per name in the plugins directory the SHA-256 of what was told */
	private Map<String, String> refused = new TreeMap<>();

	/**
	 * Instantiates a new {@link ToldPluginRefusals} of a user who was told nothing yet
	 */
	ToldPluginRefusals()
	{
	}

	/**
	 * What was told so far
	 *
	 * @param configurationDirectory
	 *            the application's configuration directory
	 * @return the memo, empty when there is none or it cannot be read
	 */
	static ToldPluginRefusals load(final File configurationDirectory)
	{
		ToldPluginRefusals told = JsonFileStore
			.read(fileIn(configurationDirectory), ToldPluginRefusals.class)
			.orElseGet(ToldPluginRefusals::new);
		if (told.refused == null)
		{
			told.refused = new TreeMap<>();
		}
		return told;
	}

	/**
	 * The part of the report the user was not told about yet
	 *
	 * @param report
	 *            what the check at the start made of the plugins directory
	 * @return a report of the refused zips and folders that are new or changed, and of nothing else
	 */
	PluginStartReport notYetToldIn(final PluginStartReport report)
	{
		List<ZipStatus> zips = report.refusedZips().stream()
			.filter(status -> isNew(status.zip(), contentOf(status))).toList();
		List<Path> folders = report.refusedDirectories().stream()
			.filter(folder -> isNew(folder, A_FOLDER)).toList();
		return new PluginStartReport(zips, List.of(), folders);
	}

	/**
	 * Forgets what the report does not refuse, or refuses with another content, so that it is told
	 * when it is refused again
	 *
	 * @param report
	 *            what the check at the start made of the plugins directory
	 * @param configurationDirectory
	 *            the application's configuration directory
	 */
	void forgetWhatIsNotRefusedIn(final PluginStartReport report, final File configurationDirectory)
	{
		if (refused.entrySet().retainAll(contentsIn(report).entrySet()))
		{
			writeTo(configurationDirectory);
		}
	}

	/**
	 * Remembers that the user was told about what the report refuses
	 *
	 * @param told
	 *            a report of the refused zips and folders the notice named
	 * @param configurationDirectory
	 *            the application's configuration directory
	 */
	void remember(final PluginStartReport told, final File configurationDirectory)
	{
		refused.putAll(contentsIn(told));
		writeTo(configurationDirectory);
	}

	/** A failure is logged and not thrown: the user is then told once more at the next start */
	private void writeTo(final File configurationDirectory)
	{
		File file = fileIn(configurationDirectory);
		try
		{
			JsonFileStore.write(this, file, ToldPluginRefusals.class);
		}
		catch (IOException notWritten)
		{
			LOGGER.log(Level.WARNING, notWritten,
				() -> file + " could not be written, so the refused plugins are told again at the "
					+ "next start: " + notWritten.getMessage());
		}
	}

	private static Map<String, String> contentsIn(final PluginStartReport report)
	{
		Map<String, String> contents = new TreeMap<>();
		report.refusedZips()
			.forEach(status -> contents.put(nameOf(status.zip()), contentOf(status)));
		report.refusedDirectories().forEach(folder -> contents.put(nameOf(folder), A_FOLDER));
		return contents;
	}

	private boolean isNew(final Path refusedNow, final String content)
	{
		return !content.equals(refused.get(nameOf(refusedNow)));
	}

	private static String contentOf(final ZipStatus status)
	{
		return status.sha256().isEmpty() ? status.reason().name() : status.sha256();
	}

	private static String nameOf(final Path path)
	{
		return path.getFileName().toString();
	}

	private static File fileIn(final File configurationDirectory)
	{
		return new File(configurationDirectory, JSON_FILENAME);
	}
}
