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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Names the zip the build writes for an internal plugin. The name carries the version of the
 * plugin, which stands in one place, {@code plugin.version} in the plugin's
 * {@code plugin.properties} (#1614), so a new version of a plugin changes no test
 */
public final class BuiltPluginZip
{

	private BuiltPluginZip()
	{
	}

	/**
	 * The path of the zip, relative to the repository the tests run in; whether it was built is
	 * {@link TestPrerequisites}' to say
	 *
	 * @param plugin
	 *            the name of the plugin's directory, for example {@code checksum-plugin}
	 * @return the path of the zip
	 */
	public static Path of(final String plugin)
	{
		return Path.of("plugins", plugin, "build", "plugin-dist",
			plugin + "-" + versionOf(plugin) + ".zip");
	}

	/**
	 * The directory pf4j unpacks an installed zip into: its file name without the ending
	 *
	 * @param zip
	 *            the zip of a plugin
	 * @return the name of the directory
	 */
	public static String unpackedNameOf(final Path zip)
	{
		String name = zip.getFileName().toString();
		return name.substring(0, name.length() - ".zip".length());
	}

	/**
	 * The version the plugin's descriptor declares
	 *
	 * @param plugin
	 *            the name of the plugin's directory
	 * @return the version
	 */
	public static String versionOf(final String plugin)
	{
		Path descriptor = Path.of("plugins", plugin, "src/main/resources/plugin.properties");
		Properties properties = new Properties();
		try (InputStream source = Files.newInputStream(descriptor))
		{
			properties.load(source);
		}
		catch (IOException e)
		{
			throw new UncheckedIOException("the descriptor of " + plugin + " cannot be read", e);
		}
		String version = properties.getProperty("plugin.version");
		if (version == null)
		{
			throw new IllegalStateException(descriptor + " declares no plugin.version");
		}
		return version;
	}
}
