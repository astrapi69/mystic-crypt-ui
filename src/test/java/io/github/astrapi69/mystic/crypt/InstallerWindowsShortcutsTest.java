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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * The Windows installer puts a start menu entry and an optional desktop shortcut on the machine,
 * and the Linux installer keeps the desktop entry it has always written.
 * <p>
 * IzPack 5.2.7 reads the shortcut specification from the resource {@code Win_shortcutSpec.xml} on
 * Windows, {@code Unix_shortcutSpec.xml} on Linux and {@code shortcutSpec.xml} elsewhere
 * ({@code ShortcutPanelLogic.readShortcutSpec}, {@code TargetFactory.getCurrentOSPrefix}). Only the
 * Windows one exists here, and the panel is built for Windows alone, so Linux never meets a
 * shortcut panel. The names it reads and the attribute that makes the desktop checkbox appear are
 * checked here, against the installer configuration, since a Windows installer cannot be run on the
 * Linux gate.
 */
class InstallerWindowsShortcutsTest
{

	private static final Path INSTALL_XML = Path.of("src/main/izpack/install.xml");

	private static final Path IZPACK_DIRECTORY = Path.of("src/main/izpack");

	private static final Path BUILD_DIRECTORY = Path.of("build");

	private static final String WINDOWS_SPEC = "Win_shortcutSpec.xml";

	private static final String INSTALL_PATH_PREFIX = "$INSTALL_PATH\\";

	private static final String UNINSTALLER_PREFIX = INSTALL_PATH_PREFIX + "Uninstaller\\";

	@Test
	@DisplayName("the shortcut panel is built for Windows only, after the files are installed")
	void shortcutPanel_isWindowsOnly_andFollowsTheInstallPanel() throws Exception
	{
		List<Element> panels = children(onlyElement(installXml(), "panels"), "panel");
		List<String> classNames = panels.stream().map(panel -> panel.getAttribute("classname"))
			.toList();

		int shortcutIndex = classNames.indexOf("ShortcutPanel");
		assertTrue(shortcutIndex >= 0, "the installer has a ShortcutPanel: " + classNames);
		assertTrue(shortcutIndex > classNames.indexOf("InstallPanel"),
			"the shortcuts are made once the files are there, so after the InstallPanel: "
				+ classNames);

		List<Element> osConstraints = children(panels.get(shortcutIndex), "os");
		assertEquals(1, osConstraints.size(), "the ShortcutPanel carries one os constraint");
		assertEquals("windows", osConstraints.get(0).getAttribute("family"),
			"the ShortcutPanel is built on Windows only");
	}

	@Test
	@DisplayName("the panels the automated installation record names carry the ids it uses")
	void automatedRecordPanels_carryTheirIds() throws Exception
	{
		Map<String, String> idsByClass = new HashMap<>();
		for (Element panel : children(onlyElement(installXml(), "panels"), "panel"))
		{
			idsByClass.put(panel.getAttribute("classname"), panel.getAttribute("id"));
		}

		assertEquals("target", idsByClass.get("TargetPanel"),
			"installer-screenshots.yml names the target panel by this id");
		assertEquals("install", idsByClass.get("InstallPanel"),
			"installer-screenshots.yml names the install panel by this id");
		assertEquals("shortcuts", idsByClass.get("ShortcutPanel"),
			"installer-screenshots.yml names the shortcut panel by this id");
	}

	@Test
	@DisplayName("the Windows shortcut specification is registered and its file exists")
	void windowsSpec_isRegistered_andTheFileExists() throws Exception
	{
		Path specFile = registeredSpecFile();

		assertTrue(Files.isRegularFile(specFile),
			WINDOWS_SPEC + " is registered with a source that does not exist: " + specFile);
	}

	@Test
	@DisplayName("Linux has no shortcut specification: neither a Unix nor a plain one")
	void linux_hasNoShortcutSpecification() throws Exception
	{
		List<String> specResources = new ArrayList<>();
		for (Element resource : children(onlyElement(installXml(), "resources"), "res"))
		{
			String id = resource.getAttribute("id");
			if (id.endsWith("shortcutSpec.xml") && !id.equals(WINDOWS_SPEC))
			{
				specResources.add(id);
			}
		}
		assertTrue(specResources.isEmpty(),
			"a specification for another system than Windows makes Linux build the panel: "
				+ specResources);

		try (Stream<Path> files = Files.list(IZPACK_DIRECTORY))
		{
			List<String> specFiles = files.map(path -> path.getFileName().toString())
				.filter(name -> name.endsWith("shortcutSpec.xml") && !name.equals(WINDOWS_SPEC))
				.toList();
			assertTrue(specFiles.isEmpty(),
				"no shortcut specification file besides the Windows one: " + specFiles);
		}
	}

