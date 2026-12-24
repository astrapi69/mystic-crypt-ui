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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The keys the host trusts to sign plugin zips (#1093): the embedded ones, and what a development
 * build adds through {@link PluginTrustContribution}. A release build has the embedded keys alone.
 * <p>
 * The embedded set is empty until the certificate of the plugin signing subkey is embedded, which
 * is the maintainer's step; with the empty set a check trusts nothing.
 */
public final class PluginTrust
{

	/** The keys embedded in the host: none until the maintainer's certificate is embedded */
	public static final PluginTrustSet EMBEDDED = PluginTrustSet.EMPTY;

	private static final Logger LOGGER = Logger.getLogger(PluginTrust.class.getName());

	private PluginTrust()
	{
	}

	/**
	 * The trust set of this host for the given plugins directory: the embedded keys, then the keys
	 * of every contribution the class path offers
	 *
	 * @param pluginsDirectory
	 *            the plugins directory to load from
	 * @return the keys to trust
	 */
	public static PluginTrustSet forHost(final Path pluginsDirectory)
	{
		return forHost(pluginsDirectory, PluginTrust.class.getClassLoader());
	}

	/**
	 * The trust set for the given plugins directory, with the contributions found through the given
	 * class loader
	 *
	 * @param pluginsDirectory
	 *            the plugins directory to load from
	 * @param loader
	 *            where to look for contributions
	 * @return the keys to trust
	 */
	static PluginTrustSet forHost(final Path pluginsDirectory, final ClassLoader loader)
	{
		List<PluginTrustContribution> contributions = new ArrayList<>();
		try
		{
			ServiceLoader.load(PluginTrustContribution.class, loader).forEach(contributions::add);
		}
		catch (ServiceConfigurationError broken)
		{
			LOGGER.log(Level.WARNING, broken,
				() -> "a plugin trust contribution cannot be loaded and adds no key: "
					+ broken.getMessage());
		}
		return combined(EMBEDDED, contributions, pluginsDirectory);
	}

	/**
	 * The given keys followed by what each contribution adds; a contribution that fails adds
	 * nothing, since fewer trusted keys is the cautious answer
	 *
	 * @param embedded
	 *            the keys that come first
	 * @param contributions
	 *            the contributions to ask
	 * @param pluginsDirectory
	 *            the plugins directory to load from
	 * @return the keys to trust
	 */
	static PluginTrustSet combined(final PluginTrustSet embedded,
		final List<PluginTrustContribution> contributions, final Path pluginsDirectory)
	{
		List<PluginTrustSet.Key> keys = new ArrayList<>(embedded.keys());
		for (PluginTrustContribution contribution : contributions)
		{
			try
			{
				keys.addAll(contribution.trustFor(pluginsDirectory).keys());
			}
			catch (RuntimeException failed)
			{
				LOGGER.log(Level.WARNING, failed, () -> contribution.getClass().getName()
					+ " failed and adds no plugin key: " + failed.getMessage());
			}
		}
		return new PluginTrustSet(keys);
	}

	/**
	 * The configuration directory that belongs to a plugins directory: the one place the consent
	 * record and the development trust file are read from, for the window and the command line
	 *
	 * @param pluginsDirectory
	 *            the plugins directory
	 * @return the directory the plugins directory lies in
	 */
	public static Path configurationDirectoryOf(final Path pluginsDirectory)
	{
		Path absolute = pluginsDirectory.toAbsolutePath().normalize();
		Path parent = absolute.getParent();
		return parent == null ? absolute : parent;
	}
}
