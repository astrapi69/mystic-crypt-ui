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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
 * The embedded key is the maintainer's release key, its certificate as keys.openpgp.org publishes
 * it, with its plugin signing subkey pinned: a zip counts as signed by the maintainer only when
 * that subkey made its signature, not the release subkey that signs the installer and not the
 * primary key. Should the certificate be missing from the application or empty, the embedded set is
 * empty; should it be there but not a certificate, the set holds it and every check refuses the zip
 * as one that cannot be checked. Either way a check trusts nothing.
 */
public final class PluginTrust
{

	private static final Logger LOGGER = Logger.getLogger(PluginTrust.class.getName());

	/**
	 * The fingerprint of the plugin signing subkey of the release key, made on 2026-12-23 and
	 * expiring on 2028-12-22. {@code plugin_subkey} in {@code scripts/verify-installer.sh} pins the
	 * same subkey for the release; a new plugin subkey changes both, and the certificate, in one
	 * change
	 */
	static final String PLUGIN_SIGNING_SUBKEY = "1FE473B1B777570A73CA8C3722E9BA0CD1F35C4D";

	/**
	 * The class path resource that holds the release key's certificate with the plugin signing
	 * subkey, byte for byte as keys.openpgp.org served it on 2026-12-23
	 */
	static final String EMBEDDED_CERTIFICATE = "plugin-trust/release-key.asc";

	/**
	 * The keys embedded in the host: the release key's certificate with its plugin signing subkey
	 * pinned, or none when that certificate is missing or empty
	 */
	public static final PluginTrustSet EMBEDDED = embeddedFrom(PluginTrust.class.getClassLoader());

	private PluginTrust()
	{
	}

	/**
	 * The embedded keys as the given class loader finds the certificate; an empty set, and a logged
	 * error, when it is missing, empty or cannot be read from the class path, since trusting
	 * nothing is the cautious answer. Its content is not parsed here: a certificate the library
	 * cannot read makes every check refuse the zip as one that cannot be checked
	 *
	 * @param loader
	 *            where to look for {@link #EMBEDDED_CERTIFICATE}
	 * @return the embedded keys, or none
	 */
	static PluginTrustSet embeddedFrom(final ClassLoader loader)
	{
		try (InputStream certificate = loader.getResourceAsStream(EMBEDDED_CERTIFICATE))
		{
			if (certificate == null)
			{
				LOGGER.severe(() -> "the certificate " + EMBEDDED_CERTIFICATE
					+ " is missing from the application, so no plugin zip counts as signed by the maintainer");
				return PluginTrustSet.EMPTY;
			}
			return PluginTrustSet.of(new PluginTrustSet.Key(
				new String(certificate.readAllBytes(), StandardCharsets.US_ASCII),
				PLUGIN_SIGNING_SUBKEY));
		}
		catch (IOException | IllegalArgumentException unreadable)
		{
			LOGGER.log(Level.SEVERE, unreadable,
				() -> "the certificate " + EMBEDDED_CERTIFICATE
					+ " cannot be read, so no plugin zip counts as signed by the maintainer: "
					+ unreadable.getMessage());
			return PluginTrustSet.EMPTY;
		}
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
