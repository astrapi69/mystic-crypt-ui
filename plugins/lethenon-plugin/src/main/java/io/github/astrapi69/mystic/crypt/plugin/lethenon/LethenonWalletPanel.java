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

import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;

import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.TransactionBody;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.model.component.JMTextField;
import net.miginfocom.swing.MigLayout;

/**
 * The way into the lethenon plugin (#680): the wallets of the open vault. With no wallet yet it
 * offers the three ways to get one - create, take a wallet file over, restore from the 24 words -
 * and with wallets it shows the chosen one with its network and address. A new wallet's 24 words
 * are shown once, on paper-only terms, and overwritten when the person goes on, cancels, or the
 * vault locks.
 * <p>
 * UI over {@link LethenonVault} and {@link WalletInput}, which know no Swing type; the wallet
 * password is asked only by the action that needs it, and no field of this window keeps it after
 * the action.
 */
public class LethenonWalletPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private final transient LethenonVault vault;

	private final Locale locale;

	private final LethenonWalletPanelModel modelObject = new LethenonWalletPanelModel();

	private final CardLayout cards = new CardLayout();

	private final JPanel pnlViews = new JPanel(cards);

	private final List<JMPasswordField> passwordFields = new ArrayList<>();

	private final DefaultComboBoxModel<VaultWallet> walletChoices = new DefaultComboBoxModel<>();

	private final JMComboBox<VaultWallet, ComboBoxModel<VaultWallet>> cbxWallet = new JMComboBox<>(
		walletChoices);

	/**
	 * The address, short or whole as the model says (A3 of #804); "Copy address" copies it whole
	 * either way
	 */
	private final JTextArea txtAddress = message("txtAddress", false);

	/** Shows the address whole, or short again */
	private JButton btnShowWholeAddress;

	/** The address as a QR code, for a phone to read off the screen (#874) */
	private final JLabel lblAddressQr = new JLabel();

	private final JMTextField txtWalletFile = new JMTextField(34);

	/** The 24 fields of the restore, one per word (#804); built with the restore form */
	private WordGrid restoreWords;

	private final JTextArea txtRefusal = message("txtRefusal", true);

	private final JTextArea txtNotice = message("txtNotice", false);

	private final JTextArea txtBackupNotice = message("txtBackupNotice", true);

	private final JLabel lblNetworkBadge = NetworkHeader.badgeLabel();

	private final JLabel lblBalance = new JLabel("");

	private final JTextArea txtBalanceExact = message("txtBalanceExact", false);

	/**
	 * What waits for a block and what stays spendable after it (#921); hidden while nothing waits
	 */
	private final JTextArea txtWaiting = message("txtWaiting", false);

	/** Which transfers were seen waiting, vanished and were not paid (#921) */
	private final JTextArea txtVanished = message("txtVanished", true);

	/** {@link #txtVanished} and "Understood", hidden while no transfer vanished */
	private JPanel pnlVanished;

	/** What waited for a block, seen by this window or kept in the wallet's entry (#921) */
	private final transient VanishedTransfers vanishedTransfers;

	/** When this program last synced the chain and how old its last block is (#831) */
	private final JTextArea txtChainState = message("txtChainState", false);

	/** Which node "Fetch the chain" asks, from the settings (#827) */
	private final JTextArea txtFetchNode = message("txtFetchNode", false);

	/** The empty state "No chain yet" of draft 06, in the place of the balance (#827) */
	private JPanel pnlNoChain;

	/** "Fetch the chain", disabled while a fetch runs */
	private JButton btnFetchChain;

	/** "Remove words from vault", shown only for a wallet whose entry keeps the words (#821) */
	private JButton btnRemoveWords;

	/** "Check incoming payments", shown only while there is a chain to check */
	private JPanel pnlCheckIncoming;

	/** "Take over", shown only while the check found payments not yet taken over (#831) */
	private JPanel pnlTakeOver;

	/** Where the chain is replayed and scanned, off the event dispatch thread in the application */
	private final transient Executor background;

	/** Where the window shows a result, the event dispatch thread in the application */
	private final transient Executor ui;

	/** Ends being told that the vault closes, once the window is closed */
	private transient Runnable leaveTheVault = () -> {
	};

	/** Stops following the vault's wallet, when the window closes */
	private transient Runnable unfollow = () -> {
	};

	/**
	 * Opens the window of a tool beside this one: Send, Mine, Sync and every "More ..." (#804 A1)
	 */
	private final transient Consumer<LethenonTool> toolOpener;

	/**
	 * The number of the newest reading of the chain: an older one that has not started yet does
	 * not, and one that comes back after a newer was asked for is not shown
	 */
	private final transient AtomicLong newestReading = new AtomicLong();

	/** Whether this panel hears when its window comes back to the front */
	private boolean followsItsWindow;

	/** The balance of the wallet shown, null until it is read */
	private transient AccountsBalance balance;

	/** The chain file {@link #balance} was read from */
	private transient Path balanceOf;

	/** The one-time payments of the wallet shown, null until they are checked with the password */
	private transient IncomingPayments incoming;

	private final JTextArea txtRiskNote = message("txtRiskNote", false);

	private final LethenonBackupPanel backup;

	/**
	 * Instantiates a new {@link LethenonWalletPanel} over the vault the host connected, in the
	 * language the application started in
	 */
	public LethenonWalletPanel()
	{
		this(LethenonVault.current(), Locale.getDefault(),
			Executors.newSingleThreadExecutor(Thread.ofVirtual().factory()),
			SwingUtilities::invokeLater);
	}

	/**
	 * Instantiates a new {@link LethenonWalletPanel} over the given vault, in the given language
	 *
	 * @param vault
	 *            the plugin's view of the vault
	 * @param locale
	 *            the language of the window
	 */
	LethenonWalletPanel(final LethenonVault vault, final Locale locale)
	{
		this(vault, locale, Runnable::run, Runnable::run);
	}

	/**
	 * Instantiates a new {@link LethenonWalletPanel} that reads the chain where it is told to
	 *
	 * @param vault
	 *            the plugin's view of the vault
	 * @param locale
	 *            the language of the window
	 * @param background
	 *            where the chain is replayed and scanned
	 * @param ui
	 *            where a result is shown
	 */
	LethenonWalletPanel(final LethenonVault vault, final Locale locale, final Executor background,
		final Executor ui)
	{
		this(vault, locale, background, ui, ToolWindows::open);
	}

	/**
	 * Instantiates a new {@link LethenonWalletPanel} that opens the windows of its tools through
	 * the given opener (#804 A1)
	 *
	 * @param vault
	 *            the plugin's view of the vault
	 * @param locale
	 *            the language of the window
	 * @param background
	 *            where the chain is replayed and scanned
	 * @param ui
	 *            where a result is shown
	 * @param toolOpener
	 *            opens the window of a tool beside this one
	 */
	LethenonWalletPanel(final LethenonVault vault, final Locale locale, final Executor background,
		final Executor ui, final Consumer<LethenonTool> toolOpener)
	{
		super(new MigLayout("fillx, insets 0, gap 0, wrap 1", "[grow,fill]", "[][]push"));
		this.vault = vault;
		vanishedTransfers = new VanishedTransfers(vault);
		this.background = background;
		this.ui = ui;
		this.locale = locale;
		this.toolOpener = toolOpener;
		backup = new LethenonBackupPanel(vault, locale, this::refresh);
		txtAddress.setToolTipText(text("lethenon.wallet.tooltip.address",
			"your address: give it to whoever pays you; it is public and opens nothing"));
		txtAddress.setFont(new Font(Font.MONOSPACED, Font.PLAIN, txtAddress.getFont().getSize()));
		lblAddressQr.setName("lblAddressQr");
		lblAddressQr.setToolTipText(text("lethenon.wallet.tooltip.address.qr",
			"your address as a QR code, for a phone to read it off the screen"));
		lblAddressQr.getAccessibleContext().setAccessibleName(
			text("lethenon.wallet.label.address.qr", "Your address as a QR code"));
		pnlViews.add(noVaultView(), WalletView.NO_VAULT.name());
		pnlViews.add(emptyView(), WalletView.EMPTY.name());
		pnlViews.add(overviewView(), WalletView.OVERVIEW.name());
		pnlViews.add(createView(), WalletView.CREATE.name());
		pnlViews.add(backup, WalletView.BACKUP.name());
		pnlViews.add(takeOverView(), WalletView.TAKE_OVER.name());
		pnlViews.add(restoreView(), WalletView.RESTORE.name());
		pnlViews.add(incomingView(), WalletView.INCOMING.name());
		pnlViews.add(sweepIncomingView(), WalletView.SWEEP_INCOMING.name());
		pnlViews.add(removeWordsView(), WalletView.REMOVE_WORDS.name());
		add(pnlViews, "wmin 0");
		add(messages(), "wmin 0");
		leaveTheVault = vault.whenClosing(this::onVaultClosing);
		followTheVault();
		refresh(null);
	}

	/**
	 * Gets the panel's state, which is what a test reads instead of the widgets
	 *
	 * @return the model object every component of this panel is bound to
	 */
	public LethenonWalletPanelModel getModelObject()
	{
		return modelObject;
	}

	/** Opens the form for a new wallet */
	void onCreate()
	{
		show(WalletView.CREATE);
	}

	/** Opens the form for taking a wallet file over */
	void onTakeOver()
	{
		show(WalletView.TAKE_OVER);
	}

	/** Opens the form for restoring a wallet from its 24 words */
	void onRestore()
	{
		show(WalletView.RESTORE);
	}

	/**
	 * Leaves a form without doing anything; what was typed into it, a password or the 24 words,
	 * leaves with it (#801)
	 */
	void onFormCancelled()
	{
		clearSecrets();
		refresh(null);
	}

	/**
	 * Creates the wallet in the vault and shows its 24 words once; two different passwords or an
	 * empty one are refused before anything is created
	 */
	void onCreateConfirmed()
	{
		Optional<Refusal> refused = WalletInput.passwords(modelObject.getPassword(),
			modelObject.getPasswordRepeated());
		if (refused.isPresent())
		{
			refuse(refused.get().text(locale));
			return;
		}
		NewWallet created;
		try
		{
			created = vault.create(modelObject.getNetwork(), modelObject.getPassword());
		}
		catch (final VaultAccessRefusedException notWritable)
		{
			refuse(notWritable.getMessage());
			return;
		}
		finally
		{
			clearPasswordFields();
		}
		backup.startWithNewWallet(created);
		show(WalletView.BACKUP);
	}

	/** Takes the named wallet file over into the vault; the file is only read */
	void onTakeOverConfirmed()
	{
		Optional<Refusal> refused = WalletInput.walletFile(modelObject.getWalletFile());
		if (refused.isPresent())
		{
			refuse(refused.get().text(locale));
			return;
		}
		String fileName = modelObject.getWalletFile().trim();
		try
		{
			Path walletFile = Path.of(fileName);
			UUID taken = vault.takeOver(walletFile, modelObject.getPassword(),
				modelObject.getNetwork());
			refresh(taken);
			notice(LethenonMessages.format("lethenon.wallet.notice.taken.over",
				"The wallet from {0} is in the vault now. The file was only read and is still "
					+ "there; whether you delete it is your decision.",
				locale, String.valueOf(walletFile.getFileName())));
		}
		catch (final SecurityException wrongPassword)
		{
			refuse(LethenonMessages.format("lethenon.wallet.form.refused.file.password",
				"The password does not open {0}. Type the password the file was sealed with.",
				locale, fileName));
		}
		catch (final IOException | IllegalArgumentException unreadable)
		{
			refuse(LethenonMessages.format("lethenon.wallet.form.refused.file.unreadable",
				"{0} could not be read as a wallet file: {1}", locale, fileName,
				unreadable.getMessage()));
		}
		catch (final VaultAccessRefusedException notWritable)
		{
			refuse(notWritable.getMessage());
		}
		finally
		{
			clearPasswordFields();
		}
	}

	/** Restores a wallet from the typed words into the vault */
	void onRestoreConfirmed()
	{
		Optional<Refusal> refused = WalletInput.words(modelObject.getWords()).or(() -> WalletInput
			.passwords(modelObject.getPassword(), modelObject.getPasswordRepeated()));
		if (refused.isPresent())
		{
			refuse(refused.get().text(locale));
			return;
		}
		try
		{
			UUID restored = PhraseCharacters.with(modelObject.getWords(), phrase -> vault
				.restore(phrase, modelObject.getPassword(), modelObject.getNetwork()));
			clearWords();
			refresh(restored);
			notice(
				text("lethenon.wallet.notice.restored", "The wallet is restored into the vault."));
		}
		catch (final VaultAccessRefusedException notWritable)
		{
			refuse(notWritable.getMessage());
		}
		finally
		{
			clearPasswordFields();
		}
	}

	/**
	 * Shows another wallet of the vault
	 *
	 * @param wallet
	 *            one of {@link LethenonWalletPanelModel#getWallets()}
	 */
	void choose(final VaultWallet wallet)
	{
		modelObject.setChosen(wallet);
		useInEveryWindow(wallet);
		walletChoices.setSelectedItem(wallet);
		showChosen();
	}

	/**
	 * Follows the choice in the list, which has set the model's wallet. A list that is emptied to
	 * be filled again reports a change as well; it chooses no wallet
	 */
	private void followTheList()
	{
		if (walletChoices.getSelectedItem() != null)
		{
			useInEveryWindow(modelObject.getChosen());
		}
		showChosen();
	}

	/**
	 * Makes a wallet the one the session uses, so that the other windows send from it and mine for
	 * it; the payments found for the wallet before it are not this one's
	 */
	private void useInEveryWindow(final VaultWallet wallet)
	{
		if (wallet == vault.chosen().orElse(null))
		{
			return;
		}
		incoming = null;
		vault.choose(wallet);
	}

	/**
	 * Reads the balance again whenever the window comes back to the front, since the window used
	 * meanwhile may have sent a transfer, mined a block or synchronised the chain (#921). A window
	 * that is restored follows the vault again, which it left when it was minimised
	 */
	@Override
	public void addNotify()
	{
		super.addNotify();
		followTheVault();
		showAChangeOfTheEntry(vault.chosen());
		JInternalFrame window = (JInternalFrame)SwingUtilities
			.getAncestorOfClass(JInternalFrame.class, this);
		if (window == null || followsItsWindow)
		{
			return;
		}
		followsItsWindow = true;
		window.addInternalFrameListener(new InternalFrameAdapter()
		{
			private boolean wasBehind;

			@Override
			public void internalFrameDeactivated(final InternalFrameEvent event)
			{
				wasBehind = true;
			}

			@Override
			public void internalFrameActivated(final InternalFrameEvent event)
			{
				if (wasBehind)
				{
					wasBehind = false;
					readTheBalanceAgain();
				}
			}

			@Override
			public void internalFrameClosed(final InternalFrameEvent event)
			{
				onWindowClosed();
			}
		});
	}

	@Override
	public void removeNotify()
	{
		unfollow.run();
		super.removeNotify();
	}

	private void followTheVault()
	{
		unfollow.run();
		unfollow = vault.whenTheWalletChanges(this::showAChangeOfTheEntry);
	}

	private void showAChangeOfTheEntry(final Optional<VaultWallet> wallet)
	{
		wallet.ifPresent(changed -> ui.execute(() -> followTheEntry(changed)));
	}

	/**
	 * Shows the wallet again when its entry changed elsewhere, as after "Use the wallet's address"
	 * in the warning of #716, which can come from any window that unsealed it
	 */
	private void followTheEntry(final VaultWallet changed)
	{
		VaultWallet shown = modelObject.getChosen();
		if (shown != null && shown.id().equals(changed.id())
			&& !shown.address().equals(changed.address()))
		{
			refresh(changed.id());
		}
	}

	/**
	 * The window was closed, not minimised: it has nothing to do with the vault any more, and what
	 * was typed or shown in it goes, as when the vault closes. A creation whose words were not
	 * confirmed is taken back at once, or the vault would offer a wallet until it closes
	 */
	private void onWindowClosed()
	{
		leaveTheVault.run();
		forgetWhatWasTyped();
	}

	/**
	 * Overwrites the words and every typed secret, takes a creation back whose words were not
	 * confirmed, and lets a reading of the chain that is under way go nowhere
	 */
	private void forgetWhatWasTyped()
	{
		backup.forget();
		clearSecrets();
		newestReading.incrementAndGet();
	}

	/** Reads the wallets of the vault again, after the vault was unlocked */
	void onReload()
	{
		refresh(null);
	}

	/**
	 * The vault is about to lock or close: the words and every typed secret are overwritten, a
	 * creation whose words were not confirmed is taken back while the vault can still be written,
	 * what the window saw waiting is forgotten (#921), and the window offers nothing until the
	 * vault is open again
	 */
	void onVaultClosing()
	{
		forgetWhatWasTyped();
		vanishedTransfers.forget();
		showWhatVanished(List.of());
		modelObject.setWallets(List.of());
		modelObject.setChosen(null);
		walletChoices.removeAllElements();
		show(WalletView.NO_VAULT);
	}

	private void refresh(final UUID preferred)
	{
		if (!vault.isAvailable())
		{
			vault.choose(null);
			show(WalletView.NO_VAULT);
			return;
		}
		List<VaultWallet> wallets = vault.wallets();
		modelObject.setWallets(wallets);
		walletChoices.removeAllElements();
		walletChoices.addAll(wallets);
		if (wallets.isEmpty())
		{
			vault.choose(null);
			show(WalletView.EMPTY);
			return;
		}
		choose(wallets.stream().filter(wallet -> wallet.id().equals(preferred)).findFirst()
			.orElse(wallets.get(0)));
		show(WalletView.OVERVIEW);
	}

	private void showChosen()
	{
		VaultWallet chosen = modelObject.getChosen();
		showTheAddress();
		showTheAddressQrCode(chosenAddress());
		NetworkKind network = NetworkKind.of(chosen == null ? "" : chosen.network());
		network.paint(lblNetworkBadge, locale);
		txtRiskNote.setText(network.riskNote(locale));
		showTheBackupNotice(chosen);
		btnRemoveWords.setVisible(chosen != null && vault.keepsWords(chosen.id()));
		readTheBalance(chosen);
	}

	/** The whole address of the wallet shown, as a payer gets it; empty while none is */
	private String chosenAddress()
	{
		VaultWallet chosen = modelObject.getChosen();
		return chosen == null ? "" : chosen.writtenAddress();
	}

	/**
	 * Shows the address short, its beginning, its end and its length, or whole when the model says
	 * so, and names the button after what it does next
	 */
	private void showTheAddress()
	{
		boolean whole = modelObject.isWholeAddressShown();
		txtAddress.setText(whole ? chosenAddress() : LongValues.shortened(chosenAddress(), locale));
		btnShowWholeAddress.setText(whole
			? text("lethenon.wallet.button.show.address.short", "Show the address short")
			: text("lethenon.wallet.button.show.whole.address", "Show the whole address"));
	}

	private void onShowWholeAddress()
	{
		modelObject.setWholeAddressShown(!modelObject.isWholeAddressShown());
		showTheAddress();
	}

	/** Shows the address as a QR code, and nothing while there is no address */
	private void showTheAddressQrCode(final String address)
	{
		lblAddressQr.setIcon(AddressQrCode.imageOf(address).map(ImageIcon::new).orElse(null));
		lblAddressQr.setVisible(lblAddressQr.getIcon() != null);
	}

	/**
	 * The notice of the decision record: clear while no check is recorded, a gentle reminder once
	 * the last one is older than the interval, nothing in between
	 */
	private void showTheBackupNotice(final VaultWallet chosen)
	{
		BackupState state = chosen == null
			? BackupState.CURRENT
			: vault.backupStateOf(chosen.id(), LocalDate.now());
		String notice = switch (state)
		{
			case NOT_CHECKED -> text("lethenon.wallet.backup.not.checked",
				"Your backup is not checked yet. Check your 24 words once, then you know you can "
					+ "restore the wallet.");
			case DUE -> LethenonMessages.format("lethenon.wallet.backup.due",
				"Your last backup check is more than {0} days ago. Check your 24 words again.",
				locale, BackupReminder.INTERVAL_DAYS);
			case CURRENT -> "";
		};
		modelObject.setBackupNotice(notice);
		txtBackupNotice.setText(notice);
		txtBackupNotice.setVisible(!notice.isEmpty());
	}

	/**
	 * Reads both accounts' balances from the configured chain, without the wallet password; without
	 * a chain the empty state of draft 06 stands in the place of the balance (#827)
	 */
	private void readTheBalance(final VaultWallet chosen)
	{
		Optional<Path> chainFile = configuredChain();
		showWhetherThereIsAChain(chosen == null || chainFile.isPresent());
		showNoBalance("");
		if (chosen == null || chainFile.isEmpty())
		{
			newestReading.incrementAndGet();
			return;
		}
		readTheBalance(chosen, chainFile.get());
	}

	/**
	 * Reads the balance of the wallet shown again, while the overview shows; what it says stays
	 * until the new reading is there, so that nothing flickers
	 */
	private void readTheBalanceAgain()
	{
		VaultWallet chosen = modelObject.getChosen();
		if (chosen == null || modelObject.getView() != WalletView.OVERVIEW)
		{
			return;
		}
		Optional<Path> chainFile = configuredChain();
		if (balance == null || chainFile.isEmpty())
		{
			readTheBalance(chosen);
			return;
		}
		readTheBalance(chosen, chainFile.get());
	}

	private void readTheBalance(final VaultWallet chosen, final Path chainFile)
	{
		long reading = newestReading.incrementAndGet();
		VanishedTransfers.Begun begun = vanishedTransfers.begin(chosen.id(), chainFile);
		background.execute(() -> {
			if (reading != newestReading.get())
			{
				return;
			}
			try
			{
				AccountsBalance read = OverviewBalance.of(chainFile, chosen);
				Optional<Instant> synced = ChainSync.lastOf(chainFile);
				Optional<Instant> made = ChainFiles.madeAt(chainFile);
				showIfNewest(reading, () -> {
					showTheReading(chainFile, read, synced);
					showWhatVanished(vanishedTransfers.after(begun, made, read.transfers()));
				});
			}
			catch (final IOException | RuntimeException unreadable)
			{
				showIfNewest(reading,
					() -> showNoBalance(
						LethenonMessages.format("lethenon.wallet.balance.unreadable",
							"The chain file {0} could not be read: {1}", locale,
							chainFile.toString(), unreadable.getMessage())));
			}
		});
	}

	private void showIfNewest(final long reading, final Runnable show)
	{
		ui.execute(() -> {
			if (reading == newestReading.get())
			{
				show.run();
			}
		});
	}

	/**
	 * Shows what a reading found. A check of incoming payments is as of the chain it scanned, so it
	 * goes once the chain has another last block: that block may have brought a payment, or have
	 * taken the found ones over
	 */
	private void showTheReading(final Path chainFile, final AccountsBalance read,
		final Optional<Instant> synced)
	{
		if (balance != null && !balance.lastBlock().equals(read.lastBlock()))
		{
			incoming = null;
		}
		balance = read;
		txtChainState.setText(ChainCurrency.line(synced, read.lastBlock(), Instant.now(),
			ZoneId.systemDefault(), locale));
		showTheBalance(exactBalance());
		balanceOf = chainFile;
	}

	/**
	 * Shows no balance
	 *
	 * @param reason
	 *            why, or empty while the reading is not there yet or there is nothing to read
	 */
	private void showNoBalance(final String reason)
	{
		balance = null;
		txtChainState.setText("");
		showTheBalance(reason);
		showWhatVanished(List.of());
	}

	private Optional<Path> configuredChain()
	{
		String configured = LethenonSettingsContribution.chainFile();
		if (configured == null || configured.isBlank())
		{
			return Optional.empty();
		}
		Path chainFile = Path.of(configured.trim());
		return Files.isRegularFile(chainFile) ? Optional.of(chainFile) : Optional.empty();
	}

	private String exactBalance()
	{
		String exact = LethAmounts.format(balance.total(), locale);
		if (incoming == null)
		{
			return LethenonMessages.format("lethenon.wallet.balance.unchecked",
				"exactly {0}, without unchecked incoming payments", locale, exact);
		}
		return LethenonMessages.format("lethenon.wallet.balance.incoming",
			"exactly {0}; besides, {1} came to your address in {2,choice,0#no payment|1#1 payment|"
				+ "1<{2,number,integer} payments} and is not yet taken over",
			locale, exact, LethAmounts.rounded(incoming.total(), locale), incoming.count());
	}

	/**
	 * The transfers that wait for a block, their sum with the fees, and what the accounts can still
	 * spend after them; nothing while none waits
	 */
	private void showWhatWaits()
	{
		String waiting = balance == null || balance.waiting().count() == 0
			? ""
			: LethenonMessages.format("lethenon.wallet.balance.waiting",
				"{0,choice,1#1 transfer of yours waits|1<{0,number,integer} transfers of yours wait} for a block: "
					+ "{1}, fees included. After {0,choice,1#it|1<them}, {2} is spendable.",
				locale, balance.waiting().count(),
				LethAmounts.format(balance.waiting().amount(), locale),
				LethAmounts.format(balance.afterWaiting(), locale));
		modelObject.setWaiting(waiting);
		txtWaiting.setText(waiting);
		txtWaiting.setVisible(!waiting.isEmpty());
	}

	/**
	 * Names the transfers that were seen waiting, are gone and are in no block (#921); nothing
	 * while there is none
	 */
	private void showWhatVanished(final List<TransactionBody> vanished)
	{
		modelObject.setVanished(vanished);
		txtVanished.setText(VanishedNotice.of(vanished, locale));
		pnlVanished.setVisible(!vanished.isEmpty());
		revalidate();
	}

	/** The person has read which transfers vanished, so they are not named again (#921) */
	private void onVanishedUnderstood()
	{
		vanishedTransfers.understood(modelObject.getChosen().id(), balanceOf,
			modelObject.getVanished());
		showWhatVanished(List.of());
	}

	private void showTheBalance(final String exact)
	{
		String rounded = balance == null ? "" : LethAmounts.rounded(balance.total(), locale);
		modelObject.setBalance(rounded);
		modelObject.setBalanceExact(exact);
		lblBalance.setText(rounded);
		txtBalanceExact.setText(exact);
		showWhatWaits();
		pnlTakeOver.setVisible(paymentsToTakeOver());
	}

	/**
	 * Whether the check found payments to the address that are not yet taken over, on a chain whose
	 * balance could be read
	 */
	private boolean paymentsToTakeOver()
	{
		return balance != null && incoming != null && incoming.total().compareTo(Amount.ZERO) > 0;
	}

	/** Opens the wallet password for taking the incoming payments over (#831) */
	void onTakeOverIncoming()
	{
		show(WalletView.SWEEP_INCOMING);
	}

	/**
	 * Takes the incoming payments over (#831): sweeps them onto the wallet's account with the
	 * wallet of the vault, as the sweep window does, without a fee and with its memo. The wallet is
	 * unsealed for this sweep only and the password is overwritten; the overview then says where
	 * the sweep waits, and reads the balance again
	 */
	void onTakeOverIncomingConfirmed()
	{
		Optional<Path> chainFile = configuredChain();
		VaultWallet chosen = modelObject.getChosen();
		if (chainFile.isEmpty() || chosen == null)
		{
			refuse(text("lethenon.wallet.balance.no.chain",
				"No chain yet: the balance is read from your chain file. Fetch it with "
					+ "\"Synchronise with a Node\", then it shows here."));
			return;
		}
		char[] password = modelObject.getPassword().clone();
		clearPasswordFields();
		SweepOrder order = new SweepOrder(chainFile.get(), null, "",
			LethenonSweepPanelModel.DEFAULT_MEMO);
		background.execute(() -> {
			try
			{
				SweptPayments swept = SweepSupport.sweep(order,
					() -> vault.open(chosen.id(), password).wallet());
				ui.execute(() -> tookOver(swept));
			}
			catch (final SecurityException wrongPassword)
			{
				ui.execute(() -> refuse(text("lethenon.backup.unseal.refused",
					"This password does not open the wallet. Type the wallet password again.")));
			}
			catch (final IOException | RuntimeException refused)
			{
				ui.execute(() -> refuse(LethenonMessages.format("lethenon.wallet.take.over.failed",
					"Nothing was taken over: {0}", locale, refused.getMessage())));
			}
			finally
			{
				Arrays.fill(password, '\0');
			}
		});
	}

	private void tookOver(final SweptPayments swept)
	{
		incoming = null;
		show(WalletView.OVERVIEW);
		readTheBalance(modelObject.getChosen());
		notice(LethenonSweepPanel.answerFor(swept, "", locale));
	}

	/** Opens the wallet password for the check of the one-time payments */
	void onCheckIncoming()
	{
		show(WalletView.INCOMING);
	}

	/**
	 * Scans the chain for the one-time payments with the typed password; the wallet is unsealed for
	 * this scan only and the password is overwritten
	 */
	void onCheckIncomingConfirmed()
	{
		Optional<Path> chainFile = configuredChain();
		VaultWallet chosen = modelObject.getChosen();
		if (chainFile.isEmpty() || chosen == null)
		{
			refuse(text("lethenon.wallet.balance.no.chain",
				"No chain yet: the balance is read from your chain file. Fetch it with "
					+ "\"Synchronise with a Node\", then it shows here."));
			return;
		}
		char[] password = modelObject.getPassword().clone();
		clearPasswordFields();
		background.execute(() -> {
			try
			{
				IncomingPayments found = vault.incomingPayments(chosen.id(), password,
					chainFile.get());
				ui.execute(() -> {
					incoming = found;
					show(WalletView.OVERVIEW);
					showTheBalance(balance == null ? "" : exactBalance());
				});
			}
			catch (final SecurityException wrongPassword)
			{
				ui.execute(() -> refuse(text("lethenon.backup.unseal.refused",
					"This password does not open the wallet. Type the wallet password again.")));
			}
			catch (final IOException | RuntimeException unreadable)
			{
				ui.execute(
					() -> refuse(LethenonMessages.format("lethenon.wallet.balance.unreadable",
						"The chain file {0} could not be read: {1}", locale,
						chainFile.get().toString(), unreadable.getMessage())));
			}
		});
	}

	/** Starts the backup assistant for the chosen wallet: its password, then steps 1 to 3 */
	void onBackup()
	{
		backup.startOnRequest(modelObject.getChosen().id());
		show(WalletView.BACKUP);
	}

	/**
	 * Starts the export of the chosen wallet's sealed file, without the backup's password and words
	 * (#804 A7)
	 */
	void onExport()
	{
		backup.startExport(modelObject.getChosen().id());
		show(WalletView.BACKUP);
	}

	/** Opens the confirmation that removes the 24 words from the vault (#821) */
	void onRemoveWords()
	{
		show(WalletView.REMOVE_WORDS);
	}

	/**
	 * Removes the 24 words from the chosen wallet's entry (#821): the property goes, the plugin's
	 * copy is overwritten, and the overview says that the vault is to be saved for the words to
	 * leave the file as well
	 */
	void onRemoveWordsConfirmed()
	{
		VaultWallet chosen = modelObject.getChosen();
		try
		{
			vault.removeWords(chosen.id());
		}
		catch (final VaultAccessRefusedException notWritable)
		{
			refuse(notWritable.getMessage());
			return;
		}
		refresh(chosen.id());
		notice(text("lethenon.wallet.remove.words.done",
			"The 24 words are removed from this wallet's entry. Save the vault, then they are "
				+ "gone from the file as well."));
	}

	/** Starts the check of all 24 words for the chosen wallet */
	void onBackupCheck()
	{
		backup.startCheck(modelObject.getChosen().id());
		show(WalletView.BACKUP);
	}

	/**
	 * Gets the backup assistant, which a test drives through its own model
	 *
	 * @return the assistant shown in {@link WalletView#BACKUP}
	 */
	LethenonBackupPanel getBackupPanel()
	{
		return backup;
	}

	private void show(final WalletView view)
	{
		modelObject.setView(view);
		refuse("");
		notice("");
		cards.show(pnlViews, view.name());
	}

	private void refuse(final String reason)
	{
		modelObject.setRefusal(reason);
		txtRefusal.setText(reason);
		txtRefusal.setVisible(!reason.isEmpty());
		revalidate();
	}

	private void notice(final String text)
	{
		modelObject.setNotice(text);
		txtNotice.setText(text);
		txtNotice.setVisible(!text.isEmpty());
		revalidate();
	}

	/** Overwrites every typed password and empties the typed words, in the fields and the model */
	private void clearSecrets()
	{
		clearPasswordFields();
		clearWords();
	}

	private void clearPasswordFields()
	{
		passwordFields.forEach(field -> field.setText(""));
		modelObject.setPassword(new char[0]);
		modelObject.setPasswordRepeated(new char[0]);
	}

	private void clearWords()
	{
		restoreWords.clear();
	}


	private JPanel noVaultView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(title("lblNoVaultTitle", "lethenon.wallet.locked.title", "The vault is locked"),
			ToolForm.WIDE);
		view.add(ToolForm.intro(text("lethenon.wallet.locked.text",
			"Unlock the vault, then you see your wallets. While it is locked, the program keeps "
				+ "no unsealed wallet in memory.")),
			ToolForm.INTRO_ROW);
		view.add(
			ToolForm
				.buttons(LethenonSwing.button("btnReload",
					text("lethenon.wallet.button.reload", "Show my wallets"), event -> onReload(),
					text("lethenon.wallet.tooltip.reload",
						"read the wallets of the vault once it is unlocked"))),
			ToolForm.BUTTON_ROW);
		return view;
	}

	private JPanel emptyView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(
			title("lblEmptyTitle", "lethenon.wallet.empty.title", "No wallet in the vault yet"),
			ToolForm.WIDE);
		view.add(
			ToolForm.intro(text("lethenon.wallet.empty.text",
				"A wallet is the key to your LETH, stored sealed in the vault.")),
			ToolForm.INTRO_ROW);
		view.add(ToolForm.buttons(createButton("btnCreate"), takeOverButton("btnTakeOver"),
			restoreButton("btnRestore")), ToolForm.BUTTON_ROW);
		JLabel practice = new JLabel(text("lethenon.wallet.empty.practice",
			"On the test network you practise without real value."));
		view.add(practice, ToolForm.WIDE);
		view.add(ToolForm.buttons(moreButton("btnEmptyMore",
			List.of(LethenonTool.SEND, LethenonTool.MINE, LethenonTool.SHOW_BALANCE,
				LethenonTool.SHOW_HISTORY, LethenonTool.SWEEP),
			List.of(),
			text("lethenon.wallet.tooltip.more.empty",
				"sending, mining, a balance, the history or sweeping with a wallet file, and the tools that need no wallet"))),
			ToolForm.BUTTON_ROW);
		return view;
	}

	/**
	 * A button that opens the window of a tool beside this one, the window the menu opened before
	 * A1 of #804
	 *
	 * @param name
	 *            the button's name
	 * @param label
	 *            the button's text
	 * @param tool
	 *            the tool it opens
	 * @param tooltip
	 *            what the button does
	 * @return the button
	 */
	private JButton toolButton(final String name, final String label, final LethenonTool tool,
		final String tooltip)
	{
		return LethenonSwing.button(name, label, event -> toolOpener.accept(tool), tooltip);
	}

	/**
	 * "More ...": the given tools of a wallet and the window's own entries, then the tools that
	 * need no wallet, in a menu that opens under the button (#804 A1, A7). The menu is also the
	 * button's popup menu, which is how a test reads it without showing it.
	 *
	 * @param name
	 *            the button's name
	 * @param walletTools
	 *            the tools listed first
	 * @param ownEntries
	 *            what this window does itself, listed after the tools
	 * @param tooltip
	 *            what the button offers
	 * @return the button
	 */
	private JButton moreButton(final String name, final List<LethenonTool> walletTools,
		final List<JMenuItem> ownEntries, final String tooltip)
	{
		JPopupMenu more = new JPopupMenu();
		walletTools.forEach(tool -> more.add(ToolWindows.entry(tool, locale, toolOpener)));
		ownEntries.forEach(more::add);
		more.addSeparator();
		LethenonTool.WITHOUT_A_WALLET
			.forEach(tool -> more.add(ToolWindows.entry(tool, locale, toolOpener)));
		JButton button = new JButton(text("lethenon.wallet.button.more", "More ..."));
		button.setName(name);
		button.setToolTipText(tooltip);
		button.setComponentPopupMenu(more);
		button.addActionListener(event -> more.show(button, 0, button.getHeight()));
		return button;
	}

	/**
	 * "Export the wallet file ...", the overview's entry for the sealed file of the chosen wallet
	 * (#804 A7); "Back up" stays the button for the everyday case
	 *
	 * @return the menu entry
	 */
	private JMenuItem exportEntry()
	{
		JMenuItem entry = new JMenuItem(
			text("lethenon.wallet.menu.export", "Export the wallet file ..."));
		entry.setName("mnuExportWalletFile");
		entry.setToolTipText(text("lethenon.wallet.tooltip.export",
			"write the sealed wallet file to a place outside the vault, for example a USB stick"));
		entry.addActionListener(event -> onExport());
		return entry;
	}

	/** The transfers that vanished and "Understood", which takes them away (#921) */
	private JPanel vanishedBlock()
	{
		JPanel block = new JPanel(new MigLayout("fillx, insets 0, gap 8 6, wrap 1", "[grow,fill]"));
		block.setName("pnlVanished");
		txtVanished.setToolTipText(text("lethenon.wallet.tooltip.vanished",
			"transfers that waited and left the waiting list without getting into a block"));
		block.add(txtVanished, "wmin 0");
		block.add(ToolForm.buttons(LethenonSwing.button("btnVanishedUnderstood",
			text("lethenon.wallet.button.vanished.understood", "Understood"),
			event -> onVanishedUnderstood(), text("lethenon.wallet.tooltip.vanished.understood",
				"take this notice away, once you sent the transfer again or no longer want it"))));
		block.setVisible(false);
		return block;
	}

	private JPanel overviewView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		lblNetworkBadge.setToolTipText(text("lethenon.network.tooltip.badge",
			"the network of this wallet, from its vault entry"));
		txtRiskNote.setToolTipText(
			text("lethenon.network.tooltip.risk", "what this network means for your LETH"));
		view.add(lblNetworkBadge, "span 2, split 2, alignx left");
		view.add(txtRiskNote, "growx, wmin 0, gapleft 12");
		txtChainState.setToolTipText(text("lethenon.wallet.tooltip.chain.state",
			"when this program last brought the chain up to date, and how long ago its last block "
				+ "was mined; the balance is as of that block"));
		view.add(txtChainState, ToolForm.WIDE + ", wmin 0, hidemode 3");
		lblBalance.setName("lblBalance");
		Font base = lblBalance.getFont();
		lblBalance.setFont(base.deriveFont(Font.BOLD, base.getSize2D() * 2.2f));
		lblBalance.setToolTipText(text("lethenon.wallet.tooltip.balance",
			"what both accounts of this wallet hold, rounded to two decimals"));
		txtBalanceExact.setToolTipText(text("lethenon.wallet.tooltip.balance.exact",
			"the exact balance, and whether payments to your address were checked"));
		view.add(lblBalance, ToolForm.WIDE + ", gaptop 6, hidemode 3");
		view.add(txtBalanceExact, ToolForm.WIDE + ", wmin 0, hidemode 3");
		txtWaiting.setToolTipText(text("lethenon.wallet.tooltip.waiting",
			"transfers you sent that are not in a block yet; they leave your accounts with the next one"));
		view.add(txtWaiting, ToolForm.WIDE + ", wmin 0, hidemode 3");
		pnlVanished = vanishedBlock();
		view.add(pnlVanished, ToolForm.WIDE + ", wmin 0, hidemode 3");
		pnlTakeOver = ToolForm.buttons(LethenonSwing.button("btnTakeOverIncoming",
			text("lethenon.wallet.button.take.over.incoming", "Take over"),
			event -> onTakeOverIncoming(),
			text("lethenon.wallet.tooltip.take.over.incoming",
				"move the payments to your address onto your account; the wallet password signs "
					+ "the transfers")));
		pnlTakeOver.setVisible(false);
		view.add(pnlTakeOver, ToolForm.BUTTON_ROW + ", hidemode 3");
		pnlNoChain = noChainBlock();
		view.add(pnlNoChain, ToolForm.WIDE + ", wmin 0, gaptop 6, hidemode 3");
		pnlCheckIncoming = ToolForm.buttons(LethenonSwing.button("btnCheckIncoming",
			text("lethenon.wallet.button.check.incoming", "Check incoming payments"),
			event -> onCheckIncoming(), text("lethenon.wallet.tooltip.check.incoming",
				"the wallet password finds payments to your address; nothing is kept")));
		view.add(pnlCheckIncoming, ToolForm.BUTTON_ROW + ", hidemode 3");
		view.add(
			ToolForm.buttons(
				toolButton("btnSend", text("lethenon.wallet.button.send", "Send"),
					LethenonTool.SEND,
					text("lethenon.wallet.tooltip.send",
						"sign a transfer from this wallet, in a window of its own")),
				toolButton("btnSyncChain", text("lethenon.wallet.button.sync", "Sync the chain"),
					LethenonTool.SYNC,
					text("lethenon.wallet.tooltip.sync",
						"bring your chain file up to date from a node, in a window of its own")),
				toolButton("btnMine", text("lethenon.wallet.button.mine", "Mine"),
					LethenonTool.MINE,
					text("lethenon.wallet.tooltip.mine",
						"mine a block with your pun, in a window of its own")),
				moreButton("btnMore",
					List.of(
						LethenonTool.SHOW_BALANCE, LethenonTool.SHOW_HISTORY, LethenonTool.SWEEP),
					List.of(exportEntry()),
					text("lethenon.wallet.tooltip.more",
						"the wallet's balance and its history, sweeping one-time payments, exporting the wallet file, and the tools that need no wallet"))),
			ToolForm.BUTTON_ROW);
		cbxWallet.setName("cbxWallet");
		cbxWallet.setToolTipText(text("lethenon.wallet.tooltip.choose",
			"the wallets of this vault; choose the one to show"));
		cbxWallet.setRenderer(walletRenderer());
		cbxWallet.setPropertyModel(LambdaModel.of(modelObject::getChosen, modelObject::setChosen));
		cbxWallet.addActionListener(event -> followTheList());
		view.add(new JLabel(text("lethenon.wallet.label.choose", "Wallet:")));
		view.add(cbxWallet, ToolForm.FIELD);
		view.add(new JLabel(text("lethenon.wallet.label.address", "Your address (public):")));
		view.add(txtAddress, ToolForm.FIELD + ", wmin 0");
		btnShowWholeAddress = LethenonSwing.button("btnShowWholeAddress",
			text("lethenon.wallet.button.show.whole.address", "Show the whole address"),
			event -> onShowWholeAddress(), text("lethenon.wallet.tooltip.show.whole.address",
				"show the whole address, to compare it character by character, or short again"));
		view.add(ToolForm.buttons(
			AnswerFields.copyButton("btnCopyAddress", this::chosenAddress,
				text("lethenon.wallet.tooltip.copy.address",
					"copy the whole address, to give it to whoever pays you"),
				locale),
			btnShowWholeAddress), ToolForm.BUTTON_ROW);
		view.add(lblAddressQr, ToolForm.BUTTON_ROW + ", hidemode 3");
		txtBackupNotice.setToolTipText(text("lethenon.wallet.tooltip.backup.notice",
			"whether your 24 words were checked, and when"));
		view.add(txtBackupNotice, ToolForm.WIDE + ", wmin 0, gaptop 8, hidemode 3");
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnBackupCheck",
				text("lethenon.wallet.button.backup.check", "Check my backup"),
				event -> onBackupCheck(),
				text("lethenon.wallet.tooltip.backup.check",
					"type the 24 words from your note and see whether they are this wallet's")),
			LethenonSwing.button("btnBackup", text("lethenon.wallet.button.backup", "Back up"),
				event -> onBackup(),
				text("lethenon.wallet.tooltip.backup",
					"show the 24 words once more, ask three of them, write the sealed file")),
			removeWordsButton()), ToolForm.BUTTON_ROW);
		view.add(new JLabel(text("lethenon.wallet.label.another", "Another wallet:")),
			"newline, gaptop 12");
		view.add(ToolForm.buttons(createButton("btnAnotherCreate"),
			takeOverButton("btnAnotherTakeOver"), restoreButton("btnAnotherRestore")), "gaptop 12");
		return view;
	}

	/**
	 * The empty state "No chain yet" of draft 06 (#827): what is missing, a button that fetches it,
	 * and which node it asks
	 */
	private JPanel noChainBlock()
	{
		JPanel block = new JPanel(
			new MigLayout("fillx, insets 0, gap 8 6, wrap 2", ToolForm.COLUMNS));
		block.setName("pnlNoChain");
		block.add(title("lblNoChainTitle", "lethenon.wallet.no.chain.title", "No chain yet"),
			ToolForm.WIDE);
		block.add(ToolForm.intro(text("lethenon.wallet.no.chain.text",
			"To see your balance, the wallet needs a copy of the chain. Fetch it from a node.")),
			ToolForm.INTRO_ROW);
		btnFetchChain = LethenonSwing.button("btnFetchChain",
			text("lethenon.wallet.button.fetch.chain", "Fetch the chain"), event -> onFetchChain(),
			text("lethenon.wallet.tooltip.fetch.chain",
				"copy the chain from the node of the settings into your chain file; nothing of "
					+ "your wallet is sent"));
		block.add(ToolForm.buttons(btnFetchChain), ToolForm.BUTTON_ROW);
		txtFetchNode.setToolTipText(text("lethenon.wallet.tooltip.fetch.node",
			"the node the chain is fetched from, as the plugin's settings name it"));
		block.add(txtFetchNode, ToolForm.WIDE + ", wmin 0");
		return block;
	}

	/**
	 * Shows the balance while there is a chain, and the empty state of draft 06 while there is
	 * none, with the node it would be fetched from
	 */
	private void showWhetherThereIsAChain(final boolean thereIsAChain)
	{
		txtChainState.setVisible(thereIsAChain);
		lblBalance.setVisible(thereIsAChain);
		txtBalanceExact.setVisible(thereIsAChain);
		pnlTakeOver.setVisible(thereIsAChain && paymentsToTakeOver());
		pnlCheckIncoming.setVisible(thereIsAChain);
		pnlNoChain.setVisible(!thereIsAChain);
		txtFetchNode.setText(thereIsAChain ? "" : nodeOfTheSettings());
		revalidate();
	}

	private String nodeOfTheSettings()
	{
		String node = LethenonSettingsContribution.node();
		if (node != null && !node.isBlank())
		{
			return LethenonMessages.format("lethenon.wallet.fetch.node",
				"Node from the settings: {0}", locale, node.trim());
		}
		return SyncSupport.hasASeedNode(LethenonSettingsContribution.proxy())
			? text("lethenon.wallet.fetch.seeds",
				"No node in the settings: the seed nodes of the test network are asked.")
			: text("lethenon.wallet.fetch.no.seed",
				"No node in the settings, and the test network has no seed node that is reached "
					+ "without Tor at present: synchronise once with a node you trust.");
	}

	/**
	 * Fetches the chain (#827): from the node of the settings, or the seed nodes of the test
	 * network when none is set, through the proxy of the settings, into the configured chain file
	 * or, when none is configured, the one the person picks. What worked is remembered as the sync
	 * window remembers it (#605), and the balance is read; a failure says why in the refusal line
	 */
	void onFetchChain()
	{
		Optional<Path> target = chainTarget();
		if (target.isEmpty())
		{
			return;
		}
		String node = LethenonSettingsContribution.node();
		String proxy = LethenonSettingsContribution.proxy();
		refuse("");
		btnFetchChain.setEnabled(false);
		background.execute(() -> {
			try
			{
				SyncSupport.sync(target.get(), node, proxy);
				ui.execute(() -> fetched(target.get(), node, proxy));
			}
			catch (final IOException | RuntimeException failed)
			{
				ui.execute(() -> notFetched(failed));
			}
		});
	}

	private void fetched(final Path chainFile, final String node, final String proxy)
	{
		LethenonSettingsContribution.rememberASync(chainFile, node, proxy);
		btnFetchChain.setEnabled(true);
		readTheBalance(modelObject.getChosen());
	}

	private void notFetched(final Throwable failed)
	{
		btnFetchChain.setEnabled(true);
		refuse(LethenonMessages.format("lethenon.wallet.fetch.failed",
			"The chain was not fetched: {0}", locale, SyncSupport.reasonOf(failed)));
	}

	/**
	 * The chain file a fetch writes: the configured one, which need not exist yet, or the one the
	 * person picks when none is configured
	 */
	private Optional<Path> chainTarget()
	{
		String configured = LethenonSettingsContribution.chainFile();
		if (configured != null && !configured.isBlank())
		{
			return Optional.of(Path.of(configured.trim()));
		}
		return chooseChainTarget().map(File::toPath);
	}

	/**
	 * Asks where the chain is kept, with the proposed file selected
	 *
	 * @return the chosen file, or empty when the person cancelled
	 */
	Optional<File> chooseChainTarget()
	{
		JFileChooser chooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		chooser.setDialogTitle(
			text("lethenon.wallet.fetch.choose", "Where your copy of the chain is kept"));
		chooser.setSelectedFile(proposedChainFile());
		return chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION
			? Optional.of(chooser.getSelectedFile())
			: Optional.empty();
	}

	/**
	 * The file the chooser of "Fetch the chain" opens with: {@code lethenon-<network>.lethenon} in
	 * the home folder, the network of the wallet in the name, as step 3 of the backup proposes its
	 * file (#812)
	 *
	 * @return the proposed file
	 */
	File proposedChainFile()
	{
		VaultWallet chosen = modelObject.getChosen();
		String network = chosen == null || chosen.network().isBlank() ? "chain" : chosen.network();
		return new File(System.getProperty("user.home"), "lethenon-" + network + ".lethenon");
	}

	private JPanel createView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(title("lblCreateTitle", "lethenon.wallet.create.title", "A new wallet"),
			ToolForm.WIDE);
		view.add(ToolForm.intro(text("lethenon.wallet.create.text",
			"The wallet password seals the wallet in the vault and is not stored. Next you see "
				+ "the 24 words that restore the wallet, once.")),
			ToolForm.INTRO_ROW);
		addNetworkChoice(view, "cbxCreateNetwork");
		addPasswordTwice(view, "txtCreatePassword", "txtCreatePasswordRepeated");
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnCreateConfirmed",
				text("lethenon.wallet.button.create.confirmed", "Create the wallet"),
				event -> onCreateConfirmed(),
				text("lethenon.wallet.tooltip.create.confirmed",
					"create the wallet in the vault and show its 24 words")),
			cancelButton("btnCreateCancelled")), ToolForm.BUTTON_ROW);
		return view;
	}

	private JPanel takeOverView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(title("lblTakeOverTitle", "lethenon.wallet.take.over.title",
			"Take a wallet file over into the vault"), ToolForm.WIDE);
		view.add(ToolForm.intro(text("lethenon.wallet.take.over.text",
			"The sealed file is copied into the vault as it is. The file itself is only read; "
				+ "whether you delete it afterwards is your decision.")),
			ToolForm.INTRO_ROW);
		txtWalletFile.setName("txtWalletFile");
		txtWalletFile.setToolTipText(text("lethenon.wallet.tooltip.file",
			"the wallet file lethenon's 'wallet create' or 'wallet restore' wrote"));
		txtWalletFile.setPropertyModel(
			LambdaModel.of(modelObject::getWalletFile, modelObject::setWalletFile));
		view.add(new JLabel(text("lethenon.input.label.wallet.file", "Wallet file:")));
		view.add(txtWalletFile, "growx, split 2");
		view.add(LethenonSwing.button("btnBrowseWalletFile", "...",
			event -> LethenonSwing.chooseFile(this, modelObject.getWalletFile())
				.ifPresent(txtWalletFile::setText),
			text("lethenon.input.tooltip.browse.wallet.file", "pick the wallet file on your disk")),
			"alignx left, width pref!");
		addNetworkChoice(view, "cbxTakeOverNetwork");
		view.add(new JLabel(text("lethenon.wallet.label.file.password", "Its password:")));
		view.add(
			passwordField("txtTakeOverPassword", false,
				text("lethenon.wallet.tooltip.file.password",
					"the password the file is sealed with; it stays the wallet password")),
			ToolForm.FIELD);
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnTakeOverConfirmed",
				text("lethenon.wallet.button.take.over.confirmed", "Take it over"),
				event -> onTakeOverConfirmed(),
				text("lethenon.wallet.tooltip.take.over.confirmed",
					"open the file with its password and copy it, sealed, into the vault")),
			cancelButton("btnTakeOverCancelled")), ToolForm.BUTTON_ROW);
		return view;
	}

	/**
	 * The wallet password for taking the incoming payments over, with what a sweep costs before
	 * anything is signed, as in the sweep window (#604, #831)
	 */
	private JPanel sweepIncomingView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(title("lblSweepIncomingTitle", "lethenon.wallet.take.over.incoming.title",
			"Take the incoming payments over"), ToolForm.WIDE);
		view.add(
			ToolForm.intro(text("lethenon.wallet.take.over.incoming.text",
				"Each payment to your address moves onto your account with a transfer of its own, "
					+ "without a fee. The wallet password signs them; nothing of it is kept.")),
			ToolForm.INTRO_ROW);
		JTextArea warning = message("txtSweepIncomingWarning", true);
		warning.setText(LethenonSweepPanel.warning(locale));
		warning.setToolTipText(LethenonSweepPanel.costStatement(locale));
		view.add(warning, ToolForm.WIDE + ", wmin 0");
		view.add(new JLabel(text("lethenon.wallet.label.password", "Wallet password:")));
		view.add(passwordField("txtSweepIncomingPassword", false,
			text("lethenon.backup.tooltip.unseal.password",
				"the password this wallet is sealed with in the vault")),
			ToolForm.FIELD);
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnTakeOverIncomingConfirmed",
				text("lethenon.wallet.button.take.over.incoming.confirmed", "Take over"),
				event -> onTakeOverIncomingConfirmed(),
				text("lethenon.wallet.tooltip.take.over.incoming.confirmed",
					"sign one transfer for each payment to your address, onto your account")),
			cancelButton("btnTakeOverIncomingCancelled")), ToolForm.BUTTON_ROW);
		return view;
	}

	private JButton removeWordsButton()
	{
		btnRemoveWords = LethenonSwing.button("btnRemoveWords",
			text("lethenon.wallet.button.remove.words", "Remove words from vault"),
			event -> onRemoveWords(), text("lethenon.wallet.tooltip.remove.words",
				"delete the 24 words this wallet keeps in the vault; your written note stays"));
		btnRemoveWords.setVisible(false);
		return btnRemoveWords;
	}

	/**
	 * The confirmation that removes the 24 words, saying exactly what it does and what stays in
	 * memory, in the maintainer's words (#821, #852)
	 */
	private JPanel removeWordsView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(title("lblRemoveWordsTitle", "lethenon.wallet.remove.words.title",
			"Remove the words from the vault?"), ToolForm.WIDE);
		JTextArea effect = message("txtRemoveWordsEffect", true);
		effect.setText(text("lethenon.wallet.remove.words.effect",
			"The property lethenon.mnemonic is removed from the entry. The internal buffers owned by "
				+ "the plugin are overwritten. The opened vault may keep an immutable String copy in "
				+ "memory until it is garbage collected or the program exits. After the vault is "
				+ "saved, the words are not written to the vault file."));
		effect.setToolTipText(text("lethenon.wallet.tooltip.remove.words.effect",
			"what removing the words does, and what it cannot do"));
		view.add(effect, ToolForm.WIDE + ", wmin 0");
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnRemoveWordsConfirmed",
				text("lethenon.wallet.button.remove.words.confirmed", "Remove the words"),
				event -> onRemoveWordsConfirmed(),
				text("lethenon.wallet.tooltip.remove.words.confirmed",
					"delete the 24 words from this wallet's entry; this cannot be undone")),
			cancelButton("btnRemoveWordsCancelled")), ToolForm.BUTTON_ROW);
		return view;
	}

	private JPanel incomingView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(
			title("lblIncomingTitle", "lethenon.wallet.incoming.title", "Check incoming payments"),
			ToolForm.WIDE);
		view.add(ToolForm.intro(text("lethenon.wallet.incoming.text",
			"Payments to your address can only be found with the wallet's private view key. The "
				+ "wallet password opens the wallet in memory for this check; nothing is kept.")),
			ToolForm.INTRO_ROW);
		view.add(new JLabel(text("lethenon.wallet.label.password", "Wallet password:")));
		view.add(passwordField("txtIncomingPassword", false,
			text("lethenon.backup.tooltip.unseal.password",
				"the password this wallet is sealed with in the vault")),
			ToolForm.FIELD);
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnCheckIncomingConfirmed",
				text("lethenon.wallet.button.check.incoming.confirmed", "Check"),
				event -> onCheckIncomingConfirmed(),
				text("lethenon.wallet.tooltip.check.incoming.confirmed",
					"scan the chain for payments to your address")),
			cancelButton("btnCheckIncomingCancelled")), ToolForm.BUTTON_ROW);
		return view;
	}

	private JPanel restoreView()
	{
		JPanel view = new JPanel(ToolForm.newLayout());
		view.add(title("lblRestoreTitle", "lethenon.wallet.restore.title",
			"Restore a wallet from its 24 words"), ToolForm.WIDE);
		restoreWords = new WordGrid("Words", modelObject.getTypedWords(), locale,
			WordGrid.sayingIn(this::refuse, modelObject::getRefusal));
		view.add(new JLabel(text("lethenon.wallet.label.words", "The 24 words:")), "aligny top");
		view.add(restoreWords, ToolForm.FIELD);
		addNetworkChoice(view, "cbxRestoreNetwork");
		addPasswordTwice(view, "txtRestorePassword", "txtRestorePasswordRepeated");
		view.add(ToolForm.buttons(
			LethenonSwing.button("btnRestoreConfirmed",
				text("lethenon.wallet.button.restore.confirmed", "Restore the wallet"),
				event -> onRestoreConfirmed(),
				text("lethenon.wallet.tooltip.restore.confirmed",
					"derive the wallet from the words and seal it into the vault")),
			cancelButton("btnRestoreCancelled")), ToolForm.BUTTON_ROW);
		return view;
	}

	private JPanel messages()
	{
		JPanel messages = new JPanel(ToolForm.newLayout());
		messages.add(txtRefusal, ToolForm.WIDE + ", wmin 0, hidemode 3");
		messages.add(txtNotice, ToolForm.WIDE + ", wmin 0, hidemode 3");
		txtRefusal.setToolTipText(text("lethenon.wallet.tooltip.refusal",
			"why the last action did not happen, and what to do"));
		txtNotice
			.setToolTipText(text("lethenon.wallet.tooltip.notice", "what the last action did"));
		txtRefusal.setVisible(false);
		txtNotice.setVisible(false);
		return messages;
	}

	private void addNetworkChoice(final JPanel view, final String name)
	{
		JMComboBox<WalletNetwork, ComboBoxModel<WalletNetwork>> network = new JMComboBox<>(
			new EnumComboBoxModel<>(WalletNetwork.class, WalletNetwork.TESTNET, Set.of()));
		network.setName(name);
		network.setToolTipText(text("lethenon.wallet.tooltip.network.choice",
			"the network this wallet is for; on the test network LETH has no monetary value"));
		network.setRenderer(new DefaultListCellRenderer()
		{
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value,
				final int index, final boolean isSelected, final boolean cellHasFocus)
			{
				Object shown = value instanceof WalletNetwork kind
					? kind.displayName(locale)
					: value;
				return super.getListCellRendererComponent(list, shown, index, isSelected,
					cellHasFocus);
			}
		});
		network.setPropertyModel(LambdaModel.of(modelObject::getNetwork, modelObject::setNetwork));
		view.add(new JLabel(text("lethenon.wallet.label.network", "Network:")));
		view.add(network, "alignx left, width pref!");
	}

	private void addPasswordTwice(final JPanel view, final String name, final String repeatedName)
	{
		view.add(new JLabel(text("lethenon.wallet.label.password", "Wallet password:")));
		view.add(
			passwordField(name, false,
				text("lethenon.wallet.tooltip.password",
					"seals the wallet in the vault; it is not stored, so keep it in mind")),
			ToolForm.FIELD);
		view.add(new JLabel(text("lethenon.wallet.label.password.repeated", "Once more:")));
		view.add(
			passwordField(repeatedName, true,
				text("lethenon.wallet.tooltip.password.repeated",
					"the same password again, so a typing error does not lock you out")),
			ToolForm.FIELD);
	}

	private JMPasswordField passwordField(final String name, final boolean repeated,
		final String tooltip)
	{
		JMPasswordField field = new JMPasswordField(34);
		field.setName(name);
		field.setToolTipText(tooltip);
		field.setPropertyModel(repeated
			? LambdaModel.of(modelObject::getPasswordRepeated, modelObject::setPasswordRepeated)
			: LambdaModel.of(modelObject::getPassword, modelObject::setPassword));
		passwordFields.add(field);
		return field;
	}

	private JButton createButton(final String name)
	{
		return LethenonSwing.button(name,
			text("lethenon.wallet.button.create", "Create a new wallet"), event -> onCreate(),
			text("lethenon.wallet.tooltip.create",
				"a new wallet, sealed into the vault; you write its 24 words down once"));
	}

	private JButton takeOverButton(final String name)
	{
		return LethenonSwing.button(name,
			text("lethenon.wallet.button.take.over", "Take over a wallet file"),
			event -> onTakeOver(), text("lethenon.wallet.tooltip.take.over",
				"a wallet file lethenon's command line wrote, copied sealed into the vault"));
	}

	private JButton restoreButton(final String name)
	{
		return LethenonSwing.button(name,
			text("lethenon.wallet.button.restore", "Restore from 24 words"), event -> onRestore(),
			text("lethenon.wallet.tooltip.restore",
				"a wallet you have the 24 words of, restored into the vault"));
	}

	private JButton cancelButton(final String name)
	{
		return LethenonSwing.button(name, text("lethenon.wallet.button.cancel", "Cancel"),
			event -> onFormCancelled(),
			text("lethenon.wallet.tooltip.cancel", "back, without changing the vault"));
	}

	private JLabel title(final String name, final String key, final String defaultText)
	{
		return title(name, text(key, defaultText));
	}

	/**
	 * The title of a view: larger and bold
	 *
	 * @param name
	 *            the component name
	 * @param text
	 *            the title
	 * @return the label
	 */
	static JLabel title(final String name, final String text)
	{
		JLabel title = new JLabel(text);
		title.setName(name);
		Font base = title.getFont();
		title.setFont(base.deriveFont(Font.BOLD, base.getSize2D() * 1.4f));
		return title;
	}

	private DefaultListCellRenderer walletRenderer()
	{
		return TextAsWritten.on(new DefaultListCellRenderer()
		{
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value,
				final int index, final boolean isSelected, final boolean cellHasFocus)
			{
				Object shown = value instanceof VaultWallet wallet ? wallet.title() : value;
				return super.getListCellRendererComponent(list, shown, index, isSelected,
					cellHasFocus);
			}
		});
	}

	/**
	 * A text that wraps instead of widening the window, read-only, for refusals, notices and values
	 * a person copies by eye
	 *
	 * @param name
	 *            the component name
	 * @param bold
	 *            whether it is set in bold
	 * @return the text area
	 */
	static JTextArea message(final String name, final boolean bold)
	{
		JTextArea message = new JTextArea();
		message.setName(name);
		message.setEditable(false);
		message.setLineWrap(true);
		message.setWrapStyleWord(true);
		message.setOpaque(false);
		Font base = new JLabel().getFont();
		message.setFont(bold ? base.deriveFont(Font.BOLD) : base);
		return message;
	}

	private String text(final String key, final String defaultValue)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}
}
