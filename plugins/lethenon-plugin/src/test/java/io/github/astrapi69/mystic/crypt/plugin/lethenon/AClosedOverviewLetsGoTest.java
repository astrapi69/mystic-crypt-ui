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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import javax.swing.JInternalFrame;
import javax.swing.JPasswordField;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * An overview that is closed for good takes along what was typed into it and a new wallet whose
 * words were not confirmed, and the vault has nothing to do with it any more
 */
class AClosedOverviewLetsGoTest
{

	@TempDir
	Path configuration;

	private final InMemoryVaultAccess entries = new InMemoryVaultAccess();

	private LethenonVault vault;

	private JInternalFrame frame;

	private LethenonWalletPanel overview;

	@BeforeEach
	void anOverviewInItsWindow()
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		vault = new LethenonVault();
		vault.connect(entries);
		overview = new LethenonWalletPanel(vault, Locale.ENGLISH);
		frame = new JInternalFrame();
		frame.setContentPane(overview);
		overview.addNotify();
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private char[] createUpToTheWords()
	{
		overview.onCreate();
		char[] password = ThrowawayPasswords.next();
		overview.getModelObject().setPassword(password.clone());
		overview.getModelObject().setPasswordRepeated(password.clone());
		overview.onCreateConfirmed();
		assertEquals(1, entries.stored.size(), "the wallet is in the vault while its words show");
		return overview.getBackupPanel().getModelObject().getShownWords();
	}

	@Test
	@DisplayName("a window closed while the 24 words are shown takes the new wallet back, as Cancel does, and overwrites the words")
	void aWindowClosedOnTheWords_takesTheWalletBack()
	{
		char[] words = createUpToTheWords();

		frame.dispose();

		assertEquals(List.of(), entries.stored);
		assertArrayEquals(new char[words.length], words);
	}

	@Test
	@DisplayName("a window that is minimised and restored goes on showing the words of the new wallet")
	void aMinimisedWindow_keepsTheWordsAndTheWallet()
	{
		char[] words = createUpToTheWords();
		char[] shown = words.clone();

		overview.removeNotify();
		overview.addNotify();

		assertEquals(1, entries.stored.size());
		assertArrayEquals(shown, words);
	}

	@Test
	@DisplayName("a password typed into a form is overwritten when the window is closed")
	void aClosedWindow_overwritesATypedPassword()
	{
		overview.onCreate();
		char[] typed = ThrowawayPasswords.next();
		Windows.component(overview, "txtCreatePassword", JPasswordField.class)
			.setText(new String(typed));
		assertArrayEquals(typed, overview.getModelObject().getPassword());

		frame.dispose();

		assertArrayEquals(new char[0], overview.getModelObject().getPassword());
		assertArrayEquals(new char[0],
			Windows.component(overview, "txtCreatePassword", JPasswordField.class).getPassword());
	}

	@Test
	@DisplayName("a wallet of the vault stays there when the window is closed and when the vault closes after that, and a closed window is not told")
	void aClosedWindow_isNotToldThatTheVaultCloses()
	{
		vault.restore(Wallet.create().phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		overview.onReload();

		frame.dispose();
		assertEquals(1, entries.stored.size());
		vault.vaultClosing();

		assertEquals(1, entries.stored.size());
		assertEquals(1, overview.getModelObject().getWallets().size(),
			"the closed window went on following the vault");
	}
}
