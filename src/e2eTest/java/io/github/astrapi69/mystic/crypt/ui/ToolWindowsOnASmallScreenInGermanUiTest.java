/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * {@link ToolWindowsOnASmallScreenUiTest} in a German run, whose texts are longer (#1427)
 */
class ToolWindowsOnASmallScreenInGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@Test
	@DisplayName("as of today, at least four tool windows are larger than the desktop on a screen of 1366x768, in German")
	void fourWindowsAtLeastAreLargerThanTheDesktop_whenTheScreenIsSmall() throws Exception
	{
		installEveryPluginRequiringItBuilt(Set.of("menu-designer-plugin"));
		File databaseFile = new File(tempHome, "tool-windows.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD).showMainFrame();
		EveryToolWindow.showOnASmallScreen(robot);

		Map<String, List<String>> defects = EveryToolWindow.outOfReach(robot);

		assertFalse(defects.isEmpty(), "the Plugins menu offers tools to open");
		Map<String, List<String>> outOfReach = new LinkedHashMap<>(defects);
		outOfReach.values().removeIf(List::isEmpty);
		assertTrue(
			outOfReach.keySet().containsAll(
				Set.of("Key Encapsulation > Key Exchange", "Key Generation > Key Generation",
					"Obfuscation > Simple Obfuscation", "Obfuscation > Operated Obfuscation")),
			"out of reach: " + outOfReach + ", windows opened: " + defects.keySet());
	}
}
