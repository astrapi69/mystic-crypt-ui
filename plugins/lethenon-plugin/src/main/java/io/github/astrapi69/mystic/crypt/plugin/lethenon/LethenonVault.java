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

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletScan;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryAttachments;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultExport;

/**
 * The lethenon wallets of the open vault, reached through the access the host hands this plugin
 * (#677): only entries marked {@code lethenon.wallet} are visible here. The windows ask this class,
 * and it tells them when the vault is about to lock or close; it keeps no unsealed wallet itself.
 */
final class LethenonVault
{

	private static final Logger LOGGER = Logger.getLogger(LethenonVault.class.getName());

	private static final LethenonVault CURRENT = new LethenonVault();

	private volatile AddressMismatchQuestion addressQuestion = AddressMismatchQuestion.NOBODY;

	private final List<Runnable> closingListeners = new CopyOnWriteArrayList<>();

	private final List<Consumer<Optional<VaultWallet>>> walletListeners = new CopyOnWriteArrayList<>();

	/** The wallet the overview shows: the session's wallet, which every window follows (#697) */
	private volatile VaultWallet chosen;

	private volatile VaultAccess access;

	/**
	 * The plugin's one view of the vault, connected by {@link LethenonVaultContribution}
	 *
	 * @return the current view
	 */
	static LethenonVault current()
	{
		return CURRENT;
	}

	/**
	 * Takes the access the host hands over
	 *
	 * @param access
	 *            the access bound to {@code lethenon.wallet}
	 */
	void connect(final VaultAccess access)
	{
		this.access = access;
	}

	/**
	 * @return whether a vault is open and unlocked
	 */
	boolean isAvailable()
	{
		VaultAccess current = access;
		return current != null && current.isAvailable();
	}

	/**
	 * The wallets of the open vault, in the vault's order
	 *
	 * @return the wallets, empty when there is no vault or no wallet in it
	 */
	List<VaultWallet> wallets()
	{
		if (!isAvailable())
		{
			return List.of();
		}
		return access.entries().stream()
			.filter(entry -> VaultWalletEntry.reading(entry, WalletVault::isWallet))
			.map(entry -> listed(entry)).toList();
	}

	/**
	 * The line the host shows before something leaves the vault (#810, decision 4 of
	 * docs/decisions/lethenon-wallet-in-vault-2026-10-30.md). A KDBX export holds the sealed
	 * wallets, and the line names the words when a wallet keeps them in the vault; a saved
	 * attachment is one sealed wallet. The words are counted from the property names only, no value
	 * is read
	 *
	 * @param export
	 *            what leaves the vault
	 * @param locale
	 *            the language of the line
	 * @return the line, or empty for an export of a vault without wallets
	 */
	Optional<String> exportNotice(final VaultExport export, final Locale locale)
	{
		if (export == VaultExport.ATTACHMENT)
		{
			return Optional.of(LethenonMessages.getString("lethenon.export.attachment",
				"This file is a sealed lethenon wallet. The wallet password is needed to use it; the 24 words are not in it.",
				locale));
		}
		List<MysticCryptEntryModelBean> walletEntries = isAvailable()
			? access.entries()
			: List.of();
		if (walletEntries.isEmpty())
		{
			return Optional.empty();
		}
		long keepingTheirWords = walletEntries.stream().filter(LethenonVault::keepsItsWords)
			.count();
		if (keepingTheirWords == 0)
		{
			return Optional.of(LethenonMessages.getString("lethenon.export.database",
				"The file contains sealed lethenon wallets. The wallet password is needed to use them; the 24 words are not in the file.",
				locale));
		}
		return Optional.of(LethenonMessages.format("lethenon.export.database.words",
			"The file contains sealed lethenon wallets, and the 24 words of {0,number,integer} of them in a protected field: whoever can open the file has these wallets, also without the wallet password.",
			locale, keepingTheirWords));
	}

