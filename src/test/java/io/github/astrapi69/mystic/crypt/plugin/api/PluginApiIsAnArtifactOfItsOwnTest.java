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
package io.github.astrapi69.mystic.crypt.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.net.URISyntaxException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.pf4j.DefaultVersionManager;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;

/**
 * What a plugin builds against is an artifact of its own (#1092): its classes come from another
 * place than the application's and name none of them, and a plugin build takes the application only
 * where the plugin still uses one of its classes outside the API, which
 * {@code plugins/host-classes.txt} lists. So the host may change everything else without breaking a
 * plugin. The artifact has a version of its own, and every plugin states the versions it works with
 */
class PluginApiIsAnArtifactOfItsOwnTest
{

	private static final String HOST = "io/github/astrapi69/mystic/crypt/";

	private static final String API = HOST + "plugin/api/";

	private static final Pattern HOST_CLASS = Pattern.compile(HOST + "[\\w/$]+");

	private static final Pattern HOST_DEPENDENCY = Pattern.compile(
		"(?m)^\\s*(compileOnly|testImplementation)\\s+\"io\\.github\\.astrapi69:mystic-crypt-ui:");

	private static final Pattern API_DEPENDENCY = Pattern.compile(
		"(?m)^\\s*(compileOnly|testImplementation)\\s+\"io\\.github\\.astrapi69:mystic-crypt-ui-plugin-api:");

	@Test
	@DisplayName("the classes of the plugin API come from another place than the application's")
	void theApi_isNotPartOfTheApplicationsClasses() throws IOException, URISyntaxException
	{
		Path api = placeOf(PluginMenuContribution.class);
		Path application = placeOf(MysticCryptApplicationFrame.class);

		assertNotEquals(application, api);
		assertEquals(Set.of(), classesBelow(application, API).keySet(),
			"the application's own classes hold a part of the API");
		assertEquals(classesBelow(api, HOST).keySet(), classesBelow(api, API).keySet(),
			"the API's artifact holds a class of another package");
	}

	@Test
	@DisplayName("no class of the plugin API names a class of the host outside it")
	void noClassOfTheApi_namesAHostClass() throws IOException, URISyntaxException
	{
		Map<String, byte[]> classes = classesBelow(placeOf(PluginMenuContribution.class), API);
		// the mystic-crypt library has classes under the same name, and those are no host's
		Set<String> host = classesBelow(placeOf(MysticCryptApplicationFrame.class), HOST).keySet()
			.stream().filter(name -> !name.startsWith(API)).collect(Collectors.toSet());
		assertTrue(classes.size() >= 10, "only these classes were read: " + classes.keySet());
		assertTrue(host.contains(HOST + "MysticCryptApplicationFrame"), "the host was not read");

		Set<String> named = new TreeSet<>();
		classes.forEach((name, content) -> {
			for (PoolEntry constant : ClassFile.of().parse(content).constantPool())
			{
				if (constant instanceof Utf8Entry text)
				{
					Matcher found = HOST_CLASS.matcher(text.stringValue());
					while (found.find())
					{
						if (host.contains(found.group()))
						{
							named.add(name + " names " + found.group());
						}
					}
				}
			}
		});

		assertEquals(Set.of(), named);
	}

	@Test
	@DisplayName("a plugin build takes the application only where the plugin still uses a class outside the API, and the API otherwise")
	void aPluginBuild_takesTheApplicationOnlyWhereTheListNamesAUse() throws IOException
	{
		Set<String> withAUse = pluginsOnTheList();
		Set<String> onTheApplication = new TreeSet<>();
		Set<String> onTheApi = new TreeSet<>();
		Set<String> plugins = new TreeSet<>();
		try (Stream<Path> directories = Files.list(Path.of("plugins")))
		{
			for (Path build : directories.map(plugin -> plugin.resolve("build.gradle"))
				.filter(Files::isRegularFile).toList())
			{
				String plugin = build.getParent().getFileName().toString();
				String script = Files.readString(build);
				plugins.add(plugin);
				if (HOST_DEPENDENCY.matcher(script).find())
				{
					onTheApplication.add(plugin);
				}
				if (API_DEPENDENCY.matcher(script).find())
				{
					onTheApi.add(plugin);
				}
			}
		}
		assertTrue(plugins.containsAll(withAUse), withAUse + " in " + plugins);

		assertEquals(withAUse, onTheApplication, "the plugins that build against the application");
		plugins.removeAll(withAUse);
		assertEquals(plugins, onTheApi, "the plugins that build against the API alone");
	}

