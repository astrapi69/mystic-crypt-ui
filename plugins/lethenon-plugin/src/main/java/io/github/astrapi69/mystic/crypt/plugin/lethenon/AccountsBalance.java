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

import java.time.Instant;

import io.github.astrapi69.lethenon.Amount;

/**
 * The balance of a wallet's two accounts, read from the chain with the public keys its entry
 * records (#700)
 *
 * @param ed25519
 *            the balance of the Ed25519 account, whose key is the address's spend key
 * @param mlDsa
 *            the balance of the ML-DSA-65 account, zero while the entry records no key for it
 * @param lastBlock
 *            when the last block of the chain the balance was read from was mined: the balance is
 *            as of then (#831)
 * @param waiting
 *            the transfers of both accounts that wait for a block (#921)
 * @param transfers
 *            the transfers of both accounts themselves, waiting and in the blocks, from which the
 *            overview sees that one vanished (#921)
 */
record AccountsBalance(Amount ed25519, Amount mlDsa, Instant lastBlock, WaitingTransfers waiting,
	WalletTransfers transfers) {

	/**
	 * @return what both accounts hold together; one-time payments are not in it
	 */
	Amount total()
	{
		return ed25519.plus(mlDsa);
	}

	/**
	 * @return what both accounts hold once the waiting transfers are in a block: what the next
	 *         transfer can still spend
	 */
	Amount afterWaiting()
	{
		return total().minus(waiting.amount());
	}
}