	/**
	 * The line before chosen entries leave the vault in a KeePass file of their own (#1118). It
	 * speaks of the given entries only, as they go into the file: a wallet whose attachment was
	 * left out is not in the file sealed, and one whose custom fields were left out does not carry
	 * its words there
	 *
	 * @param export
	 *            what leaves the vault, {@link VaultExport#SELECTED_ENTRIES}; any other kind gets
	 *            the line of {@link #exportNotice(VaultExport, Locale)}
	 * @param exported
	 *            the wallet entries as they are written to the file
	 * @param locale
	 *            the language of the line
	 * @return the line, or empty when the file holds neither a sealed wallet nor the words of one
	 */
	Optional<String> exportNotice(final VaultExport export,
		final List<MysticCryptEntryModelBean> exported, final Locale locale)
	{
		if (export != VaultExport.SELECTED_ENTRIES)
		{
			return exportNotice(export, locale);
		}
		long sealed = exported.stream()
			.filter(
				entry -> VaultEntryAttachments.contentOf(entry, WalletVault.ATTACHMENT).isPresent())
			.count();
		long keepingTheirWords = exported.stream().filter(LethenonVault::keepsItsWords).count();
		if (keepingTheirWords > 0 && sealed == 0)
		{
			return Optional.of(LethenonMessages.format("lethenon.export.selected.words",
				"The file contains the 24 words of {0,number,integer} lethenon wallets in a protected field: whoever can open the file can restore these wallets.",
				locale, keepingTheirWords));
		}
		if (keepingTheirWords > 0)
		{
			return Optional.of(LethenonMessages.format("lethenon.export.database.words",
				"The file contains sealed lethenon wallets, and the 24 words of {0,number,integer} of them in a protected field: whoever can open the file has these wallets, also without the wallet password.",
				locale, keepingTheirWords));
		}
		if (sealed > 0)
		{
			return Optional.of(LethenonMessages.getString("lethenon.export.database",
				"The file contains sealed lethenon wallets. The wallet password is needed to use them; the 24 words are not in the file.",
				locale));
		}
		return Optional.empty();
	}

	private static boolean keepsItsWords(final MysticCryptEntryModelBean entry)
	{
		return entry.getProperties().stream()
			.anyMatch(property -> WalletInVault.MNEMONIC.equals(property.getKey()));
	}

	/**
	 * Creates a new wallet in the vault
	 *
	 * @param network
	 *            the network the wallet is meant for
	 * @param password
	 *            the wallet password
	 * @return the created wallet, whose words the caller shows once and then closes
	 */
	NewWallet create(final WalletNetwork network, final char[] password)
	{
		VaultAccess target = requireAccess();
		CreatedWallet created = WalletVault.create(network.hint(), password);
		try
		{
			return new NewWallet(store(target, created.entry()), created.words());
		}
		catch (final RuntimeException refused)
		{
			// the words of a wallet that never reached the vault are overwritten before the refusal
			// goes on
			created.close();
			throw refused;
		}
	}

	/**
	 * Takes back a creation the user cancelled while the words were shown: the entry leaves the
	 * vault and the words are overwritten
	 *
	 * @param created
	 *            the wallet {@link #create} returned
	 */
	void discard(final NewWallet created)
	{
		try (created)
		{
			requireAccess().remove(created.id());
		}
	}

	/**
	 * Takes a wallet file over into the vault; the file is only read
	 *
	 * @param walletFile
	 *            the file
	 * @param password
	 *            its password
	 * @param network
	 *            the network the wallet is meant for
	 * @return the identifier of the wallet's new entry
	 * @throws IOException
	 *             if the file cannot be read
	 */
	UUID takeOver(final Path walletFile, final char[] password, final WalletNetwork network)
		throws IOException
	{
		VaultAccess target = requireAccess();
		return store(target, WalletVault.takeOver(walletFile, password, network.hint()));
	}

	/**
	 * Restores a wallet from its 24 words into the vault
	 *
	 * @param words
	 *            the words
	 * @param password
	 *            the new wallet password
	 * @param network
	 *            the network the wallet is meant for
	 * @return the identifier of the wallet's new entry
	 */
	UUID restore(final char[] words, final char[] password, final WalletNetwork network)
	{
		VaultAccess target = requireAccess();
		return store(target, WalletVault.restore(words, password, network.hint()));
	}

	/**
	 * Unseals a wallet of the vault in memory, for one action
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param password
	 *            the wallet password
	 * @return the wallet, with what its entry records about it and is not true; the caller closes
	 *         it
	 */
	UnsealedWallet open(final UUID id, final char[] password)
	{
		MysticCryptEntryModelBean entry = entryOf(requireAccess(), id);
		UnsealedWallet unsealed = VaultWalletEntry.reading(entry,
			wallet -> WalletVault.unseal(wallet, password));
		unsealed.closeIfThisFails(() -> correctTheEntry(id, entry, unsealed));
		return unsealed;
	}

