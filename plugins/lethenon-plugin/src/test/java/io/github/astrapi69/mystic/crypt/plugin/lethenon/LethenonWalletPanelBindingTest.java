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
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;

import javax.swing.JLabel;
import javax.swing.JTextField;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletFile;

/**
 * The wallet window of the lethenon plugin (#680), read through its model and the names of its
 * components: the empty state "no wallet yet" with its three ways in, creating a wallet with its 24
 * words shown once, taking a wallet file over, restoring from the words, the overview of a wallet,
 * and what the window does when the vault locks.
 */
class LethenonWalletPanelBindingTest
{

	@TempDir
	Path directory;

	private InMemoryVaultAccess access;

	private LethenonVault vault;

	@BeforeEach
	void aConnectedVault()
	{
		access = new InMemoryVaultAccess();
		vault = new LethenonVault();
		vault.connect(access);
	}

	private LethenonWalletPanel window()
	{
		return new LethenonWalletPanel(vault, Locale.ENGLISH);
	}

	/**
	 * The overview shows the wallet with that address: the model holds it as the entry records it,
	 * the field shows it short (A3 of #804) and written for the wallet's network (#924)
	 */
	private static void assertShowsTheAddress(final LethenonWalletPanel panel, final Wallet wallet,
		final String chainIdentifier)
	{
		assertEquals(wallet.address().toText(), panel.getModelObject().getChosen().address());
		assertEquals(
			LongValues.shortened(AddressText.of(wallet.address(), chainIdentifier), Locale.ENGLISH),
			textOf(panel, "txtAddress"));
	}

	@Test
	@DisplayName("a vault without a wallet shows \"No wallet in the vault yet\" and the three ways to get one")
	void anEmptyVault_showsTheEmptyState()
	{
		LethenonWalletPanel panel = window();

		assertEquals(WalletView.EMPTY, panel.getModelObject().getView());
		assertEquals("No wallet in the vault yet", textOf(panel, "lblEmptyTitle"));
		assertEquals(List.of(), Windows.withoutATooltip(panel),
			"every field and button explains itself");
	}

	@Test
	@DisplayName("without an open vault the window says so and offers no wallet action")
	void withoutAVault_theWindowOffersNothing()
	{
		access.available = false;

		LethenonWalletPanel panel = window();

		assertEquals(WalletView.NO_VAULT, panel.getModelObject().getView());
		assertEquals("The vault is locked", textOf(panel, "lblNoVaultTitle"));
	}

	@Test
	@DisplayName("creating shows the 24 words once in the backup assistant; after its three steps the overview shows the wallet with the notice that the backup is not checked")
	void creating_showsTheWordsOnce_thenTheOverview()
	{
		LethenonWalletPanel panel = window();
		panel.onCreate();
		assertEquals(WalletView.CREATE, panel.getModelObject().getView());
		char[] password = ThrowawayPasswords.next();
		char[] typed = password.clone();
		panel.getModelObject().setPassword(typed);
		panel.getModelObject().setPasswordRepeated(password.clone());

		panel.onCreateConfirmed();

		assertEquals(WalletView.BACKUP, panel.getModelObject().getView());
		assertEquals(BackupStep.WORDS, panel.getBackupPanel().getModelObject().getStep());
		assertArrayEquals(new char[typed.length], typed, "the typed password is overwritten");
		char[] words = panel.getBackupPanel().getModelObject().getShownWords();
		List<String> shown = new ArrayList<>();
		for (int position = 1; position <= 24; position++)
		{
			shown.add(textOf(panel, "lblWord" + position).replaceFirst("^\\d+\\. ", ""));
		}
		assertEquals(new String(words), String.join(" ", shown));
		Wallet created = Wallet.fromPhrase(new String(words));

		List<String> phrase = List.of(new String(words).split(" "));
		LethenonBackupPanel backup = panel.getBackupPanel();
		backup.onWrittenDown();
		int[] positions = backup.getModelObject().getPositions();
		backup.getModelObject().setAnswer1(phrase.get(positions[0] - 1));
		backup.getModelObject().setAnswer2(phrase.get(positions[1] - 1));
		backup.getModelObject().setAnswer3(phrase.get(positions[2] - 1));
		backup.onQuestionConfirmed();
		backup.onDone();

		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertArrayEquals(new char[words.length], words, "the words are overwritten");
		assertEquals("Your backup is not checked yet. Check your 24 words once, then you know "
			+ "you can restore the wallet.", textOf(panel, "txtBackupNotice"));
		assertTrue(textOf(panel, "lblWord1").isEmpty(), "no word is left on the screen");
		assertShowsTheAddress(panel, created, Chain.TEST_IDENTIFIER);
		assertEquals("TESTNET", textOf(panel, "lblNetworkBadge"));
		assertEquals("lethenon wallet (testnet)", panel.getModelObject().getChosen().title());
	}

