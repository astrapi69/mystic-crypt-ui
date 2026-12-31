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
package io.github.astrapi69.mystic.crypt.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNoticeContribution;
import lombok.extern.java.Log;

/**
 * What the plugins say without being asked (#642), without what the user dismissed since the
 * application started. A plugin that fails says nothing, and the others are still heard.
 */
@Log
public final class PluginNotices
{

	/**
	 * A plugin that is asked
	 *
	 * @param pluginId
	 *            the id of the plugin, which a line of the log names
	 * @param contribution
	 *            what it answers with
	 */
	public record Source(String pluginId, PluginNoticeContribution contribution) {
	}

	/** The texts of the dismissed notices, never written to a file */
	private final Set<String> dismissed = ConcurrentHashMap.newKeySet();

	/**
	 * Asks the plugins
	 *
	 * @param sources
	 *            the plugins, in the order their notices are shown in
	 * @param hostWindow
	 *            the application's window, for the actions of the notices
	 * @return the notices that were not dismissed
	 */
	public List<PluginNotice> askedOf(final List<Source> sources, final HostWindow hostWindow)
	{
		List<PluginNotice> notices = new ArrayList<>();
		for (Source source : sources)
		{
			answerOf(source, hostWindow).stream()
				.filter(notice -> !dismissed.contains(notice.text())).forEach(notices::add);
		}
		return notices;
	}

	private static List<PluginNotice> answerOf(final Source source, final HostWindow hostWindow)
	{
		try
		{
			return List.copyOf(source.contribution().noticesFor(hostWindow));
		}
		catch (RuntimeException | LinkageError failed)
		{
			log.log(Level.WARNING, "The notices of " + source.pluginId() + " are left out", failed);
			return List.of();
		}
	}

	/**
	 * Leaves a notice out from now on, for as long as the application runs and the plugin says the
	 * same
	 *
	 * @param notice
	 *            the notice the user dismissed
	 */
	public void dismiss(final PluginNotice notice)
	{
		dismissed.add(notice.text());
	}
}
