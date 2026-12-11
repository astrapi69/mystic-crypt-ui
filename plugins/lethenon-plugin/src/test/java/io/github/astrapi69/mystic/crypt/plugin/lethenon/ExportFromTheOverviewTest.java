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

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JMenuItem;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.lethenon.Wallet;

/**
 * The export of its own (A7 of #804, the maintainer's decision of 10 December 2026): the overview's
 * "More ..." has "Export the wallet file ...", which goes straight to the sealed file, with the
 * proposed name {@code lethenon-<network>.lethwf} and the box "Understood, write the file" of step
 * 3 of the backup; "Back up" stays the button for the everyday case.
 */
class ExportFromTheOverviewTest
{

	private static final String EXPORT = "Export the wallet file ...";

	@TempDir
	Path directory;

	private final List<LethenonTool> opened = new ArrayList<>();

	private LethenonVault vault;

	private char[] password;

	private Wallet wallet;

	private UUID id;

	@BeforeEach
	void aVaultWithOneWallet()
	{
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
		password = ThrowawayPasswords.next();
		wallet = Wallet.create();
		id = vault.restore(wallet.phrase().toCharArray(), password.clone(), WalletNetwork.TESTNET);
	}

	private LethenonWalletPanel window()
	{
		return new LethenonWalletPanel(vault, Locale.ENGLISH, Runnable::run, Runnable::run,
			opened::add);
	}

	@Test
	@DisplayName("\"Export the wallet file ...\" goes straight to the sealed file, under a title of its own, with the box not ticked")
	void theEntry_goesStraightToTheFile()
	{
		LethenonWalletPanel panel = window();
		JMenuItem entry = exportEntry(panel);

		entry.doClick();

		LethenonBackupPanel export = panel.getBackupPanel();
		assertEquals(WalletView.BACKUP, panel.getModelObject().getView());
		assertEquals(BackupStep.EXPORT, export.getModelObject().getStep());
		assertEquals("Export the wallet file", textOf(export, "lblExportTitle"));
		assertFalse(export.getModelObject().isExportUnderstood(), "the box starts not ticked");
		assertEquals(List.of(), opened, "no tool window is opened for it");
		assertEquals("write the sealed wallet file to a place outside the vault, for example a "
			+ "USB stick", entry.getToolTipText());
		assertEquals("mnuExportWalletFile", entry.getName());
	}

	@Test
	@DisplayName("the export of its own writes the sealed file of the chosen wallet, which its password opens, and \"Done\" goes back to the overview")
	void theExport_writesTheSealedFileOfTheChosenWallet() throws Exception
	{
		LethenonWalletPanel panel = window();
		exportEntry(panel).doClick();
		LethenonBackupPanel export = panel.getBackupPanel();
		Path target = directory.resolve("lethenon-testnet.lethwf");
		export.getModelObject().setExportUnderstood(true);
		export.getModelObject().setExportFile(target.toString());

		export.onExportConfirmed();

		assertTrue(Files.isRegularFile(target), textOf(export, "txtBackupRefusal"));
		assertEquals(64, export.getModelObject().getChecksum().length());
		assertEquals(wallet.address().toText(),
			LethenonWallets.open(target, password.clone()).address().toText(),
			"the file is the chosen wallet, sealed with its password");
		export.onDone();
		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
	}

	@Test
	@DisplayName("the export of its own writes nothing before the box is ticked, and proposes lethenon-<network>.lethwf")
	void theExport_writesNothingBeforeTheBoxIsTicked()
	{
		LethenonWalletPanel panel = window();
		exportEntry(panel).doClick();
		LethenonBackupPanel export = panel.getBackupPanel();
		Path target = directory.resolve("not-yet.lethwf");
		export.getModelObject().setExportFile(target.toString());

		export.onExportConfirmed();

		assertFalse(Files.exists(target), "the file was written with the box not ticked");
		assertEquals(new File(System.getProperty("user.home"), "lethenon-testnet.lethwf"),
			export.proposedExportFile());
	}

	@Test
	@DisplayName("after an export of its own, \"Back up\" reaches step 3 under the backup's own title again")
	void theBackup_keepsItsTitle_afterAnExportOfItsOwn()
	{
		LethenonWalletPanel panel = window();
		exportEntry(panel).doClick();
		LethenonBackupPanel assistant = panel.getBackupPanel();
		assistant.onDone();

		panel.onBackup();
		assistant.getModelObject().setPassword(password.clone());
		assistant.onUnsealConfirmed();
		assistant.onWrittenDown();
		String[] words = wallet.phrase().split(" ");
		int[] positions = assistant.getModelObject().getPositions();
		assistant.getModelObject().setAnswer1(words[positions[0] - 1]);
		assistant.getModelObject().setAnswer2(words[positions[1] - 1]);
		assistant.getModelObject().setAnswer3(words[positions[2] - 1]);
		assistant.onQuestionConfirmed();

		assertEquals(BackupStep.EXPORT, assistant.getModelObject().getStep());
		assertEquals("Backup, step 3 of 3: the wallet file on a stick",
			textOf(assistant, "lblExportTitle"));
	}

	@Test
	@DisplayName("the export is the chosen wallet's: it starts on the wallet the overview shows")
	void theExport_startsOnTheChosenWallet()
	{
		LethenonWalletPanel panel = window();

		exportEntry(panel).doClick();

		assertEquals(id, panel.getModelObject().getChosen().id());
		assertEquals(new File(System.getProperty("user.home"), "lethenon-testnet.lethwf"),
			panel.getBackupPanel().proposedExportFile(),
			"the proposed name carries the chosen wallet's network");
	}

	private static JMenuItem exportEntry(final LethenonWalletPanel panel)
	{
		JButton more = Windows.component(panel, "btnMore", JButton.class);
		return Stream.of(more.getComponentPopupMenu().getComponents())
			.filter(JMenuItem.class::isInstance).map(JMenuItem.class::cast)
			.filter(item -> EXPORT.equals(item.getText())).findFirst().orElseThrow(
				() -> new AssertionError("the overview's \"More ...\" offers no " + EXPORT));
	}
}
