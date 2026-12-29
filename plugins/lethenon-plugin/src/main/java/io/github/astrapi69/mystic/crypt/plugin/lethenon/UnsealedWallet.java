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

import io.github.astrapi69.lethenon.Wallet;

/**
 * A wallet unsealed in memory for one action, with what its entry records about it and is not true:
 * the address, and the public key of its ML-DSA-65 account
 *
 * @param wallet
 *            the unsealed wallet; it is not kept beyond the action, which closes it
 * @param addressMismatch
 *            both addresses when the recorded one is not the wallet's, for the question of #716
 * @param accountKeyDiffers
 *            whether the entry records the key of an ML-DSA-65 account the wallet does not have
 */
record UnsealedWallet(Wallet wallet, Optional<AddressMismatch> addressMismatch,
	boolean accountKeyDiffers) {

	/**
	 * Runs a step that belongs to opening the wallet, and closes the wallet when it fails: whoever
	 * asked for the wallet then does not get it and cannot close it. The step asks the person about
	 * the entry, for instance, and the vault may be locked meanwhile
	 *
	 * @param step
	 *            the step
	 */
	void closeIfThisFails(final Runnable step)
	{
		try
		{
			step.run();
		}
		catch (final RuntimeException failed)
		{
			wallet.close();
			throw failed;
		}
	}
}