	@Test
	@DisplayName("the specification asks to be skipped where shortcuts are not supported")
	void spec_skipsWhereNotSupported_andNamesAProgramGroup() throws Exception
	{
		Element shortcuts = specXml().getDocumentElement();

		assertFalse(descendants(shortcuts, "skipIfNotSupported").isEmpty(),
			"the specification has <skipIfNotSupported/>");
		assertFalse(descendants(shortcuts, "programGroup").isEmpty(),
			"the specification names a program group, the folder in the start menu");
	}

	@Test
	@DisplayName("a shortcut is made for the start menu and for the desktop, so the checkbox exists")
	void aShortcut_isForTheStartMenuAndTheDesktop() throws Exception
	{
		boolean found = false;
		for (Element shortcut : descendants(specXml().getDocumentElement(), "shortcut"))
		{
			found |= yes(shortcut, "programGroup") && yes(shortcut, "desktop");
		}
		assertTrue(found,
			"one shortcut has programGroup=yes and desktop=yes: the desktop checkbox only appears "
				+ "when the specification has a desktop shortcut, and "
				+ "DesktopShortcutCheckboxEnabled only sets whether it starts checked");
		assertEquals("true", variable("DesktopShortcutCheckboxEnabled"),
			"the desktop shortcut is preselected");
	}

	@Test
	@DisplayName("what a shortcut starts and shows is installed on Windows by the executables pack")
	void shortcutTargetAndIcon_areInstalledOnWindows() throws Exception
	{
		List<String> installed = installedOnWindows();
		int checked = 0;
		for (Element shortcut : descendants(specXml().getDocumentElement(), "shortcut"))
		{
			for (String attribute : List.of("target", "iconFile"))
			{
				String value = shortcut.getAttribute(attribute);
				if (!value.startsWith(INSTALL_PATH_PREFIX) || value.startsWith(UNINSTALLER_PREFIX))
				{
					continue;
				}
				checked++;
				String relative = value.substring(INSTALL_PATH_PREFIX.length()).replace('\\', '/');
				assertTrue(installed.contains(relative),
					"the shortcut '" + shortcut.getAttribute("name") + "' has " + attribute + "="
						+ value + ", which the executables pack does not install" + " on Windows: "
						+ installed);
			}
		}
		assertTrue(checked >= 2,
			"the target and the icon of the shortcut were checked: " + checked);
		assertTrue(installed.contains("img/mystic-crypt-ui.ico"),
			"the icon is a .ico, which the Windows shell reads: " + installed);
	}

	@Test
	@DisplayName("the uninstaller shortcut runs the uninstaller jar with the installing Java")
	void uninstallerShortcut_runsTheJarWithJavaw() throws Exception
	{
		Element uninstaller = null;
		for (Element shortcut : descendants(specXml().getDocumentElement(), "shortcut"))
		{
			if (shortcut.getAttribute("commandLine").contains("uninstaller.jar"))
			{
				uninstaller = shortcut;
			}
		}
		assertNotNull(uninstaller, "a shortcut runs the uninstaller jar");
		assertEquals("$JAVA_HOME\\bin\\javaw.exe", uninstaller.getAttribute("target"),
			"the jar does not exist when the shortcuts are made, so it is an argument, not the target");
		assertTrue(
			uninstaller.getAttribute("commandLine").contains("Uninstaller\\uninstaller.jar"));
		assertFalse(yes(uninstaller, "desktop"), "the uninstaller has no desktop shortcut");
	}

