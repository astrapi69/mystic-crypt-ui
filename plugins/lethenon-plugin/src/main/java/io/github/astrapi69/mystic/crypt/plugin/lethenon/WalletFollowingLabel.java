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

import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.JLabel;

/**
 * The label of a row that follows the vault's wallet for as long as its window is on the screen.
 * Swing takes the components of a window off the screen when it closes, but also when it is
 * minimised, and puts them back when it is restored, so the row stops following with the one and
 * follows again with the other. It is told the wallet at once then, since another one may have been
 * chosen meanwhile
 */
final class WalletFollowingLabel extends JLabel
{

	private static final long serialVersionUID = 1L;

	private final transient LethenonVault vault;

	private final transient Consumer<Optional<VaultWallet>> listener;

	private transient Runnable unfollow = () -> {
	};

	/**
	 * Instantiates a new {@link WalletFollowingLabel}, which follows the wallet once it is told to
	 *
	 * @param vault
	 *            the plugin's view of the vault
	 * @param listener
	 *            told the wallet, or empty while there is none
	 */
	WalletFollowingLabel(final LethenonVault vault, final Consumer<Optional<VaultWallet>> listener)
	{
		this.vault = vault;
		this.listener = listener;
	}

	/** Tells the listener the wallet, at once and on every change */
	void follow()
	{
		unfollow.run();
		unfollow = vault.whenTheWalletChanges(listener);
		listener.accept(vault.chosen());
	}

	@Override
	public void addNotify()
	{
		super.addNotify();
		follow();
	}

	@Override
	public void removeNotify()
	{
		unfollow.run();
		super.removeNotify();
	}
}
