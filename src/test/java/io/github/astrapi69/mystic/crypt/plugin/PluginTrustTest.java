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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentTrustFile;

/**
 * How the host puts its trust set together (#1093): the embedded keys, and what a development build
 * adds from the trust file beside the plugins directory. A build whose jar holds no development
 * class gets nothing from the file, whatever the file says
 */
class PluginTrustTest
{

	@TempDir
	Path configurationDirectory;

	@Test
	@DisplayName("a development build adds the keys of the trust file beside the plugins directory")
	void forHost_developmentBuild_addsTheKeysOfTheTrustFile() throws Exception
	{
		PluginTrustSet.Key key = DevelopmentPluginSigner.withNewKey().trustedKey();
		DevelopmentTrustFile.write(configurationDirectory, List.of(key));

		PluginTrustSet trust = PluginTrust.forHost(configurationDirectory.resolve("plugins"));

		assertTrue(trust.keys().containsAll(List.of(key)), "the development key is trusted");
	}

	@Test
	@DisplayName("a development build without a trust file trusts nothing beyond the embedded keys")
	void forHost_noTrustFile_addsNothing()
	{
		PluginTrustSet trust = PluginTrust.forHost(configurationDirectory.resolve("plugins"));

		assertEquals(PluginTrust.EMBEDDED, trust);
	}

	@Test
	@DisplayName("a damaged trust file adds nothing")
	void forHost_damagedTrustFile_addsNothing() throws Exception
	{
		Files.writeString(configurationDirectory.resolve(DevelopmentTrustFile.FILE_NAME),
			"garbage\n", StandardCharsets.US_ASCII);

		PluginTrustSet trust = PluginTrust.forHost(configurationDirectory.resolve("plugins"));

		assertEquals(PluginTrust.EMBEDDED, trust);
	}

	@Test
	@DisplayName("a build whose class path holds no development class trusts the embedded keys alone, though the trust file is there")
	void forHost_releaseBuild_ignoresTheTrustFile() throws Exception
	{
		DevelopmentTrustFile.write(configurationDirectory,
			List.of(DevelopmentPluginSigner.withNewKey().trustedKey()));

		try (URLClassLoader withoutDevelopmentClasses = new URLClassLoader(new URL[0], null))
		{
			PluginTrustSet trust = PluginTrust.forHost(configurationDirectory.resolve("plugins"),
				withoutDevelopmentClasses);

			assertEquals(PluginTrust.EMBEDDED, trust);
		}
	}

	@Test
	@DisplayName("a contribution that fails adds nothing, and the others still count")
	void forHost_failingContribution_addsNothing() throws IOException
	{
		PluginTrustSet.Key key = DevelopmentPluginSigner.withNewKey().trustedKey();

		PluginTrustSet trust = PluginTrust.combined(PluginTrust.EMBEDDED, List.of(directory -> {
			throw new IllegalStateException("broken contribution");
		}, directory -> PluginTrustSet.of(key)), configurationDirectory);

		List<PluginTrustSet.Key> expected = new ArrayList<>(PluginTrust.EMBEDDED.keys());
		expected.add(key);
		assertEquals(expected, trust.keys());
	}

	@Test
	@DisplayName("the configuration directory of a plugins directory is the directory it lies in")
	void configurationDirectoryOf_pluginsDirectory_isItsParent()
	{
		assertEquals(configurationDirectory,
			PluginTrust.configurationDirectoryOf(configurationDirectory.resolve("plugins")));
	}

	@Test
	@DisplayName("a relative plugins directory is resolved against the working directory, so the window and the command line agree")
	void configurationDirectoryOf_relativePluginsDirectory_isMadeAbsolute()
	{
		assertEquals(Path.of("plugins").toAbsolutePath().getParent(),
			PluginTrust.configurationDirectoryOf(Path.of("plugins")));
	}

	@Test
	@DisplayName("a plugins directory with no parent is its own configuration directory")
	void configurationDirectoryOf_root_isItself()
	{
		Path root = configurationDirectory.getRoot();

		assertEquals(root, PluginTrust.configurationDirectoryOf(root));
	}
}
