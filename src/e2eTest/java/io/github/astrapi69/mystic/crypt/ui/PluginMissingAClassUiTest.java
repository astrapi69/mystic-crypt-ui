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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * A plugin that does not fit the application: a class it needs is not there, as happens to a plugin
 * built against another version. The application starts all the same, without that plugin's menu
 * and with those of the others
 */
class PluginMissingAClassUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** Every contribution of the checksum plugin reads its texts through this class */
	private static final String MISSING_CLASS = "ChecksumMessages.class";

	@Test
	@DisplayName("the application starts without the menu of a plugin that misses a class, and with the menus and the settings of the others")
	void aPluginThatMissesAClass_doesNotStopTheStart() throws Exception
	{
		TestPrerequisites.requireBuiltPluginZips(CHECKSUM_ZIP, OBFUSCATION_ZIP);
		installPluginRequiringItBuilt(withoutTheClass(CHECKSUM_ZIP, MISSING_CLASS));
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "unfit-plugin.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);

		assertEquals(Set.of("Obfuscation"), PluginMenuEntries.iconsOfThePluginSubmenus().keySet());
		DialogFixture settings = application.openSettingsDialog();
		application.selectSettingsTab(settings, "Plugin settings");
		assertArrayEquals(new String[] { "Obfuscation" },
			settings.list("lstPluginSettings").contents());
	}

	private Path withoutTheClass(final Path zip, final String classFile) throws Exception
	{
		Path changed = Files.createDirectories(tempHome.toPath().resolve("unfit-zip"))
			.resolve(zip.getFileName());
		int leftOut = 0;
		try (ZipFile source = new ZipFile(zip.toFile());
			OutputStream target = Files.newOutputStream(changed);
			ZipOutputStream out = new ZipOutputStream(target))
		{
			for (ZipEntry entry : Collections.list(source.entries()))
			{
				if (entry.getName().endsWith("/" + classFile))
				{
					leftOut++;
					continue;
				}
				out.putNextEntry(new ZipEntry(entry.getName()));
				source.getInputStream(entry).transferTo(out);
				out.closeEntry();
			}
		}
		assertEquals(1, leftOut, "the class to leave out is not in the zip");
		return changed;
	}
}
