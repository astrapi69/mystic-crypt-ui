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

import java.net.URISyntaxException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;

/**
 * The plugins that come with the application (#1612): the installer puts their signed zips into the
 * folder {@value #FOLDER_NAME} beside the application's jar, and the application only reads them
 * there. So they are gone when the application is gone, and not when somebody deletes the settings
 * folder, and every user of the computer has them.
 * <p>
 * The installation folder may not be writable, so the zips are unpacked into a cache folder in the
 * user's home directory. The application makes it again whenever it is missing and removes from it
 * what belongs to no shipped zip. It is derived from {@code user.home}, as the configuration folder
 * is, so a start with a home directory of its own stays in that directory.
 *
 * @param zips
 *            the folder of the shipped zips, which is never written to
 * @param unpacked
 *            the folder they are unpacked into, which holds nothing else
 */
public record ShippedPlugins(Path zips, Path unpacked) {

	/**
	 * System property that names the folder of the shipped zips in place of the one beside the
	 * application's jar; {@code make run} sets it, since a development build is not installed
	 */
	public static final String DIRECTORY_PROPERTY = "mystic.crypt.ui.shipped.plugins.dir";

	/** The name of the folder beside the application's jar */
	static final String FOLDER_NAME = "plugins";

	private static final Logger LOGGER = Logger.getLogger(ShippedPlugins.class.getName());

	/**
	 * Instantiates a new {@link ShippedPlugins}
	 *
	 * @param zips
	 *            the folder of the shipped zips
	 * @param unpacked
	 *            the folder they are unpacked into
	 */
	public ShippedPlugins {
		Objects.requireNonNull(zips, "zips");
		Objects.requireNonNull(unpacked, "unpacked");
	}

	/**
	 * The shipped plugins of the running application
	 *
	 * @return empty when the application was not started from an installation that holds any: from
	 *         classes, from a jar that stands alone, or from an installation without the plugins
	 */
	public static Optional<ShippedPlugins> ofThisApplication()
	{
		return of(System.getProperty(DIRECTORY_PROPERTY), applicationFile(),
			Path.of(System.getProperty("user.home")));
	}

	/**
	 * The shipped plugins of an application file
	 *
	 * @param configured
	 *            the folder of the zips the property names, null or blank for none
	 * @param applicationFile
	 *            what the application's classes were loaded from, null when that is not known
	 * @param home
	 *            the user's home directory
	 * @return empty when there is no such folder
	 */
	static Optional<ShippedPlugins> of(final String configured, final Path applicationFile,
		final Path home)
	{
		return zipsFolder(configured, applicationFile).filter(Files::isDirectory)
			.map(zips -> new ShippedPlugins(zips, home.resolve(".cache")
				.resolve(MysticCryptApplicationFrame.APPLICATION_NAME).resolve(FOLDER_NAME)));
	}

	private static Optional<Path> zipsFolder(final String configured, final Path applicationFile)
	{
		if (configured != null && !configured.isBlank())
		{
			return Optional.of(Path.of(configured));
		}
		return Optional.ofNullable(applicationFile).filter(Files::isRegularFile)
			.map(jar -> jar.toAbsolutePath().resolveSibling(FOLDER_NAME));
	}

	/** The jar the application runs from, or the directory of its classes; null when not known */
	private static Path applicationFile()
	{
		CodeSource source = ShippedPlugins.class.getProtectionDomain().getCodeSource();
		if (source == null || source.getLocation() == null)
		{
			return null;
		}
		try
		{
			return Path.of(source.getLocation().toURI());
		}
		catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException noFile)
		{
			LOGGER.log(Level.WARNING, noFile, () -> "the application was loaded from "
				+ source.getLocation() + ", which is no file, so it finds no shipped plugins");
			return null;
		}
	}
}
