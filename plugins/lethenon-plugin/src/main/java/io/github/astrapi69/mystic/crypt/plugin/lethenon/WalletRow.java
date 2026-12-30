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
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The row of a lethenon window that says which wallet an action signs with (#706, README defect
 * G1): the wallet in the vault the overview shows, named and never a file, or, while the overview
 * shows none, the wallet file field, which still works for a file not taken over yet. One component
 * for every window that signs, so they cannot drift apart.
 */
final class WalletRow
{

	private final LethenonVault vault;

	private final Locale locale;

	private final JMTextField txtWalletFile;

	private final JMTextField txtFromWallet;

	private final JLabel lblFromWallet = new JLabel();

	private final JLabel lblWalletFile = new JLabel();

	/**
	 * Why the file field is there: no wallet of the vault is chosen (#718, the maintainer's
	 * decision A of 31 October 2026); it goes with the field
	 */
	private final JTextArea txtWalletFileNote = LethenonWalletPanel.message("txtWalletFileNote",
		false);

	private final JButton btnBrowseWalletFile;

	private Runnable unfollow = () -> {
	};

	/**
	 * Instantiates a new {@link WalletRow}
	 *
	 * @param vault
	 *            the plugin's view of the vault, whose wallet the row follows
	 * @param locale
	 *            the language of the window
	 * @param walletFile
	 *            the window's wallet file field, bound to its model
	 * @param browse
	 *            what the file chooser button does
	 */
	WalletRow(final LethenonVault vault, final Locale locale, final JMTextField walletFile,
		final Runnable browse)
	{
		this.vault = vault;
		this.locale = locale;
		this.txtWalletFile = walletFile;
		txtFromWallet = AnswerFields.readOnly("txtFromWallet", text(
			"lethenon.send.tooltip.from.wallet",
			"the wallet in the vault the overview shows; its password is asked for this action only"));
		lblFromWallet.setText(text("lethenon.send.label.from.wallet", "Wallet:"));
		lblWalletFile.setText(text("lethenon.input.label.wallet.file", "Wallet file:"));
		txtWalletFileNote.setText(text("lethenon.input.wallet.file.note",
			"No wallet of the vault is chosen in \"Wallet\", so the wallet comes from this file."));
		txtWalletFileNote.setToolTipText(text("lethenon.input.tooltip.wallet.file.note",
			"choose a wallet in \"Wallet\" to use the one in the vault instead"));
		btnBrowseWalletFile = LethenonSwing.button("btnBrowseWalletFile", "...",
			event -> browse.run(), text("lethenon.input.tooltip.browse.wallet.file",
				"pick your wallet file on your disk"));
	}

	/**
	 * Adds the row to a window's form, following the vault's wallet until {@link #stop()}
	 *
	 * @param form
	 *            the form, laid out by {@link ToolForm}
	 */
	void addTo(final JPanel form)
	{
		form.add(lblFromWallet, "hidemode 3");
		form.add(txtFromWallet, ToolForm.FIELD + ", hidemode 3");
		form.add(lblWalletFile, "hidemode 3");
		form.add(txtWalletFile, "growx, split 2, hidemode 3");
		form.add(btnBrowseWalletFile, "alignx left, width pref!, hidemode 3");
		form.add(txtWalletFileNote, "skip, growx, wmin 0, hidemode 3");
		unfollow = vault.whenTheWalletChanges(wallet -> show());
		show();
	}

	/**
	 * Where the wallet comes from for one action: the vault's wallet, unsealed in memory with the
	 * password, or the wallet file. The caller overwrites the password after the action
	 *
	 * @param password
	 *            the password the person typed
	 * @param walletFile
	 *            the wallet file, used only while the overview shows no wallet
	 * @return the source
	 */
	WalletSource source(final char[] password, final Path walletFile)
	{
		Optional<VaultWallet> chosen = vault.chosen();
		return chosen.isPresent()
			? () -> unsealed(chosen.get(), password)
			: () -> LethenonWallets.open(walletFile, password);
	}