	@Test
	@DisplayName("cancelling while the words are shown creates no wallet")
	void cancellingTheWords_createsNoWallet()
	{
		LethenonWalletPanel panel = window();
		panel.onCreate();
		char[] password = ThrowawayPasswords.next();
		panel.getModelObject().setPassword(password.clone());
		panel.getModelObject().setPasswordRepeated(password.clone());
		panel.onCreateConfirmed();
		char[] words = panel.getBackupPanel().getModelObject().getShownWords();

		panel.getBackupPanel().onWordsCancelled();

		assertEquals(WalletView.EMPTY, panel.getModelObject().getView());
		assertEquals(List.of(), vault.wallets());
		assertArrayEquals(new char[words.length], words);
	}

	@Test
	@DisplayName("two different passwords are refused with a sentence, and nothing is created")
	void differentPasswords_areRefused()
	{
		LethenonWalletPanel panel = window();
		panel.onCreate();
		panel.getModelObject().setPassword(ThrowawayPasswords.next());
		panel.getModelObject().setPasswordRepeated(ThrowawayPasswords.next());

		panel.onCreateConfirmed();

		assertEquals(WalletView.CREATE, panel.getModelObject().getView());
		assertEquals("The two passwords are not the same. Type them again.",
			textOf(panel, "txtRefusal"));
		assertEquals(List.of(), vault.wallets());
	}

	@Test
	@DisplayName("restoring names a mistyped word with its position, and restores the corrected words")
	void restoring_namesAMistypedWord_thenRestores()
	{
		Wallet lost = Wallet.create();
		List<String> words = new ArrayList<>(List.of(lost.phrase().split(" ")));
		words.set(11, "qqq");
		LethenonWalletPanel panel = window();
		panel.onRestore();
		char[] password = ThrowawayPasswords.next();
		panel.getModelObject().setPassword(password.clone());
		panel.getModelObject().setPasswordRepeated(password.clone());
		panel.getModelObject().setWords(words);

		panel.onRestoreConfirmed();

		assertEquals(WalletView.RESTORE, panel.getModelObject().getView());
		assertEquals(
			"Word 12, \"qqq\", is not in the word list. Check your note for a typing error.",
			textOf(panel, "txtRefusal"));

		panel.getModelObject().setWords(List.of(lost.phrase().split(" ")));
		panel.onRestoreConfirmed();

		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertShowsTheAddress(panel, lost, Chain.TEST_IDENTIFIER);
		assertEquals(List.of(), panel.getModelObject().getWords(), "the typed words are cleared");
	}

