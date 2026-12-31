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

import java.util.UUID;

import io.github.astrapi69.lethenon.AddressText;

/**
 * A recipient of the address book (#1281)
 *
 * @param id
 *            the identifier of the vault entry that keeps the recipient, {@code null} for
 *            {@link #NOBODY}
 * @param name
 *            what the person calls the recipient: the title of the entry
 * @param network
 *            the network the address belongs to, {@code null} for {@link #NOBODY}
 * @param address
 *            the published address in lethenon's present form, with its network and its checksum
 */
record Contact(UUID id, String name, WalletNetwork network, String address) {

	/** What a list shows while no saved recipient is chosen */
	static final Contact NOBODY = new Contact(null, "", null, "");

	/**
	 * Whether a text is this recipient's address, in whatever form lethenon reads for its network
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @return true when the transfer would go to this recipient
	 */
	boolean isAddressedBy(final String recipient)
	{
		return network != null && AddressBook.published(recipient, network)
			.filter(AddressText.recorded(address)::equals).isPresent();
	}

	/**
	 * The name, by which a list finds the recipient whose first letter is typed
	 *
	 * @return what the person calls the recipient
	 */
	@Override
	public String toString()
	{
		return name;
	}
}