	/**
	 * Asks for the wallet's password at the click and runs one action with the wallet it opens
	 * (A2.2 of #804). The password is overwritten once the action ends, whether it succeeded or not
	 *
	 * @param <T>
	 *            what the action gives
	 * @param question
	 *            whom to ask
	 * @param window
	 *            the window that asks
	 * @param purpose
	 *            what the password is asked for, as the window says it
	 * @param walletFile
	 *            the wallet file, used only while the overview shows no wallet
	 * @param action
	 *            what is done with the wallet
	 * @return what the action gave, or empty when the person cancelled the question
	 * @throws IOException
	 *             if the action cannot read or write a file
	 */
	<T> Optional<T> withAskedPassword(final PasswordQuestion question, final JComponent window,
		final String purpose, final Path walletFile, final WalletAction<T> action)
		throws IOException
	{
		Optional<char[]> asked = question.ask(window, purpose);
		if (asked.isEmpty())
		{
			return Optional.empty();
		}
		char[] password = asked.get();
		try
		{
			return Optional.of(action.with(source(password, walletFile)));
		}
		finally
		{
			Arrays.fill(password, '\0');
		}
	}

	/**
	 * Unseals the vault's wallet for one action. An empty password is asked for, not tried, and one
	 * that does not open the wallet is refused as for a wallet file, with the wallet named and the
	 * library's refusal as the cause: the refusal used to leave the click, and the window showed no
	 * answer at all
	 *
	 * @param wallet
	 *            the wallet the overview shows
	 * @param password
	 *            the password the person typed
	 * @return the wallet, unsealed in memory
	 */
	private Wallet unsealed(final VaultWallet wallet, final char[] password)
	{
		if (password == null || password.length == 0)
		{
			throw new IllegalArgumentException(
				LethenonMessages.format("lethenon.wallet.password.empty",
					"type the password of {0} first", locale, wallet.title()));
		}
		try
		{
			return vault.open(wallet.id(), password).wallet();
		}
		catch (SecurityException refused)
		{
			throw new IllegalArgumentException(LethenonMessages.format(
				"lethenon.wallet.password.wrong.vault",
				"this password does not open {0} from the vault; type it again, the password of "
					+ "the wallet, not of the vault",
				locale, wallet.title()), refused);
		}
	}

	/**
	 * Enables or disables the wallet's fields, for a window where signing is optional
	 *
	 * @param enabled
	 *            whether the wallet is needed
	 */
	void setEnabled(final boolean enabled)
	{
		txtWalletFile.setEnabled(enabled);
		btnBrowseWalletFile.setEnabled(enabled);
		txtFromWallet.setEnabled(enabled);
	}

	/** Stops following the vault's wallet, when the window closes */
	void stop()
	{
		unfollow.run();
	}

	private void show()
	{
		Optional<VaultWallet> chosen = vault.chosen();
		boolean fromTheVault = chosen.isPresent();
		chosen.ifPresent(wallet -> AnswerFields.setText(txtFromWallet, LethenonMessages
			.format("lethenon.send.from.wallet", "{0}, from the vault", locale, wallet.title())));
		lblFromWallet.setVisible(fromTheVault);
		txtFromWallet.setVisible(fromTheVault);
		lblWalletFile.setVisible(!fromTheVault);
		txtWalletFile.setVisible(!fromTheVault);
		btnBrowseWalletFile.setVisible(!fromTheVault);
		txtWalletFileNote.setVisible(!fromTheVault);
		if (txtWalletFile.getParent() != null)
		{
			txtWalletFile.getParent().revalidate();
		}
	}

	private String text(final String key, final String defaultValue)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}

	/**
	 * One action with the wallet a source opens
	 *
	 * @param <T>
	 *            what the action gives
	 */
	@FunctionalInterface
	interface WalletAction<T>
	{
		/**
		 * Runs the action
		 *
		 * @param source
		 *            where the wallet comes from
		 * @return what the action gives
		 * @throws IOException
		 *             if the action cannot read or write a file
		 */
		T with(WalletSource source) throws IOException;
	}
}
