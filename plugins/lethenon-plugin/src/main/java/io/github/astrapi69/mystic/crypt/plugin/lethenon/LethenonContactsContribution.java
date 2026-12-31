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
import java.util.Locale;
import java.util.Optional;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultExport;

/**
 * Declares the plugin's second kind of vault entries, the recipients of its {@link AddressBook}
 * (#1281). The wallets have a contribution of their own, {@link LethenonVaultContribution}: a
 * contribution has one marker, and the access the host hands it reaches the entries of that marker
 * alone
 */
@Extension
public class LethenonContactsContribution implements VaultAccessContribution
{

	/**
	 * The contribution the host creates through pf4j
	 */
	public LethenonContactsContribution()
	{
	}

	@Override
	public String getEntryMarker()
	{
		return AddressBook.CONTACT;
	}

	@Override
	public void connect(final VaultAccess access)
	{
		AddressBook.current().connect(access);
	}

	@Override
	public Optional<String> exportNotice(final VaultExport export)
	{
		return AddressBook.current().exportNotice(export, Locale.getDefault());
	}

	/**
	 * The line before chosen entries are exported to a KeePass file of their own, about the
	 * recipients among them
	 *
	 * @param export
	 *            what leaves the vault
	 * @param entries
	 *            the chosen recipients, as they are written to the file
	 * @return the line, or empty when the file names no recipient's address
	 */
	@Override
	public Optional<String> exportNotice(final VaultExport export, final List<PluginEntry> entries)
	{
		return AddressBook.current().exportNotice(export, entries, Locale.getDefault());
	}
}
