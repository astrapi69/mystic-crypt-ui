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

import java.util.List;
import java.util.UUID;

import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.PublishedAddress;

/**
 * A wallet as the overview lists it: what can be shown without the wallet password
 *
 * @param id
 *            the vault entry's identifier
 * @param title
 *            the entry's title
 * @param network
 *            "testnet", "mainnet", or empty when the entry names none
 * @param address
 *            the public address the entry records, in the form it records it
 * @param mlDsaAccount
 *            the public key of the ML-DSA-65 account the entry records, empty on an older entry
 *            until it is unsealed once (#700)
 */
record VaultWallet(UUID id, String title, String network, String address, String mlDsaAccount) {

	/**
	 * The address as it is shown and passed on, written for the network of this wallet (#924)
	 *
	 * @return the address with its network and its checksum, see {@link WrittenAddress}
	 */
	String writtenAddress()
	{
		return WrittenAddress.of(address, network);
	}

	/**
	 * The public keys of the wallet's accounts, as the entry records them
	 *
	 * @return the Ed25519 account, which is the address's spend key, and after it the ML-DSA-65
	 *         account once the entry records its key
	 */
	List<Bytes> accounts()
	{
		Bytes ed25519Account = PublishedAddress.parse(address).spendKey();
		return mlDsaAccount.isEmpty()
			? List.of(ed25519Account)
			: List.of(ed25519Account, Bytes.ofHex(mlDsaAccount));
	}

	/**
	 * The name the list of the overview shows. The list compares it with a letter typed in it, so
	 * the letter chooses the wallet whose name begins with it
	 *
	 * @return the title
	 */
	@Override
	public String toString()
	{
		return title;
	}
}