	/** Adds the account key an older entry lacks, and asks about what the entry records wrongly */
	private void correctTheEntry(final UUID id, final MysticCryptEntryModelBean entry,
		final UnsealedWallet unsealed)
	{
		boolean recordsAnAccountKey = VaultWalletEntry.reading(entry,
			WalletVault::recordsAnAccountKey);
		unsealed.addressMismatch().ifPresent(mismatch -> answer(id, mismatch));
		if (!recordsAnAccountKey)
		{
			// an entry from before #700: the public key it lacks is added now that the wallet is
			// open
			recordTheAccountKey(id, unsealed.wallet());
		}
		if (unsealed.accountKeyDiffers()
			&& addressQuestion.askAboutTheAccountKey() == AddressMismatchQuestion.Answer.REPLACE)
		{
			recordTheAccountKey(id, unsealed.wallet());
			tellTheWindowsWhenChosen(id);
		}
	}

	private void recordTheAccountKey(final UUID id, final Wallet wallet)
	{
		String key = WalletVault.mlDsaAccountOf(wallet);
		change(id,
			entry -> entry.setProperty(WalletEntry.ACCOUNT_ML_DSA, key.toCharArray(), false));
	}

	private void tellTheWindowsWhenChosen(final UUID id)
	{
		if (chosen().filter(wallet -> wallet.id().equals(id)).isPresent())
		{
			choose(listed(entryOf(requireAccess(), id)));
		}
	}

	/**
	 * Replaces the address an entry records with the address of the wallet in its attachment, after
	 * the person confirmed it (#716, T6a), and tells the windows when it is the session's wallet
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param mismatch
	 *            the two addresses the person was shown
	 * @throws IllegalStateException
	 *             when the entry no longer records the address that was shown; nothing is replaced
	 */
	void useTheWalletsAddress(final UUID id, final AddressMismatch mismatch)
	{
		change(id, wallet -> {
			if (!mismatch.recorded().equals(wallet.addressForCheck()))
			{
				throw new IllegalStateException("the entry no longer records " + mismatch.recorded()
					+ " but " + wallet.addressForCheck() + "; nothing was replaced");
			}
			wallet.setProperty(WalletEntry.ADDRESS, mismatch.actual().toCharArray(), false);
		});
		tellTheWindowsWhenChosen(id);
	}

	/**
	 * Sets who is asked when an entry's address or its account key is not its wallet's (#716,
	 * #700); without it nothing is changed
	 *
	 * @param question
	 *            the question, with the dialogs in the application
	 */
	void askWhenTheAddressDiffers(final AddressMismatchQuestion question)
	{
		addressQuestion = question;
	}

	private void answer(final UUID id, final AddressMismatch mismatch)
	{
		if (addressQuestion.ask(mismatch) == AddressMismatchQuestion.Answer.REPLACE)
		{
			useTheWalletsAddress(id, mismatch);
		}
	}

	/**
	 * The one-time payments to the wallet's address, found with its private view key: the wallet is
	 * unsealed in memory for this scan only and nothing of it is kept
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param password
	 *            the wallet password; overwritten when the scan is done
	 * @param chainFile
	 *            the chain to scan
	 * @return how many payments came and what they add up to
	 * @throws IOException
	 *             if the chain cannot be read
	 */
	IncomingPayments incomingPayments(final UUID id, final char[] password, final Path chainFile)
		throws IOException
	{
		try (Wallet wallet = open(id, password).wallet())
		{
			ChainReplaySupport.Replayed replayed = ChainReplaySupport.replayed(chainFile);
			WalletScan scan = WalletScan.over(replayed.chain(), wallet.address(),
				wallet.viewKeyPair().getPrivate());
			return new IncomingPayments(scan.received().size(), scan.balance());
		}
		finally
		{
			Arrays.fill(password, '\0');
		}
	}

	/**
	 * The 24 words of a wallet again, for the backup on request: the wallet is unsealed in memory
	 * with its password and nothing is written
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param password
	 *            the wallet password
	 * @return the words, separated by spaces; the caller overwrites them
	 */
	char[] wordsOf(final UUID id, final char[] password)
	{
		try (Wallet wallet = open(id, password).wallet())
		{
			return wallet.phraseChars();
		}
	}

