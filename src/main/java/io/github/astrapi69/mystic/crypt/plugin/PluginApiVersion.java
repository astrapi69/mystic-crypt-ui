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
import java.io.UncheckedIOException;
import java.util.Properties;

import org.pf4j.DefaultVersionManager;
import org.pf4j.VersionManager;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * The version of the plugin API this application brings, and whether a plugin is made for it
 * (#1092). A plugin states in {@code plugin.requires} of its descriptor which versions of the API
 * it works with, usually {@code ^1.0.0}: everything up to the next major version, where a type or a
 * method it uses may be gone
 */
public final class PluginApiVersion
{

	/** What the plugin API's own artifact says about itself, written by its build */
	private static final String RESOURCE = "/pluginapi/version.properties";

	private static final String OF_THIS_APPLICATION = readFromTheApi();

	private static final VersionManager VERSIONS = new DefaultVersionManager();

	private PluginApiVersion()
	{
	}

	/**
	 * The version of the plugin API this application brings
	 *
	 * @return the version, by Semantic Versioning
	 */
	public static String ofThisApplication()
	{
		return OF_THIS_APPLICATION;
	}

	/**
	 * Whether a plugin works with a version of the plugin API. The rule is pf4j's, which the plugin
	 * manager applies as well: a plugin that states nothing works with every version, and a bare
	 * {@code 1.2.0} stands for {@code >=1.2.0}. What is no range fits no version, since then
	 * nothing says that the plugin works
	 *
	 * @param requires
	 *            what the plugin's descriptor states
	 * @param apiVersion
	 *            the version of the plugin API
	 * @return true when the version is in the range
	 */
	static boolean isIn(final String requires, final String apiVersion)
	{
		String range = requires.strip();
		try
		{
			return VERSIONS.checkVersionConstraint(apiVersion,
				range.matches("\\d+\\.\\d+\\.\\d+") ? ">=" + range : range);
		}
		catch (RuntimeException noRange)
		{
			return false;
		}
	}

	private static String readFromTheApi()
	{
		Properties properties = new Properties();
		try (InputStream source = PluginMenuContribution.class.getResourceAsStream(RESOURCE))
		{
			if (source != null)
			{
				properties.load(source);
			}
		}
		catch (IOException unreadable)
		{
			throw new UncheckedIOException(RESOURCE + " cannot be read", unreadable);
		}
		String version = properties.getProperty("version");
		if (version == null)
		{
			throw new IllegalStateException(
				RESOURCE + " names no version, so no plugin could be checked against it");
		}
		return version;
	}
}
