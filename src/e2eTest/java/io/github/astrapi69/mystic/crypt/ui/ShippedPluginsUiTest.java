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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.file.delete.DeleteFileExtensions;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The plugins the installer ships and the user's settings folder (#1612): what is left of the
 * plugins when that folder is deleted, as somebody does who wants to start over with the default
 * settings
 */
class ShippedPluginsUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String THE_SHIPPED_PLUGINS_MENU = "Plugins > Obfuscation";

	@Test
	@DisplayName("a deleted settings folder takes the plugins the installer shipped with it")
	void deletedSettingsFolder_takesTheShippedPluginsWithIt() throws Exception
	{
		// where install.xml puts the zips it ships
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "shipped-plugins-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		assertTrue(theShippedPluginHasItsMenu(), "the precondition: the shipped plugin is there");
		shutdownApplication();

		DeleteFileExtensions.delete(settingsFolder());
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);

		assertFalse(theShippedPluginHasItsMenu(), "the plugin is gone with the settings");
	}

	private Path settingsFolder()
	{
		return tempHome.toPath().resolve(".config/mystic-crypt-ui");
	}

	private static boolean theShippedPluginHasItsMenu()
	{
		return PluginMenuEntries.ofTheRunningApplication().keySet().stream()
			.anyMatch(entry -> entry.startsWith(THE_SHIPPED_PLUGINS_MENU));
	}
}