	@Test
	@DisplayName("no plugin uses a class of the application outside the API, except for the menu designer, which edits the application itself")
	void theList_namesTheMenuDesignerAlone() throws IOException
	{
		assertEquals(Set.of("menu-designer-plugin"), pluginsOnTheList());
	}

	@Test
	@DisplayName("the plugin API says which version it is, the one gradle.properties declares")
	void theApi_namesItsVersion() throws IOException
	{
		Properties named = new Properties();
		try (InputStream source = PluginMenuContribution.class
			.getResourceAsStream("/pluginapi/version.properties"))
		{
			assertNotNull(source, "the plugin API's artifact names no version");
			named.load(source);
		}

		assertEquals(declaredVersion(), named.getProperty("version"));
	}

	@Test
	@DisplayName("every plugin states the versions of the plugin API it works with, up to the next major one, and the API of this build is one of them")
	void everyPlugin_statesTheApiItWorksWith() throws IOException
	{
		String api = declaredVersion();
		Map<String, String> otherwise = new TreeMap<>();
		int plugins = 0;
		try (Stream<Path> directories = Files.list(Path.of("plugins")))
		{
			for (Path descriptor : directories
				.map(plugin -> plugin.resolve("src/main/resources/plugin.properties"))
				.filter(Files::isRegularFile).toList())
			{
				plugins++;
				String requires = propertiesOf(descriptor).getProperty("plugin.requires", "");
				if (!requires.matches("\\^\\d+\\.\\d+\\.\\d+")
					|| !new DefaultVersionManager().checkVersionConstraint(api, requires))
				{
					otherwise.put(descriptor.toString(), requires);
				}
			}
		}

		assertTrue(plugins >= 16, "only " + plugins + " descriptors were read");
		assertEquals(Map.of(), otherwise, "of " + plugins + " plugins, with the plugin API " + api);
	}

	private static String declaredVersion() throws IOException
	{
		return propertiesOf(Path.of("gradle.properties")).getProperty("pluginApiVersion");
	}

	private static Properties propertiesOf(final Path file) throws IOException
	{
		Properties properties = new Properties();
		try (InputStream source = Files.newInputStream(file))
		{
			properties.load(source);
		}
		return properties;
	}

	private static Set<String> pluginsOnTheList() throws IOException
	{
		return Files.readAllLines(Path.of("plugins", "host-classes.txt")).stream()
			.filter(line -> !line.isBlank() && !line.startsWith("#"))
			.map(line -> line.split("\\s+")[0]).collect(Collectors.toCollection(TreeSet::new));
	}

	/** The jar or the directory of compiled classes a class was loaded from */
	private static Path placeOf(final Class<?> type) throws URISyntaxException
	{
		return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
	}

	/** The classes below a package of a jar or a directory, by their internal name */
	private static Map<String, byte[]> classesBelow(final Path place, final String directory)
		throws IOException
	{
		if (Files.isDirectory(place))
		{
			return classesIn(place, directory);
		}
		try (FileSystem jar = FileSystems.newFileSystem(place))
		{
			return classesIn(jar.getPath("/"), directory);
		}
	}

	private static Map<String, byte[]> classesIn(final Path root, final String directory)
		throws IOException
	{
		Map<String, byte[]> classes = new TreeMap<>();
		Path below = root.resolve(directory);
		if (!Files.isDirectory(below))
		{
			return classes;
		}
		try (Stream<Path> files = Files.walk(below))
		{
			for (Path file : files.filter(name -> name.toString().endsWith(".class")).toList())
			{
				String name = root.relativize(file).toString().replace('\\', '/');
				classes.put(name.substring(0, name.length() - ".class".length()),
					Files.readAllBytes(file));
			}
		}
		return classes;
	}
}
