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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import javax.swing.JTable;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipConsent;

/**
 * The check of plugin zips at the start, seen through the window (#1093): a signed zip is loaded
 * and shown as signed, a zip nobody signed is not loaded and Settings > Plugins names it with the
 * reason, and a zip the user accepted although nobody signed it is loaded and shown as unsigned,
 * installed by the user. A signed zip made for another version of the plugin API is refused as well
 * (#1092). The zips are the real built ones, signed with a key this JVM made. The notice about a
 * refused zip comes once for each content it has.
 */
class PluginZipTrustUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String THE_NOTICE = "Plugins not loaded";

	@Test
	@DisplayName("a signed zip loads, an unsigned zip is named with its reason and not loaded, an accepted zip loads as installed by the user")
	void theStartLoadsWhatIsSignedOrAcceptedAndNamesTheRest() throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		Path pluginsDirectory = tempHome.toPath().resolve(".config/mystic-crypt-ui/plugins");
		TestPrerequisites.requireBuiltPluginZips(CHECKSUM_ZIP, KEYGEN_ZIP);
		Files.copy(CHECKSUM_ZIP, pluginsDirectory.resolve(CHECKSUM_ZIP.getFileName()),
			StandardCopyOption.REPLACE_EXISTING);
		Path accepted = pluginsDirectory.resolve(KEYGEN_ZIP.getFileName());
		Files.copy(KEYGEN_ZIP, accepted, StandardCopyOption.REPLACE_EXISTING);
		PluginZipConsent.in(tempHome.toPath().resolve(".config/mystic-crypt-ui"))
			.accept(sha256Of(accepted));
		File databaseFile = new File(tempHome, "plugin-zip-trust-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		String notice = dismissTheNoticeAboutRefusedPlugins(application);
		assertTrue(
			notice.contains(CHECKSUM_ZIP.getFileName().toString())
				&& notice.contains("no signature file beside the zip"),
			"the notice names the refused zip and why: " + notice);
		assertTrue(!notice.contains("obfuscation") && !notice.contains("keygen"),
			"the notice names no zip that is loaded: " + notice);
		Set<String> entries = PluginMenuEntries.ofTheRunningApplication().keySet();
		DialogFixture settings = application.openSettingsDialog();
		JTable table = settings.table("tblPlugins").target();
		List<List<String>> rows = GuiActionRunner.execute(() -> rowsOf(table));

		assertEquals(List.of("STARTED", "signed"), cellsOf(rows, "obfuscation", 2, 3),
			"the signed zip is loaded and shown as signed: " + rows);
		assertEquals(List.of("STARTED", "unsigned, installed by you"),
			cellsOf(rows, "keygen", 2, 3), "the accepted zip is loaded and shown as such: " + rows);
		assertEquals(List.of("not loaded", "no signature file beside the zip"),
			cellsOf(rows, CHECKSUM_ZIP.getFileName().toString(), 2, 3),
			"the unsigned zip is not loaded and says why: " + rows);
		assertTrue(entries.stream().anyMatch(path -> path.startsWith("Plugins > Obfuscation")),
			"the signed plugin has its menu: " + entries);
		assertTrue(entries.stream().noneMatch(path -> path.toLowerCase().contains("checksum")),
			"the unsigned plugin has no menu: " + entries);
		assertTrue(
			Files.notExists(pluginsDirectory.resolve(BuiltPluginZip.unpackedNameOf(CHECKSUM_ZIP))),
			"a zip nobody vouched for is not even unpacked");
	}

	@Test
	@DisplayName("a refused zip is told at one start, then only listed in the settings, and told again once its file changed")
	void aRefusedZipIsToldOnceAndAgainWhenItChanged() throws Exception
	{
		Path refused = Files
			.createDirectories(tempHome.toPath().resolve(".config/mystic-crypt-ui/plugins"))
			.resolve("old-plugin-1.0.0.zip");
		Files.writeString(refused, "nobody signed this");
		File databaseFile = new File(tempHome, "told-once-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		String first = dismissTheNoticeAboutRefusedPlugins(
			signInWithExistingDatabase(databaseFile, MASTER_PASSWORD));
		assertTrue(first.contains("old-plugin-1.0.0.zip"), "the first start tells it: " + first);
		shutdownApplication();

		ApplicationSteps second = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		awaitApplicationInitialized();
		assertEquals(List.of(), noticesAboutRefusedPlugins(),
			"the second start does not tell what the first one told");
		JTable table = second.openSettingsDialog().table("tblPlugins").target();
		List<List<String>> rows = GuiActionRunner.execute(() -> rowsOf(table));
		assertEquals(List.of("not loaded", "no signature file beside the zip"),
			cellsOf(rows, "old-plugin-1.0.0.zip", 2, 3),
			"the settings still list it with the reason: " + rows);
		shutdownApplication();

		Files.writeString(refused, "nobody signed this either");
		String third = dismissTheNoticeAboutRefusedPlugins(
			signInWithExistingDatabase(databaseFile, MASTER_PASSWORD));
		assertTrue(third.contains("old-plugin-1.0.0.zip"), "a changed zip is told again: " + third);
	}

	@Test
	@DisplayName("a signed plugin made for another version of the plugin API is told at the start, has no menu, and is listed with the range it asks for")
	void aPluginForAnotherApiVersion_isNotLoadedAndListedWithItsReason() throws Exception
	{
		TestPrerequisites.requireBuiltPluginZips(CHECKSUM_ZIP, OBFUSCATION_ZIP);
		installPluginRequiringItBuilt(
			BuiltPluginZip.copyWithDescriptorValue(CHECKSUM_ZIP, "plugin.requires", "^999.0.0",
				Files.createDirectories(tempHome.toPath().resolve("for-another-api"))
					.resolve(CHECKSUM_ZIP.getFileName())));
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "another-api-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		String notice = dismissTheNoticeAboutRefusedPlugins(application);

		assertTrue(
			notice.contains(CHECKSUM_ZIP.getFileName().toString())
				&& notice.contains("made for another version of the plugin API"),
			"the notice names the plugin and why: " + notice);
		assertEquals(Set.of("Obfuscation"), PluginMenuEntries.iconsOfThePluginSubmenus().keySet());
		JTable table = application.openSettingsDialog().table("tblPlugins").target();
		List<List<String>> rows = GuiActionRunner.execute(() -> rowsOf(table));
		List<String> refused = cellsOf(rows, CHECKSUM_ZIP.getFileName().toString(), 2, 3);
		assertEquals("not loaded", refused.getFirst(), rows.toString());
		assertTrue(refused.getLast().contains("^999.0.0"),
			"the row names the range the plugin asks for: " + rows);
	}

	private static List<Dialog> noticesAboutRefusedPlugins()
	{
		return GuiActionRunner.execute(() -> Arrays.stream(Window.getWindows())
			.filter(Dialog.class::isInstance).map(Dialog.class::cast)
			.filter(PluginZipTrustUiTest::isTheNoticeAboutRefusedPlugins).toList());
	}

	private static boolean isTheNoticeAboutRefusedPlugins(final Dialog dialog)
	{
		return THE_NOTICE.equals(dialog.getTitle()) && dialog.isShowing();
	}

	/**
	 * Finds the notice the start gives about refused plugins, reads its text, closes it and waits
	 * until it is closed: a menu entry chosen in a test opens its window behind an open notice too
	 */
	private String dismissTheNoticeAboutRefusedPlugins(final ApplicationSteps application)
	{
		DialogFixture told = WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
		{
			@Override
			protected boolean isMatching(final Dialog dialog)
			{
				return isTheNoticeAboutRefusedPlugins(dialog);
			}
		}).withTimeout(15, TimeUnit.SECONDS).using(robot);
		String message = GuiActionRunner.execute(() -> textOf(told.target()));
		application.dismissMessageDialog(THE_NOTICE);
		return message;
	}

	private static String textOf(final java.awt.Container container)
	{
		StringBuilder text = new StringBuilder();
		for (java.awt.Component component : container.getComponents())
		{
			if (component instanceof javax.swing.JLabel label && label.getText() != null)
			{
				text.append(label.getText()).append(' ');
			}
			if (component instanceof java.awt.Container inner)
			{
				text.append(textOf(inner));
			}
		}
		return text.toString();
	}

	private static List<List<String>> rowsOf(final JTable table)
	{
		List<List<String>> rows = new ArrayList<>();
		for (int row = 0; row < table.getRowCount(); row++)
		{
			List<String> cells = new ArrayList<>();
			for (int column = 0; column < table.getColumnCount(); column++)
			{
				cells.add(String.valueOf(table.getValueAt(row, column)));
			}
			rows.add(cells);
		}
		return rows;
	}

	private static List<String> cellsOf(final List<List<String>> rows, final String idPart,
		final int first, final int second)
	{
		return rows.stream().filter(row -> row.get(0).toLowerCase().contains(idPart.toLowerCase()))
			.map(row -> List.of(row.get(first), row.get(second))).findFirst().orElse(List.of());
	}

	private static String sha256Of(final Path file) throws Exception
	{
		return HexFormat.of()
			.formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
	}
}