	/**
	 * Stores the words as a protected field of the wallet's entry, only when the person chose to
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param words
	 *            the 24 words, separated by spaces
	 * @param choice
	 *            the person's choice; keeping them out changes nothing
	 */
	void storeWords(final UUID id, final char[] words, final WordsChoice choice)
	{
		if (choice != WordsChoice.STORE_IN_VAULT)
		{
			return;
		}
		change(id, wallet -> WalletInVault.store(wallet, words, choice));
	}

	/**
	 * Whether the wallet's entry keeps the 24 words, read from the name of the property and never
	 * from its value (#821)
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @return whether {@code lethenon.mnemonic} is on the entry
	 */
	boolean keepsWords(final UUID id)
	{
		return keepsItsWords(entryOf(requireAccess(), id));
	}

	/**
	 * Removes the 24 words from the wallet's entry through {@link WalletInVault#remove}, which
	 * overwrites the plugin's copy of them; the vault's own copy is text, which is dropped and not
	 * overwritten (#821, #852)
	 *
	 * @param id
	 *            the wallet's entry identifier
	 */
	void removeWords(final UUID id)
	{
		change(id, WalletInVault::remove);
	}

	/**
	 * Checks typed words against the wallet's address; a match records today in
	 * {@code lethenon.backupVerified}, a mismatch changes nothing
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param typed
	 *            the words as typed
	 * @param today
	 *            the day of the check
	 * @return whether the words give the wallet's address
	 * @throws IllegalArgumentException
	 *             when the words are not 24 or one is not in the word list, naming it
	 */
	boolean checkBackup(final UUID id, final List<String> typed, final LocalDate today)
	{
		boolean matches = VaultWalletEntry.reading(entryOf(requireAccess(), id),
			wallet -> BackupCheck.checkAndRecord(typed, wallet, today));
		if (matches)
		{
			change(id, entry -> entry.setProperty(BackupReminder.VERIFIED,
				today.toString().toCharArray(), false));
		}
		return matches;
	}

	/**
	 * What the overview says about the wallet's backup
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param today
	 *            the day to compare the last check with
	 * @return not checked, current or due
	 */
	BackupState backupStateOf(final UUID id, final LocalDate today)
	{
		return VaultWalletEntry.reading(entryOf(requireAccess(), id),
			wallet -> BackupReminder.stateOf(wallet, today));
	}

	/**
	 * Writes the sealed wallet file to a place the person picked
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param target
	 *            the file to write; an existing one is never overwritten
	 * @param consent
	 *            whether the person confirmed the warning
	 * @return the SHA-256 of the file as read back, in hexadecimal
	 * @throws IOException
	 *             if the file exists or cannot be written or read back
	 */
	String export(final UUID id, final Path target, final ExportConsent consent) throws IOException
	{
		return VaultWalletEntry.reading(entryOf(requireAccess(), id),
			wallet -> WalletVault.export(wallet, target, consent));
	}

	/**
	 * Makes a wallet the session's wallet and tells every window
	 *
	 * @param wallet
	 *            the wallet the overview shows
	 */
	void choose(final VaultWallet wallet)
	{
		chosen = wallet;
		walletListeners.forEach(listener -> listener.accept(Optional.ofNullable(wallet)));
	}

	/**
	 * @return the session's wallet, empty while the overview shows none
	 */
	Optional<VaultWallet> chosen()
	{
		return Optional.ofNullable(chosen);
	}

	/**
	 * Registers what a window does when the session's wallet changes
	 *
	 * @param listener
	 *            told the new wallet, or empty when there is none
	 * @return what takes the listener away again, for a window that closes
	 */
	Runnable whenTheWalletChanges(final Consumer<Optional<VaultWallet>> listener)
	{
		walletListeners.add(listener);
		return () -> walletListeners.remove(listener);
	}

	/**
	 * Registers what a window does when the vault is about to lock or close
	 *
	 * @param listener
	 *            the window's reaction
	 * @return what takes the listener away again, for a window that was closed
	 */
	Runnable whenClosing(final Runnable listener)
	{
		closingListeners.add(listener);
		return () -> closingListeners.remove(listener);
	}

	/** Tells every window that the vault is about to lock or close */
	void vaultClosing()
	{
		closingListeners.forEach(Runnable::run);
		choose(null);
	}

	/**
	 * The transfers the wallet's entry keeps because they still wait for a block (#921)
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @return the transfers; none when the vault is not open, no longer holds the wallet, or a
	 *         later version of this plugin wrote them
	 */
	KeptTransfers keptTransfers(final UUID id)
	{
		return readKeptTransfers(id).orElse(KeptTransfers.none());
	}