	/**
	 * Cancel overwrites a form's typed password, in every form that has one: the buffer it was
	 * typed into is zero-filled, not only dropped (#801)
	 */
	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("formsWithAPassword")
	void cancellingAForm_overwritesItsPassword(final Consumer<LethenonWalletPanel> open)
	{
		vault.restore(Wallet.create().phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		LethenonWalletPanel panel = window();
		open.accept(panel);
		char[] typed = ThrowawayPasswords.next();
		char[] asTyped = typed.clone();
		panel.getModelObject().setPassword(typed);

		panel.onFormCancelled();

		assertArrayEquals(new char[asTyped.length], typed, "the typed password is overwritten");
		assertEquals(0, panel.getModelObject().getPassword().length);
	}

	/** The four forms of the wallet window that ask for a password (#801) */
	static Stream<Arguments> formsWithAPassword()
	{
		return Stream.of(
			Arguments.argumentSet("Create a wallet",
				(Consumer<LethenonWalletPanel>)LethenonWalletPanel::onCreate),
			Arguments.argumentSet("Take a wallet file over",
				(Consumer<LethenonWalletPanel>)LethenonWalletPanel::onTakeOver),
			Arguments.argumentSet("Restore from 24 words",
				(Consumer<LethenonWalletPanel>)LethenonWalletPanel::onRestore),
			Arguments.argumentSet("Check incoming payments",
				(Consumer<LethenonWalletPanel>)LethenonWalletPanel::onCheckIncoming));
	}

	@Test
	@DisplayName("Cancel in \"Restore from 24 words\" empties the typed words, and the form opens again empty")
	void cancellingTheRestore_emptiesTheWords()
	{
		String phrase = Wallet.create().phrase();
		LethenonWalletPanel panel = window();
		panel.onRestore();
		Windows.paste(panel, "txtWords1", phrase);

		panel.onFormCancelled();
		panel.onRestore();

		assertEquals(List.of(), panel.getModelObject().getWords(),
			"the words leave with the form (#801)");
		for (int position = 1; position <= 24; position++)
		{
			assertEquals("", textOf(panel, "txtWords" + position), "field " + position);
		}
	}

	@Test
	@DisplayName("a phrase pasted into any of the 24 fields of the restore fills them all and restores the wallet")
	void restoring_fromAPastedPhrase_restoresTheWallet()
	{
		Wallet lost = Wallet.create();
		LethenonWalletPanel panel = window();
		panel.onRestore();
		char[] password = ThrowawayPasswords.next();
		panel.getModelObject().setPassword(password.clone());
		panel.getModelObject().setPasswordRepeated(password.clone());

		Windows.paste(panel, "txtWords9", lost.phrase());

		assertEquals(lost.phrase().split(" ")[23], textOf(panel, "txtWords24"));
		panel.onRestoreConfirmed();

		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertShowsTheAddress(panel, lost, Chain.TEST_IDENTIFIER);
		JLabel qr = Windows.component(panel, "lblAddressQr", JLabel.class);
		assertTrue(qr.isVisible(), "the overview shows the address as a QR code (#874)");
		assertEquals(
			AddressQrCode.imageOf(AddressText.of(lost.address(), Chain.TEST_IDENTIFIER))
				.orElseThrow().getWidth(),
			qr.getIcon().getIconWidth(), "the code of the address the overview shows");
		assertEquals("", textOf(panel, "txtWords1"), "the typed words are cleared");
	}

	@Test
	@DisplayName("the restore names a word that is not in the word list as soon as its field is left, before Restore is pressed")
	void theRestore_namesAnUnknownWord_whenItsFieldIsLeft()
	{
		LethenonWalletPanel panel = window();
		panel.onRestore();
		Windows.component(panel, "txtWords12", JTextField.class).setText("qqq");

		Windows.leave(panel, "txtWords12");

		assertEquals(WalletView.RESTORE, panel.getModelObject().getView());
		assertTrue(Windows.shows(panel, "txtRefusal"));
		assertEquals(
			"Word 12, \"qqq\", is not in the word list. Check your note for a typing error.",
			textOf(panel, "txtRefusal"));

		Windows.component(panel, "txtWords12", JTextField.class).setText("abandon");

		assertEquals("", textOf(panel, "txtRefusal"), "the sentence goes with the mistake");
	}

	@Test
	@DisplayName("taking a wallet file over lists the wallet and leaves the file where it was")
	void takingAFileOver_listsTheWallet() throws Exception
	{
		Wallet existing = Wallet.create();
		Path file = directory.resolve("my.lethwf");
		char[] password = ThrowawayPasswords.next();
		WalletFile.write(file, existing, password.clone());
		LethenonWalletPanel panel = window();
		panel.onTakeOver();
		panel.getModelObject().setWalletFile(file.toString());
		panel.getModelObject().setPassword(password.clone());

		panel.onTakeOverConfirmed();

		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertShowsTheAddress(panel, existing, Chain.TEST_IDENTIFIER);
		assertTrue(Files.exists(file));
		assertTrue(textOf(panel, "txtNotice").contains("my.lethwf"), textOf(panel, "txtNotice"));
	}

	@Test
	@DisplayName("a wrong password for a wallet file is refused with the file's name, and nothing is taken over")
	void aWrongPasswordForAFile_isRefused() throws Exception
	{
		Path file = directory.resolve("other.lethwf");
		WalletFile.write(file, Wallet.create(), ThrowawayPasswords.next());
		LethenonWalletPanel panel = window();
		panel.onTakeOver();
		panel.getModelObject().setWalletFile(file.toString());
		panel.getModelObject().setPassword(ThrowawayPasswords.next());

		panel.onTakeOverConfirmed();

		assertEquals(WalletView.TAKE_OVER, panel.getModelObject().getView());
		assertTrue(textOf(panel, "txtRefusal").contains("other.lethwf"),
			textOf(panel, "txtRefusal"));
		assertEquals(List.of(), vault.wallets());
	}

	@Test
	@DisplayName("when the vault locks while the words are shown, they are overwritten and the window shows the locked state")
	void lockingWhileTheWordsAreShown_overwritesThem()
	{
		LethenonWalletPanel panel = window();
		panel.onCreate();
		char[] password = ThrowawayPasswords.next();
		panel.getModelObject().setPassword(password.clone());
		panel.getModelObject().setPasswordRepeated(password.clone());
		panel.onCreateConfirmed();
		char[] words = panel.getBackupPanel().getModelObject().getShownWords();

		access.available = false;
		vault.vaultClosing();

		assertEquals(WalletView.NO_VAULT, panel.getModelObject().getView());
		assertArrayEquals(new char[words.length], words);
		assertTrue(textOf(panel, "lblWord1").isEmpty());
	}

	@Test
	@DisplayName("a vault with wallets opens on the overview of the first, and another one can be chosen")
	void aVaultWithWallets_showsTheOverview()
	{
		vault.restore(Wallet.create().phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		Wallet second = Wallet.create();
		vault.restore(second.phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.MAINNET);

		LethenonWalletPanel panel = window();

		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertEquals(2, panel.getModelObject().getWallets().size());
		panel.choose(panel.getModelObject().getWallets().get(1));
		assertShowsTheAddress(panel, second, Chain.IDENTIFIER);
		assertEquals("MAIN NETWORK", textOf(panel, "lblNetworkBadge"));
		assertFalse(panel.getModelObject().getChosen().title().isEmpty());
	}

	@Test
	@DisplayName("\"Check my backup\" with the right 24 words takes the notice away, and the overview shows the wallet again")
	void aMatchingCheck_takesTheNoticeAway()
	{
		Wallet restored = Wallet.create();
		vault.restore(restored.phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		LethenonWalletPanel panel = window();
		assertFalse(textOf(panel, "txtBackupNotice").isEmpty(), "the notice shows before a check");

		panel.onBackupCheck();
		assertEquals(WalletView.BACKUP, panel.getModelObject().getView());
		panel.getBackupPanel().getModelObject()
			.setCheckWords(List.of(restored.phrase().split(" ")));
		panel.getBackupPanel().onCheckConfirmed();
		panel.getBackupPanel().onDone();

		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertEquals("", textOf(panel, "txtBackupNotice"));
	}
}
