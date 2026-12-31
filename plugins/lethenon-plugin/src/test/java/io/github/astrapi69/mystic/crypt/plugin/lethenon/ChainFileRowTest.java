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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import javax.swing.JPanel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * A window takes the chain file the plugin's settings name and shows it as text; the chain file
 * field is there only while the settings name none, or a file that is not there (#804, the
 * maintainer's decision A2 of 10 December 2026)
 */
class ChainFileRowTest
{

	@TempDir
	Path directory;

	@BeforeEach
	void ownSettings() throws IOException
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			Files.createDirectory(directory.resolve("configuration")).toString());
	}

	@AfterEach
	void releaseTheSettings()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	static Stream<Arguments> noChainFile()
	{
		return Stream.of(Arguments.of("nothing in the settings", (Function<Path, String>)dir -> ""),
			Arguments.of("only spaces", (Function<Path, String>)dir -> "   "),
			Arguments.of("a file that is not there",
				(Function<Path, String>)dir -> dir.resolve("gone.lethenon").toString()),
			Arguments.of("a directory", (Function<Path, String>)Path::toString),
			Arguments.of("a name no file can have", (Function<Path, String>)dir -> "chain\u0000"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("noChainFile")
	@DisplayName("the settings name no chain file a window could take")
	void configured_isEmpty_whenTheSettingsNameNoChainFile(final String setting,
		final Function<Path, String> configured)
	{
		assertEquals(Optional.empty(), ChainFileRow.configured(configured.apply(directory)),
			setting);
	}

	@Test
	@DisplayName("a chain file that is there is taken, the spaces around its name read away")
	void configured_isTheFile_whenItIsThere() throws IOException
	{
		Path chainFile = Files.writeString(directory.resolve("chain.lethenon"), "chain");

		assertEquals(Optional.of(chainFile), ChainFileRow.configured(chainFile.toString()));
		assertEquals(Optional.of(chainFile), ChainFileRow.configured("  " + chainFile + "  "));
	}

	static Stream<Arguments> windows()
	{
		return Stream.of(Arguments.of("Send LETH", (Supplier<JPanel>)LethenonSendPanel::new),
			Arguments.of("Mine a Pun", (Supplier<JPanel>)LethenonMinePanel::new),
			Arguments.of("Sweep One-Time Payments", (Supplier<JPanel>)LethenonSweepPanel::new),
			Arguments.of("Show a Balance", (Supplier<JPanel>)LethenonBalancePanel::new),
			Arguments.of("Show the History", (Supplier<JPanel>)LethenonHistoryPanel::new),
			Arguments.of("Run a Node", (Supplier<JPanel>)LethenonNodePanel::new));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("windows")
	@DisplayName("a window takes the chain file of the settings and shows it, without a field to type into")
	void aChainInTheSettings_isShownAsText(final String window, final Supplier<JPanel> open)
		throws IOException
	{
		Path chainFile = Files.writeString(directory.resolve("chain.lethenon"), "chain");
		LethenonSettingsContribution
			.remember(Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE, chainFile.toString()));

		JPanel panel = open.get();

		assertTrue(component(panel, "txtChainFromSettings").isVisible(), window);
		assertEquals(chainFile.toString(), textOf(panel, "txtChainFromSettings"), window);
		assertFalse(component(panel, "txtChainFile").isVisible(), window + ": no field");
		assertFalse(component(panel, "btnBrowseChainFile").isVisible(), window + ": no button");
		assertEquals(chainFile.toString(), textOf(panel, "txtChainFile"),
			window + ": the action works on the chain file it shows");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("windows")
	@DisplayName("without a chain file in the settings, a window has the field and its button")
	void noChainInTheSettings_leavesTheField(final String window, final Supplier<JPanel> open)
	{
		JPanel panel = open.get();

		assertTrue(component(panel, "txtChainFile").isVisible(), window);
		assertTrue(component(panel, "btnBrowseChainFile").isVisible(), window);
		assertFalse(component(panel, "txtChainFromSettings").isVisible(), window);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("windows")
	@DisplayName("a chain file of the settings that is not there leaves the field, with its name in it")
	void aMissingChainInTheSettings_leavesTheFieldWithItsName(final String window,
		final Supplier<JPanel> open)
	{
		Path gone = directory.resolve("gone.lethenon");
		LethenonSettingsContribution
			.remember(Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE, gone.toString()));

		JPanel panel = open.get();

		assertTrue(component(panel, "txtChainFile").isVisible(), window);
		assertEquals(gone.toString(), textOf(panel, "txtChainFile"), window);
		assertFalse(component(panel, "txtChainFromSettings").isVisible(), window);
	}

	private static Component component(final JPanel panel, final String name)
	{
		return Windows.component(panel, name, Component.class);
	}
}