	@Test
	@DisplayName("the natives the shortcut code loads on Windows are in the installer")
	void shellLinkNatives_areNamed_forWindows() throws Exception
	{
		List<String> natives = new ArrayList<>();
		for (Element nativeLibrary : children(onlyElement(installXml(), "natives"), "native"))
		{
			assertEquals("izpack", nativeLibrary.getAttribute("type"));
			List<Element> osConstraints = children(nativeLibrary, "os");
			assertEquals(1, osConstraints.size(), "the native carries one os constraint");
			assertEquals("windows", osConstraints.get(0).getAttribute("family"));
			natives.add(nativeLibrary.getAttribute("name"));
		}
		assertTrue(natives.contains("ShellLink.dll"), "the 32 bit library: " + natives);
		assertTrue(natives.contains("ShellLink_x64.dll"), "the 64 bit library: " + natives);
	}

	private static boolean yes(Element element, String attribute)
	{
		String value = element.getAttribute(attribute);
		return value.equals("yes") || value.equals("true");
	}

	private static String variable(String name) throws Exception
	{
		for (Element variable : children(onlyElement(installXml(), "variables"), "variable"))
		{
			if (variable.getAttribute("name").equals(name))
			{
				return variable.getAttribute("value");
			}
		}
		return null;
	}

	/** The source file the resource {@code Win_shortcutSpec.xml} is registered with */
	private static Path registeredSpecFile() throws Exception
	{
		for (Element resource : children(onlyElement(installXml(), "resources"), "res"))
		{
			if (resource.getAttribute("id").equals(WINDOWS_SPEC))
			{
				return BUILD_DIRECTORY.resolve(resource.getAttribute("src")).normalize();
			}
		}
		throw new AssertionError(WINDOWS_SPEC + " is not registered as a resource");
	}

	/**
	 * The files the executables pack installs on Windows, as the path under the installation
	 * directory with forward slashes: those without an os constraint and those for Windows
	 */
	private static List<String> installedOnWindows() throws Exception
	{
		Element executables = null;
		for (Element pack : children(onlyElement(installXml(), "packs"), "pack"))
		{
			if (pack.getAttribute("name").equals("executables"))
			{
				executables = pack;
			}
		}
		assertNotNull(executables, "the installer has a pack named 'executables'");

		List<String> installed = new ArrayList<>();
		for (Element file : children(executables, "file"))
		{
			List<Element> osConstraints = children(file, "os");
			boolean forWindows = osConstraints.isEmpty() || osConstraints.stream()
				.anyMatch(constraint -> constraint.getAttribute("family").equals("windows"));
			String targetDirectory = file.getAttribute("targetdir");
			if (!forWindows || !targetDirectory.startsWith("${INSTALL_PATH}"))
			{
				continue;
			}
			String directory = targetDirectory.substring("${INSTALL_PATH}".length());
			String name = Path.of(file.getAttribute("src")).getFileName().toString();
			installed.add((directory.isEmpty() ? "" : directory.substring(1) + "/") + name);
		}
		return installed;
	}

	private static Document installXml() throws Exception
	{
		return parse(INSTALL_XML);
	}

	private static Document specXml() throws Exception
	{
		return parse(registeredSpecFile());
	}

	private static Document parse(Path file) throws Exception
	{
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(false);
		try (var stream = Files.newInputStream(file))
		{
			return factory.newDocumentBuilder().parse(stream);
		}
		catch (IOException exception)
		{
			throw new AssertionError("cannot read " + file, exception);
		}
	}

	private static Element onlyElement(Document document, String name)
	{
		List<Element> found = descendants(document.getDocumentElement(), name);
		assertEquals(1, found.size(), "exactly one <" + name + "> in the configuration");
		return found.get(0);
	}

	private static List<Element> children(Element parent, String name)
	{
		List<Element> found = new ArrayList<>();
		NodeList nodes = parent.getChildNodes();
		for (int index = 0; index < nodes.getLength(); index++)
		{
			Node node = nodes.item(index);
			if (node instanceof Element element && stripPrefix(element.getTagName()).equals(name))
			{
				found.add(element);
			}
		}
		return found;
	}

	private static List<Element> descendants(Element root, String name)
	{
		List<Element> found = new ArrayList<>();
		NodeList nodes = root.getElementsByTagName("*");
		for (int index = 0; index < nodes.getLength(); index++)
		{
			Element element = (Element)nodes.item(index);
			if (stripPrefix(element.getTagName()).equals(name))
			{
				found.add(element);
			}
		}
		return found;
	}

	private static String stripPrefix(String tagName)
	{
		return tagName.substring(tagName.indexOf(':') + 1);
	}
}
