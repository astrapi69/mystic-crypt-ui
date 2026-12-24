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

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.finder.JOptionPaneFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipConsent;

/**
 * Settings > Plugins > Install from Zip... with a zip nobody signed (#1093): the user is asked,
 * with the file name, the SHA-256 and the signer, and the answer No, which is the default, installs
 * and loads nothing and records nothing; Yes records exactly that content, installs the zip and
 * loads the plugin, which the table then shows as unsigned, installed by the user
 */
class SettingsInstallUnsignedPluginUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@Test
	@DisplayName("answering No to the question about an unsigned zip installs nothing, loads nothing and records nothing")
	void anUnsignedZip_answeredWithNo_isNotInstalled() throws Exception
	{
		Path chosenZip = unsignedCopyOfTheObfuscationZip();
		String sha256 = sha256Of(chosenZip);
		DialogFixture settings = openTheSettings("answered-no");

		String message = chooseAndAnswer(settings, chosenZip, "No");

		assertTrue(message.contains(chosenZip.getFileName().toString()), "file name: " + message);
		assertTrue(message.contains(sha256), "SHA-256: " + message);
		assertTrue(message.contains("no signature"), "signer: " + message);
		JTable table = settings.table("tblPlugins").target();
		assertEquals(-1, GuiActionRunner.execute(() -> findPluginRow(table, "obfuscation")),
			"the plugin was loaded although the user said No");
		Path plugins = pluginsDirectory();
		assertFalse(Files.exists(plugins.resolve(chosenZip.getFileName())),
			"the zip was copied although the user said No");
		assertFalse(Files.exists(plugins.resolve("obfuscation-plugin-1.0.0")),
			"the zip was unpacked although the user said No");
		assertFalse(PluginZipConsent.in(configurationDirectory()).isAccepted(sha256),
			"the content was recorded although the user said No");
		close(settings);
	}

	@Test
	@DisplayName("answering Yes records the content, installs the zip and loads the plugin as unsigned, installed by the user")
	void anUnsignedZip_answeredWithYes_isRecordedInstalledAndLoaded() throws Exception
	{
		Path chosenZip = unsignedCopyOfTheObfuscationZip();
		String sha256 = sha256Of(chosenZip);
		DialogFixture settings = openTheSettings("answered-yes");
		JTable table = settings.table("tblPlugins").target();

		chooseAndAnswer(settings, chosenZip, "Yes");

		Pause.pause(new Condition("obfuscation plugin listed and started")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(() -> {
					int row = findPluginRow(table, "obfuscation");
					return row >= 0 && "STARTED".equals(String.valueOf(table.getValueAt(row, 2)));
				});
			}
		}, 15000);
		int row = GuiActionRunner.execute(() -> findPluginRow(table, "obfuscation"));
		assertEquals("unsigned, installed by you",
			GuiActionRunner.execute(() -> String.valueOf(table.getValueAt(row, 3))));
		assertTrue(PluginZipConsent.in(configurationDirectory()).isAccepted(sha256),
			"the accepted content is in the consent record");
		assertTrue(Files.isRegularFile(pluginsDirectory().resolve(chosenZip.getFileName())),
			"the zip is installed");
		assertFalse(Files.exists(pluginsDirectory().resolve(chosenZip.getFileName() + ".asc")),
			"there is no signature to install");
		close(settings);
	}

	private Path unsignedCopyOfTheObfuscationZip() throws Exception
	{
		TestPrerequisites.requireBuiltPluginZip(OBFUSCATION_ZIP);
		Path chosen = Files.createDirectories(tempHome.toPath().resolve("chosen"))
			.resolve(OBFUSCATION_ZIP.getFileName());
		Files.copy(OBFUSCATION_ZIP, chosen);
		return chosen;
	}

	private DialogFixture openTheSettings(final String name) throws Exception
	{
		File databaseFile = new File(tempHome, "install-unsigned-" + name + ".mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		return signInWithExistingDatabase(databaseFile, MASTER_PASSWORD).openSettingsDialog();
	}

	/**
	 * Chooses the zip, waits for the question, reads its message, presses the named button and
	 * returns the message
	 */
	private String chooseAndAnswer(final DialogFixture settings, final Path zip,
		final String button)
	{
		SwingUtilities.invokeLater(() -> settings.button("btnInstallPlugin").target().doClick());
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		File zipFile = zip.toFile().getAbsoluteFile();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(zipFile);
			fileChooser.approveSelection();
		});
		JOptionPaneFixture question = JOptionPaneFinder.findOptionPane()
			.withTimeout(15, TimeUnit.SECONDS).using(robot);
		String[] titleAndMessage = GuiActionRunner.execute(() -> new String[] {
				((JDialog)SwingUtilities.getWindowAncestor(question.target())).getTitle(),
				String.valueOf(question.target().getMessage()) });
		assertEquals("Install an unsigned plugin?", titleAndMessage[0]);
		String message = titleAndMessage[1];
		question.buttonWithText(button).click();
		robot.waitForIdle();
		return message;
	}

	private void close(final DialogFixture settings)
	{
		GuiActionRunner.execute(() -> settings.button("btnCloseSettings").target().doClick());
		robot.waitForIdle();
	}

	private Path configurationDirectory()
	{
		return tempHome.toPath().resolve(".config/mystic-crypt-ui");
	}

	private Path pluginsDirectory()
	{
		return configurationDirectory().resolve("plugins");
	}

	private static int findPluginRow(final JTable table, final String idFragment)
	{
		for (int row = 0; row < table.getRowCount(); row++)
		{
			Object id = table.getValueAt(row, 0);
			if (id != null && id.toString().toLowerCase().contains(idFragment))
			{
				return row;
			}
		}
		return -1;
	}

	private static String sha256Of(final Path file) throws Exception
	{
		return HexFormat.of()
			.formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
	}
}
