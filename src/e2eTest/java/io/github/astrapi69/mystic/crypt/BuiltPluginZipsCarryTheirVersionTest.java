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
package io.github.astrapi69.mystic.crypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.ui.BuiltPluginZip;

/**
 * A plugin's version stands in one place, {@code plugin.version} in its {@code plugin.properties}
 * (#1614), and the zip the build made says the same in its name and in the descriptor it carries.
 * The installer packs the zip by that name, and the application compares the versions the
 * descriptors declare. The zips are the ones {@code make plugins} built; a missing one fails the
 * test
 */
class BuiltPluginZipsCarryTheirVersionTest
{

	@ParameterizedTest(name = "the zip of {0} carries the version of its descriptor, in its name and inside")
	@MethodSource("plugins")
	@DisplayName("the zip of a plugin carries the version of its descriptor, in its name and inside")
	void theZip_carriesTheVersionOfTheDescriptor_inItsNameAndInside(final String plugin)
		throws IOException
	{
		Path zip = BuiltPluginZip.of(plugin);
		assertTrue(Files.isRegularFile(zip), zip + " is not built, run 'make plugins'");

		Properties packed = new Properties();
		try (ZipFile archive = new ZipFile(zip.toFile());
			InputStream descriptor = archive.getInputStream(archive.getEntry("plugin.properties")))
		{
			packed.load(descriptor);
		}

		assertEquals(plugin + "-" + packed.getProperty("plugin.version") + ".zip",
			zip.getFileName().toString());
		assertEquals(BuiltPluginZip.versionOf(plugin), packed.getProperty("plugin.version"));
	}

	static List<String> plugins() throws IOException
	{
		try (Stream<Path> directories = Files.list(Path.of("plugins")))
		{
			List<String> plugins = directories
				.filter(directory -> Files.isRegularFile(directory.resolve("build.gradle")))
				.map(directory -> directory.getFileName().toString()).sorted().toList();
			assertFalse(plugins.isEmpty(), "no plugin build found, so nothing would be checked");
			return plugins;
		}
	}
}
