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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;
import io.github.astrapi69.mystic.crypt.settings.PluginsSettingsPanel.PluginTableModel;

/**
 * The notice the user gets at the start when the check refused a plugin zip or a plugin folder
 * (#1093): the names and the reasons, so that a plugin whose menu is missing is not a silent loss.
 * The window shows it once the main window stands, and names each refused plugin only once
 * ({@link ToldPluginRefusals}); Settings > Plugins keeps the full list.
 */
public final class PluginStartNotice
{

	/** How many refused plugins the notice names before it counts the rest */
	private static final int MAXIMUM_NAMED = 10;

	private PluginStartNotice()
	{
	}

	/**
	 * The title of the notice's dialog
	 *
	 * @return the localized title
	 */
	public static String title()
	{
		return Messages.getString("settings.plugins.start.notice.title", "Plugins not loaded");
	}

	/**
	 * Tells the user which refused zips and folders are new or changed since they were told last
	 * ({@link ToldPluginRefusals}). They count as told only once the user has closed the notice,
	 * and only those it named: the ones it counted are named at the next start
	 *
	 * @param report
	 *            what the check at the start made of the plugins directory
	 * @param configurationDirectory
	 *            the application's configuration directory
	 * @param dialog
	 *            shows the text and answers whether the user closed it; not asked when there is
	 *            nothing new
	 */
	public static void tell(final PluginStartReport report, final File configurationDirectory,
		final Predicate<String> dialog)
	{
		ToldPluginRefusals told = ToldPluginRefusals.load(configurationDirectory);
		told.forgetWhatIsNotRefusedIn(report, configurationDirectory);
		PluginStartReport news = told.notYetToldIn(report);
		textOf(news).filter(dialog)
			.ifPresent(text -> told.remember(namedOf(news), configurationDirectory));
	}

	private static PluginStartReport namedOf(final PluginStartReport report)
	{
		List<ZipStatus> zips = report.refusedZips().stream().limit(MAXIMUM_NAMED).toList();
		List<Path> folders = report.refusedDirectories().stream().limit(MAXIMUM_NAMED - zips.size())
			.toList();
		return new PluginStartReport(zips, List.of(), folders);
	}

	/**
	 * The text of the notice for what the check refused
	 *
	 * @param report
	 *            what the check at the start made of the plugins directory
	 * @return the text, empty when nothing was refused
	 */
	public static Optional<String> textOf(final PluginStartReport report)
	{
		List<String> lines = new ArrayList<>();
		for (ZipStatus status : report.refusedZips())
		{
			lines.add(
				status.zip().getFileName() + ": " + PluginTableModel.reasonText(status.reason()));
		}
		for (Path directory : report.refusedDirectories())
		{
			lines.add(directory.getFileName() + ": " + Messages
				.getString("settings.plugins.refused.directory", "folder without a verified zip"));
		}
		if (lines.isEmpty())
		{
			return Optional.empty();
		}
		StringBuilder text = new StringBuilder(
			Messages.getString("settings.plugins.start.notice.intro",
				"The check of the plugin signatures refused these plugins, so they are not loaded "
					+ "and their menus are missing. You are told once per plugin; Settings > "
					+ "Plugins lists every refused one with its reason."));
		text.append("\n");
		for (String line : lines.subList(0, Math.min(MAXIMUM_NAMED, lines.size())))
		{
			text.append("\n").append(line);
		}
		if (lines.size() > MAXIMUM_NAMED)
		{
			text.append("\n")
				.append(String.format(
					Messages.getString("settings.plugins.start.notice.more", "and %d more"),
					lines.size() - MAXIMUM_NAMED));
		}
		return Optional.of(text.toString());
	}
}
