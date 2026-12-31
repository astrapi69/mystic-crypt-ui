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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The certificate wizard is a library (#1092): the two plugins that show it bring it in their zips,
 * and the application neither holds it nor has it on its class path. So the wizard can change with
 * the plugins that use it, and a plugin zip that forgot the library fails in the end-to-end tests
 * instead of finding the classes in the application
 */
class CertificateWizardIsALibraryOfItsPluginsTest
{

	private static final Set<String> ITS_PLUGINS = Set.of("certificate-plugin", "keygen-plugin");

	private static final Pattern BUNDLED = Pattern
		.compile("(?m)^\\s*bundled\\W+io\\.github\\.astrapi69:mystic-crypt-ui-certificate-wizard:");

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "wizard/CertificateWizardPanel", "wizard/model/CertificateInfoModel",
			"wizard/NewCertificateInfoPanel", "panel/certificate/NewCertificateInfoPanel" })
	@DisplayName("a class of the certificate wizard is not on the application's class path")
	void aClassOfTheWizard_isNotOnTheClassPath(final String name)
	{
		ClassLoader application = getClass().getClassLoader();
		String root = "io/github/astrapi69/mystic/crypt/";

		assertNull(application.getResource(root + name + ".class"));
		assertNotNull(application.getResource(root + "MysticCryptApplicationFrame.class"),
			"the application was not looked at");
	}

	@Test
	@DisplayName("the application holds none of the wizard's texts")
	void theApplication_holdsNoTextOfTheWizard() throws IOException
	{
		Set<String> left = new TreeSet<>();
		int lines = 0;
		for (String bundle : Set.of("messages.properties", "messages_de.properties"))
		{
			for (String line : Files.readAllLines(Path.of("src/main/resources/ui", bundle)))
			{
				lines++;
				if (line.startsWith("wizard.certificate.") || line.startsWith("certificate."))
				{
					left.add(bundle + ": " + line.substring(0, line.indexOf('=')));
				}
			}
		}

		assertTrue(lines > 500, "only " + lines + " lines were read");
		assertEquals(Set.of(), left);
	}

	@Test
	@DisplayName("the certificate and the key generation plugin bring the wizard in their zips, and no other plugin does")
	void theTwoPlugins_bringTheWizard() throws IOException
	{
		try (Stream<Path> plugins = Files.list(Path.of("plugins")))
		{
			Set<String> bringIt = plugins
				.filter(CertificateWizardIsALibraryOfItsPluginsTest::bringsTheWizard)
				.map(plugin -> plugin.getFileName().toString())
				.collect(Collectors.toCollection(TreeSet::new));

			assertEquals(new TreeSet<>(ITS_PLUGINS), bringIt);
		}
	}

	private static boolean bringsTheWizard(final Path plugin)
	{
		Path build = plugin.resolve("build.gradle");
		try
		{
			return Files.isRegularFile(build) && BUNDLED.matcher(Files.readString(build)).find();
		}
		catch (IOException exception)
		{
			throw new UncheckedIOException(exception);
		}
	}
}
