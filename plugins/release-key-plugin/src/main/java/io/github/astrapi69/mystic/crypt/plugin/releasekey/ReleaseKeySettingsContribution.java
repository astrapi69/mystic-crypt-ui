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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.net.URI;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The configuration of this plugin: which GnuPG home the status view reads, which certificate in it
 * is the release key, how long before it expires the user is told, and the key servers it is
 * published on. The first two start blank, which means the home gpg itself uses and every
 * certificate of it.
 */
@Extension
public class ReleaseKeySettingsContribution implements PluginSettingsContribution
{

	/** The plugin id, the same one {@code plugin.properties} declares */
	public static final String PLUGIN_ID = "release-key-plugin";

	/** The GnuPG home the status view reads */
	public static final String KEY_GNUPG_HOME = "gnupg.home";

	/** The fingerprint or long key id of the release key */
	public static final String KEY_RELEASE_KEY = "release.key";

	/** How many days before its last day the release key is named after a database was opened */
	public static final String KEY_EXPIRY_WARNING_DAYS = "expiry.warning.days";

	/** Two months: enough to get at the offline media and to publish the renewed key */
	private static final int DEFAULT_EXPIRY_WARNING_DAYS = 60;

	/** The address of the key server that speaks HKP */
	public static final String KEY_HKP_SERVER = "keyserver.hkp";

	/** The address of the key server that confirms each mail address, like keys.openpgp.org */
	public static final String KEY_VKS_SERVER = "keyserver.vks";

	@Override
	public String getPluginId()
	{
		return PLUGIN_ID;
	}

	@Override
	public String getDisplayName()
	{
		return ReleaseKeyMessages.getString("releasekey.menu", "Release Key");
	}

	@Override
	public Map<String, String> getDefaults()
	{
		// a LinkedHashMap: this is also the order the settings dialog shows them in
		Map<String, String> defaults = new LinkedHashMap<>();
		defaults.put(KEY_GNUPG_HOME, "");
		defaults.put(KEY_RELEASE_KEY, "");
		defaults.put(KEY_EXPIRY_WARNING_DAYS, String.valueOf(DEFAULT_EXPIRY_WARNING_DAYS));
		defaults.put(KEY_HKP_SERVER, "https://keyserver.ubuntu.com");
		defaults.put(KEY_VKS_SERVER, "https://keys.openpgp.org");
		return defaults;
	}

	@Override
	public String getDescription(String key)
	{
		return switch (key)
		{
			case KEY_GNUPG_HOME -> ReleaseKeyMessages.getString(
				"releasekey.settings.description.home",
				"the GnuPG home to read; blank for the one gpg uses, GNUPGHOME or ~/.gnupg");
			case KEY_RELEASE_KEY -> ReleaseKeyMessages.getString(
				"releasekey.settings.description.release.key",
				"the fingerprint or long key id of the release key; blank shows every "
					+ "certificate of the home");
			case KEY_EXPIRY_WARNING_DAYS -> ReleaseKeyMessages.getString(
				"releasekey.settings.description.expiry",
				"how many days before the release key expires you are told so after opening a "
					+ "database; 0 for never, and never without a release key above");
			case KEY_HKP_SERVER -> ReleaseKeyMessages.getString(
				"releasekey.settings.description.keyserver.hkp",
				"the key server that hands out a published key at once; blank publishes on none "
					+ "of this kind");
			case KEY_VKS_SERVER -> ReleaseKeyMessages.getString(
				"releasekey.settings.description.keyserver.vks",
				"the key server that sends a mail to each address of a key first, with the "
					+ "interface of keys.openpgp.org; blank publishes on none of this kind");
			default -> null;
		};
	}

	/**
	 * The effective settings of this plugin: what the user configured, with the declared defaults
	 * filling in everything else
	 *
	 * @return the effective settings
	 */
	public static Map<String, String> current()
	{
		return PluginSettingsStore.load(PLUGIN_ID,
			new ReleaseKeySettingsContribution().getDefaults());
	}

	/**
	 * The configured GnuPG home
	 *
	 * @return the home, the one gpg uses when none is configured
	 */
	public static Path gnuPgHome()
	{
		return homeOf(current().get(KEY_GNUPG_HOME));
	}

	/**
	 * The configured release key
	 *
	 * @return its fingerprint or long key id, blank when none is configured
	 */
	public static String releaseKey()
	{
		String releaseKey = current().get(KEY_RELEASE_KEY);
		return releaseKey == null ? "" : releaseKey.trim();
	}

	/**
	 * How many days before and after its last day the release key is named
	 *
	 * @return the configured number, 0 for never, the default for anything that is no such number
	 */
	public static int expiryWarningDays()
	{
		String configured = current().get(KEY_EXPIRY_WARNING_DAYS);
		return configured != null && configured.strip().matches("\\d{1,5}")
			? Integer.parseInt(configured.strip())
			: DEFAULT_EXPIRY_WARNING_DAYS;
	}

	/**
	 * The configured key servers
	 *
	 * @return the servers a public key is published on, empty when no address is configured
	 * @throws IllegalArgumentException
	 *             when an address is none of a key server, with a message that says so
	 */
	static List<KeyServer> keyServers()
	{
		Map<String, String> settings = current();
		return Stream
			.concat(addressIn(settings, KEY_HKP_SERVER).<KeyServer> map(HkpServer::new).stream(),
				addressIn(settings, KEY_VKS_SERVER).<KeyServer> map(VksServer::new).stream())
			.toList();
	}

	private static Optional<URI> addressIn(final Map<String, String> settings, final String key)
	{
		return Optional.ofNullable(settings.get(key)).filter(address -> !address.isBlank())
			.map(KeyServerAddress::of);
	}

	/**
	 * The GnuPG home a configured or typed value stands for
	 *
	 * @param configured
	 *            the value, blank for the home gpg itself uses
	 * @return the home
	 */
	static Path homeOf(final String configured)
	{
		return configured == null || configured.isBlank()
			? GnuPgHome.defaultHome(System.getenv(), System.getProperty("user.home"))
			: Path.of(configured.trim());
	}
}
