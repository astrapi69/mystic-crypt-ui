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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Where the application finds the plugins it ships, and where it unpacks them (#1612) */
class ShippedPluginsTest
{

	@TempDir
	Path directory;

	private Path home;

	private Path jar;

	private String configuredBefore;

	private String homeBefore;

	@BeforeEach
	void installTheApplication() throws Exception
	{
		configuredBefore = System.getProperty(ShippedPlugins.DIRECTORY_PROPERTY);
		homeBefore = System.getProperty("user.home");
		home = Files.createDirectories(directory.resolve("home"));
		Path installation = Files.createDirectories(directory.resolve("installation"));
		jar = Files.writeString(installation.resolve("mystic-crypt-ui.jar"), "the application");
	}

	@AfterEach
	void restoreTheProperties()
	{
		System.setProperty("user.home", homeBefore);
		if (configuredBefore == null)
		{
			System.clearProperty(ShippedPlugins.DIRECTORY_PROPERTY);
		}
		else
		{
			System.setProperty(ShippedPlugins.DIRECTORY_PROPERTY, configuredBefore);
		}
	}

	@ParameterizedTest(name = "property: {0}")
	@NullSource
	@ValueSource(strings = { "", " " })
	@DisplayName("the shipped zips lie in the folder plugins beside the application's jar, and are unpacked into the user's cache")
	void of_folderBesideTheJar_isFound(final String configured) throws Exception
	{
		Path plugins = Files.createDirectories(jar.resolveSibling("plugins"));

		Optional<ShippedPlugins> shipped = ShippedPlugins.of(configured, jar, home);

		assertEquals(Optional.of(new ShippedPlugins(plugins.toAbsolutePath(),
			home.resolve(".cache/mystic-crypt-ui/plugins"))), shipped);
	}

	@Test
	@DisplayName("an installation without the folder ships no plugins, as one whose plugins pack was not selected")
	void of_noFolderBesideTheJar_shipsNothing()
	{
		assertEquals(Optional.empty(), ShippedPlugins.of(null, jar, home));
	}

	@Test
	@DisplayName("a file named plugins beside the jar is no folder of plugins")
	void of_fileInPlaceOfTheFolder_shipsNothing() throws Exception
	{
		Files.writeString(jar.resolveSibling("plugins"), "no folder");

		assertEquals(Optional.empty(), ShippedPlugins.of(null, jar, home));
	}

	@Test
	@DisplayName("an application started from its classes ships nothing, whatever lies beside them")
	void of_classesDirectory_shipsNothing() throws Exception
	{
		Path classes = Files.createDirectories(directory.resolve("build/classes"));
		Files.createDirectories(classes.resolveSibling("plugins"));

		assertEquals(Optional.empty(), ShippedPlugins.of(null, classes, home));
	}

	@Test
	@DisplayName("an application whose file is not known ships nothing")
	void of_unknownApplicationFile_shipsNothing()
	{
		assertEquals(Optional.empty(), ShippedPlugins.of(null, null, home));
	}

	@Test
	@DisplayName("the property names the folder in place of the one beside the jar")
	void of_configuredFolder_comesBeforeTheOneBesideTheJar() throws Exception
	{
		Files.createDirectories(jar.resolveSibling("plugins"));
		Path configured = Files.createDirectories(directory.resolve("configured"));

		assertEquals(Optional.of(configured),
			ShippedPlugins.of(configured.toString(), jar, home).map(ShippedPlugins::zips));
	}

	@Test
	@DisplayName("a configured folder that does not exist ships nothing, and the one beside the jar does not step in")
	void of_configuredFolderThatIsMissing_shipsNothing() throws Exception
	{
		Files.createDirectories(jar.resolveSibling("plugins"));

		assertEquals(Optional.empty(),
			ShippedPlugins.of(directory.resolve("missing").toString(), jar, home));
	}

	@Test
	@DisplayName("the running application reads the property and the user's home, and ships nothing without the property here, where it runs from classes")
	void ofThisApplication_readsThePropertyAndTheHome() throws Exception
	{
		System.clearProperty(ShippedPlugins.DIRECTORY_PROPERTY);
		System.setProperty("user.home", home.toString());
		assertEquals(Optional.empty(), ShippedPlugins.ofThisApplication());

		Path configured = Files.createDirectories(directory.resolve("configured"));
		System.setProperty(ShippedPlugins.DIRECTORY_PROPERTY, configured.toString());

		assertEquals(
			Optional
				.of(new ShippedPlugins(configured, home.resolve(".cache/mystic-crypt-ui/plugins"))),
			ShippedPlugins.ofThisApplication());
	}
}
