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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import javax.swing.JTable;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.file.delete.DeleteFileExtensions;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.ShippedPlugins;

/**
 * The plugins the application ships and the user's settings folder (#1612): the shipped ones lie in
 * the installation and outlive the settings, and what an earlier release left of them in the
 * settings folder gives way to them. The zips are the real built ones, signed with a key this JVM
 * made, and the installation is a folder the system property names
 */
class ShippedPluginsUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String THE_NOTICE = "Plugins not loaded";

	private static final String THE_SHIPPED_PLUGINS_MENU = "Plugins > Obfuscation";

	private final String configuredBefore = System.getProperty(ShippedPlugins.DIRECTORY_PROPERTY);

	@AfterEach
	void restoreTheInstallation()
	{
		if (configuredBefore == null)
		{
			System.clearProperty(ShippedPlugins.DIRECTORY_PROPERTY);
		}
		else
		{
			System.setProperty(ShippedPlugins.DIRECTORY_PROPERTY, configuredBefore);
		}
	}

	@Test
	@DisplayName("the shipped plugins are there again after the settings folder was deleted")
	void deletedSettingsFolder_leavesTheShippedPlugins() throws Exception
	{
		Path shipped = shipRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = newDatabase("shipped-plugins-database.mcrdb");
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		assertTrue(theShippedPluginHasItsMenu(), "the precondition: the shipped plugin is there");
		shutdownApplication();

		DeleteFileExtensions.delete(settingsFolder());
		// the key of a release is in the application's jar, the one of this JVM in the settings
		signWithTheThrowawayKey(shipped);
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);

		assertTrue(theShippedPluginHasItsMenu(), "the plugin comes with the installation");
		assertEquals(List.of(), noticesAboutRefusedPlugins());
	}

	@Test
	@DisplayName("after an update every plugin is there once: the shipped one in place of its copy in the settings folder, and the user's own beside it")
	void copyOfAnEarlierRelease_givesWayToTheShippedPlugin() throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		installPluginRequiringItBuilt(CHECKSUM_ZIP);
		shipRequiringItBuilt(OBFUSCATION_ZIP);

		ApplicationSteps application = signInWithExistingDatabase(
			newDatabase("updated-database.mcrdb"), MASTER_PASSWORD);

		awaitApplicationInitialized();
		assertEquals(List.of(), noticesAboutRefusedPlugins(), "an update has nothing to tell");
		assertTrue(theShippedPluginHasItsMenu());
		assertEquals(List.of("checksum-plugin STARTED", "obfuscation-plugin STARTED"),
			rowsOf(application.openSettingsDialog().table("tblPlugins").target()));
		assertTrue(Files.isDirectory(unpackedFromTheInstallation(OBFUSCATION_ZIP)));
		assertFalse(
			Files.exists(settingsFolder().resolve("plugins")
				.resolve(BuiltPluginZip.unpackedNameOf(OBFUSCATION_ZIP))),
			"the copy is not even unpacked");
	}

	@Test
	@DisplayName("a shipped zip that was changed is told at the start, and the signed copy in the settings folder is loaded in its place")
	void changedShippedZip_isToldAndTheCopyIsLoaded() throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		Path shipped = shipRequiringItBuilt(OBFUSCATION_ZIP);
		Files.writeString(shipped, "changed after it was signed");

		ApplicationSteps application = signInWithExistingDatabase(
			newDatabase("changed-zip-database.mcrdb"), MASTER_PASSWORD);

		application.dismissMessageDialog(THE_NOTICE);
		assertTrue(theShippedPluginHasItsMenu(), "the copy is loaded");
		assertEquals(List.of("obfuscation-plugin STARTED", shipped.getFileName() + " not loaded"),
			rowsOf(application.openSettingsDialog().table("tblPlugins").target()));
		assertFalse(Files.exists(unpackedFromTheInstallation(OBFUSCATION_ZIP)),
			"nothing of the changed zip is unpacked");
	}

	/** Puts a built plugin zip where the installer puts it, signed, and names that folder */
	private Path shipRequiringItBuilt(final Path pluginZip) throws IOException
	{
		TestPrerequisites.requireBuiltPluginZip(pluginZip);
		Path installation = Files
			.createDirectories(tempHome.toPath().resolve("installation/plugins"));
		Path shipped = installation.resolve(pluginZip.getFileName());
		Files.copy(pluginZip, shipped, StandardCopyOption.REPLACE_EXISTING);
		signWithTheThrowawayKey(shipped);
		System.setProperty(ShippedPlugins.DIRECTORY_PROPERTY, installation.toString());
		return shipped;
	}

	private File newDatabase(final String name) throws Exception
	{
		File databaseFile = new File(tempHome, name);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		return databaseFile;
	}

	private Path settingsFolder()
	{
		return tempHome.toPath().resolve(".config/mystic-crypt-ui");
	}

	private Path unpackedFromTheInstallation(final Path pluginZip)
	{
		return tempHome.toPath().resolve(".cache/mystic-crypt-ui/plugins")
			.resolve(pluginZip.getFileName().toString().replace(".zip", ""));
	}

	private static boolean theShippedPluginHasItsMenu()
	{
		return PluginMenuEntries.ofTheRunningApplication().keySet().stream()
			.anyMatch(entry -> entry.startsWith(THE_SHIPPED_PLUGINS_MENU));
	}

	private static List<Dialog> noticesAboutRefusedPlugins()
	{
		return GuiActionRunner.execute(() -> Arrays.stream(Window.getWindows())
			.filter(Dialog.class::isInstance).map(Dialog.class::cast)
			.filter(dialog -> THE_NOTICE.equals(dialog.getTitle()) && dialog.isShowing()).toList());
	}

	/** The id, or the file name, and the state of each row of the plugins table, sorted */
	private static List<String> rowsOf(final JTable table)
	{
		return GuiActionRunner.execute(() -> IntStream.range(0, table.getRowCount())
			.mapToObj(row -> table.getValueAt(row, 0) + " " + table.getValueAt(row, 2)).sorted()
			.toList());
	}
}
