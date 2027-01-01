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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import io.github.astrapi69.mystic.crypt.plugin.ShippedPlugins;

/**
 * The run configuration of IntelliJ IDEA starts the checkout in the profile {@code make run} uses,
 * never in the one of an installed release.
 * <p>
 * It used to start in the real profile. There lie the plugins of the installed release, and a
 * plugin of 8.20.1 that looks for a class the application has since handed to the plugins
 * themselves fails in the development build.
 */
class TheIdeStartsInTheDevelopmentProfileTest
{

	private static final Path RUN_CONFIGURATION = Path
		.of(".idea/runConfigurations/StartMysticCryptApplication.xml");

	/** The default of the Makefile: {@code ISOLATED_HOME ?= $(HOME)/<name>} */
	private static final Pattern ISOLATED_HOME = Pattern
		.compile("^ISOLATED_HOME \\?= \\$\\(HOME\\)/(\\S+)$", Pattern.MULTILINE);

	@Test
	@DisplayName("the IDE's start takes the profile and the plugins of make run")
	void theProfileIsTheOneOfMakeRun() throws Exception
	{
		Matcher isolatedHome = ISOLATED_HOME.matcher(Files.readString(Path.of("Makefile")));
		assertTrue(isolatedHome.find(), "the Makefile names no default of ISOLATED_HOME");
		String profile = "$USER_HOME$/" + isolatedHome.group(1);

		List<String> options = List
			.of(valueOf("//option[@name='VM_PARAMETERS']/@value").split(" "));

		assertTrue(options.contains("-Duser.home=" + profile), () -> "the options are " + options);
		assertTrue(
			options.contains(
				"-D" + ShippedPlugins.DIRECTORY_PROPERTY + "=" + profile + "/shipped-plugins"),
			() -> "the options are " + options);
	}

	@Test
	@DisplayName("the IDE's start has the classes that trust the plugin zips make run signs")
	void theModuleIsTheOneOfTheDevelopmentBuild() throws Exception
	{
		assertEquals("mystic-crypt-ui.development", valueOf("//configuration/module/@name"));
	}

	private static String valueOf(final String path) throws Exception
	{
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
		Document configuration = factory.newDocumentBuilder().parse(RUN_CONFIGURATION.toFile());
		return XPathFactory.newInstance().newXPath().evaluate(path, configuration);
	}
}