	/**
	 * Lets the wallet's entry keep the transfers that wait next to a chain file. The accounts are
	 * read from the entry as it is now: signing with the second account may just have recorded it
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param chainFile
	 *            the chain file, whose blocks are not read
	 * @throws IOException
	 *             if the file cannot be read
	 */
	void keepWhatWaits(final UUID id, final Path chainFile) throws IOException
	{
		WalletTransfers waiting = WalletTransfers.of(ChainFiles.waiting(chainFile), List.of(),
			listed(entryOf(requireAccess(), id)).accounts());
		ChainFiles.madeAt(chainFile)
			.ifPresent(made -> keepTransfers(id, kept -> kept.after(made, waiting)));
	}

	/**
	 * Changes which transfers the wallet's entry keeps, and nothing else in the entry: the overview
	 * does this while it reads, without a click. The entry is written only when that is another set
	 * than before, since every write leaves the vault to be saved; a vault that cannot be written
	 * keeps what it has, and so does an entry a later version of this plugin wrote
	 *
	 * @param id
	 *            the wallet's entry identifier
	 * @param change
	 *            what is kept now, given what was kept before
	 */
	void keepTransfers(final UUID id, final UnaryOperator<KeptTransfers> change)
	{
		Optional<KeptTransfers> before = readKeptTransfers(id);
		if (before.isEmpty())
		{
			return;
		}
		KeptTransfers after = change.apply(before.get());
		if (after.equals(before.get()))
		{
			return;
		}
		try
		{
			VaultAccess target = requireAccess();
			MysticCryptEntryModelBean entry = entryOf(target, id);
			VaultWalletEntry.setPlainProperty(entry, WalletEntry.WAITING, after.text());
			target.change(entry);
		}
		catch (final VaultAccessRefusedException notWritable)
		{
			LOGGER.log(Level.FINE, "the vault does not take which transfers wait", notWritable);
		}
	}

	private Optional<KeptTransfers> readKeptTransfers(final UUID id)
	{
		return isAvailable()
			? access.entries().stream().filter(entry -> id.equals(entry.getId())).findFirst()
				.flatMap(entry -> KeptTransfers.parse(
					VaultEntryProperties.valuesOf(entry).getOrDefault(WalletEntry.WAITING, "")))
			: Optional.empty();
	}

	private VaultAccess requireAccess()
	{
		VaultAccess current = access;
		if (current == null)
		{
			throw new VaultAccessRefusedException(
				"no vault access: the host has not connected the lethenon plugin");
		}
		return current;
	}

	private static MysticCryptEntryModelBean entryOf(final VaultAccess source, final UUID id)
	{
		return source.entries().stream().filter(candidate -> id.equals(candidate.getId()))
			.findFirst().orElseThrow(() -> new IllegalArgumentException(
				"the vault has no lethenon wallet with the identifier " + id));
	}

	/** Reads the wallet's entry, lets the change work on it, and hands it back to the vault */
	private void change(final UUID id, final Consumer<WalletEntry> change)
	{
		VaultAccess target = requireAccess();
		MysticCryptEntryModelBean entry = entryOf(target, id);
		VaultWalletEntry.change(entry, change);
		target.change(entry);
	}

	private static UUID store(final VaultAccess target, final WalletEntry wallet)
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().id(UUID.randomUUID())
			.build();
		VaultWalletEntry.write(wallet, entry);
		target.add(entry);
		return entry.getId();
	}

	private static VaultWallet listed(final MysticCryptEntryModelBean entry)
	{
		return VaultWalletEntry.reading(entry, wallet -> listed(entry, wallet));
	}

	private static VaultWallet listed(final MysticCryptEntryModelBean entry,
		final WalletEntry wallet)
	{
		String network = wallet.hasProperty(WalletEntry.NETWORK)
			? wallet.textOf(WalletEntry.NETWORK)
			: "";
		String title = entry.getTitle() == null ? "" : new String(entry.getTitle());
		String mlDsaAccount = wallet.hasProperty(WalletEntry.ACCOUNT_ML_DSA)
			? wallet.textOf(WalletEntry.ACCOUNT_ML_DSA)
			: "";
		return new VaultWallet(entry.getId(), title, network, wallet.addressForCheck(),
			mlDsaAccount);
	}
}
