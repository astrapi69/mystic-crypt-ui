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

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The sentence the installer shows for its plugin pack names what that pack installs, and nothing
 * else (#436).
 * <p>
 * It named the menu designer, which the pack deliberately does not carry: the menu designer is
 * development tooling, built and tested but not shipped, and reachable only with
 * {@code -Dmystic.crypt.ui.menu.designer=true} (architecture.md). Nothing installed wrongly - the
 * text did, and a user reading it during installation was promised a tool they would not get.
 * <p>
 * Both halves are checked mechanically rather than against a list somebody keeps in step by hand: a
 * plugin that exists but is not packed must not appear in the sentence, and the sentence must name
 * as many things as the pack installs.
 */
class InstallerPackDescriptionTest
{

	private static final Path INSTALL_XML = Path.of("src/main/izpack/install.xml");

	private static final int MAX_HEADING_HEIGHT = 64;

	private static final Pattern LAF = Pattern.compile("<laf\\b.*?</laf>", Pattern.DOTALL);

	private static final Pattern HEADING_IMAGE = Pattern
		.compile("<res\\s+src=\"([^\"]+)\"\\s+id=\"Heading\\.image\"");

	private static final Pattern PLUGINS_PACK = Pattern
		.compile("<pack name=\"plugins\".*?<description>(.*?)</description>", Pattern.DOTALL);

	private static final Pattern PACKED_PLUGIN = Pattern
		.compile("<singlefile src=\"\\.\\./plugins/([a-z-]+)-plugin/[^\"]*\\.zip\"");

	@Test
	@DisplayName("the installer has one look, Radiance Nebula, for every operating system family")
	void theInstallerHasOneLook_forEveryOsFamily() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);
		Matcher matcher = LAF.matcher(installXml);
		List<String> blocks = new ArrayList<>();
		while (matcher.find())
		{
			blocks.add(matcher.group());
		}

		assertEquals(1, blocks.size(), "exactly one <laf> block: " + blocks);
		String block = blocks.get(0);
		assertTrue(block.contains("name=\"substance\""), "the look is Radiance: " + block);
		assertTrue(block.contains("name=\"variant\" value=\"nebula\""),
			"the variant is nebula: " + block);
		for (String family : List.of("windows", "unix", "mac"))
		{
			assertTrue(block.contains("<os family=\"" + family + "\""),
				"the look holds for " + family + ": " + block);
		}
		assertFalse(installXml.contains("kunststoff"), "kunststoff is gone");
	}

	@Test
	@DisplayName("the heading shows the app icon, a PNG that does not make the heading tall")
	void theHeadingImage_isAnExistingSmallPng() throws IOException
	{
		Matcher matcher = HEADING_IMAGE
			.matcher(Files.readString(INSTALL_XML, StandardCharsets.UTF_8));
		assertTrue(matcher.find(), "the installer has a resource Heading.image");
		String source = matcher.group(1);
		assertTrue(source.startsWith("resources/main/"),
			"the source is relative to the build directory, as the language dialog's: " + source);
		Path file = Path.of("src/main/resources/" + source.substring("resources/main/".length()));
		assertTrue(source.endsWith(".png"), "the heading image is a PNG: " + source);
		assertTrue(Files.isRegularFile(file), "the source file exists: " + file);

		BufferedImage image = ImageIO.read(file.toFile());
		assertTrue(image != null, "the file is a readable image: " + file);
		assertTrue(image.getHeight() <= MAX_HEADING_HEIGHT,
			"IzPack does not scale the heading image, its height sets the heading's: "
				+ image.getHeight());
	}

	@Test
	@DisplayName("a plugin the installer does not carry is not named in its description")
	void aPluginThatIsNotInstalled_isNotNamed() throws IOException
	{
		String description = pluginPackDescription();
		List<String> packed = packedPlugins();

		for (String plugin : pluginsInTheRepository())
		{
			if (packed.contains(plugin))
			{
				continue;
			}
			String asProse = plugin.replace('-', ' ');
			assertFalse(description.toLowerCase().contains(asProse),
				"'" + asProse + "' is named in the installer's plugin pack, which does not "
					+ "install it: " + description);
		}
	}

	@Test
	@DisplayName("the description names as many tools as the pack installs")
	void theDescriptionNamesEveryInstalledPlugin() throws IOException
	{
		String description = pluginPackDescription();
		String list = description.substring(description.indexOf(':') + 1);
		long named = Stream.of(list.split(",| and ")).map(String::trim)
			.filter(part -> !part.isEmpty()).count();

		assertEquals(packedPlugins().size(), named,
			"the sentence names " + named + " tools and the pack installs " + packedPlugins().size()
				+ " - a plugin added to the pack has to be added to the sentence with it: "
				+ description);
	}

	@Test
	@DisplayName("the installer window can be resized")
	void theInstallerWindow_isResizable() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);

		assertTrue(Pattern.compile("<guiprefs[^>]*resizable=\"yes\"").matcher(installXml).find(),
			"<guiprefs> of install.xml does not say resizable=\"yes\": the 800 x 600 window "
				+ "cannot be enlarged for the pack list or the information page");
	}

	@Test
	@DisplayName("the last panel is the FinishPanel, which offers to save the installation script")
	void theLastPanel_isTheFinishPanel() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);

		assertTrue(installXml.contains("<panel classname=\"FinishPanel\"/>"),
			"install.xml does not end with the FinishPanel, whose button writes auto-install.xml "
				+ "(install path and pack choice, no secret)");
		assertFalse(installXml.contains("SimpleFinishPanel"),
			"install.xml still uses SimpleFinishPanel, which has no button to save the "
				+ "installation script");
	}

	@Test
	@DisplayName("install.xml has no splash element, which IzPack 5.2.7 never reads")
	void installXml_hasNoSplashElement() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);

		assertFalse(installXml.contains("<splash"),
			"install.xml has a <splash> element: IzPack 5.2.7 accepts it in the schema and ignores "
				+ "it, and the file it names does not exist. A splash is shown only with the modifier "
				+ "useSplashScreen=<milliseconds> and the resource Splash.image");
	}

	private static String pluginPackDescription() throws IOException
	{
		Matcher matcher = PLUGINS_PACK
			.matcher(Files.readString(INSTALL_XML, StandardCharsets.UTF_8));
		assertTrue(matcher.find(), "the installer configuration has a pack named 'plugins'");
		return matcher.group(1).replaceAll("\\s+", " ").trim();
	}

	private static List<String> packedPlugins() throws IOException
	{
		Matcher matcher = PACKED_PLUGIN
			.matcher(Files.readString(INSTALL_XML, StandardCharsets.UTF_8));
		List<String> packed = new ArrayList<>();
		while (matcher.find())
		{
			packed.add(matcher.group(1));
		}
		assertFalse(packed.isEmpty(), "the plugins pack installs something");
		return packed;
	}

	/** Every plugin that exists in the working tree, by its directory name without the suffix */
	private static List<String> pluginsInTheRepository() throws IOException
	{
		try (Stream<Path> directories = Files.list(Path.of("plugins")))
		{
			return directories.filter(Files::isDirectory).map(path -> path.getFileName().toString())
				.filter(name -> name.endsWith("-plugin"))
				.map(name -> name.substring(0, name.length() - "-plugin".length())).sorted()
				.toList();
		}
	}
}
