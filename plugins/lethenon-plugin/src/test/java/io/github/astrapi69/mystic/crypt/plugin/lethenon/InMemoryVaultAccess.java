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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;

/**
 * A vault access in memory that keeps the host's rules (#677): only entries with the marker are
 * read, as copies; a closed vault refuses writes and reads as empty, a read-only one refuses
 * writes.
 */
final class InMemoryVaultAccess implements VaultAccess
{

	final List<PluginEntry> stored = new ArrayList<>();

	private final String marker;

	boolean available = true;

	boolean readOnly;

	/** What a change of an entry fails with, or null when it does not */
	RuntimeException failure;

	/** How often an entry was changed: every change leaves the vault to be saved */
	int changes;

	/** An access to the wallets */
	InMemoryVaultAccess()
	{
		this(WalletVault.WALLET);
	}

	/**
	 * An access to the entries of one marker
	 *
	 * @param marker
	 *            the property that marks them
	 */
	InMemoryVaultAccess(final String marker)
	{
		this.marker = marker;
	}

	@Override
	public boolean isAvailable()
	{
		return available;
	}

	@Override
	public List<PluginEntry> entries()
	{
		if (!available)
		{
			return List.of();
		}
		return stored.stream().filter(entry -> entry.getProperty(marker).isPresent())
			.map(InMemoryVaultAccess::copyOf).toList();
	}

	@Override
	public void add(final PluginEntry entry)
	{
		requireAvailable();
		stored.add(copyOf(entry));
	}

	@Override
	public void change(final PluginEntry entry)
	{
		requireAvailable();
		if (failure != null)
		{
			throw failure;
		}
		for (int index = 0; index < stored.size(); index++)
		{
			if (stored.get(index).getId().equals(entry.getId()))
			{
				changes++;
				stored.set(index, copyOf(entry));
				return;
			}
		}
		throw new VaultAccessRefusedException("no entry " + entry.getId());
	}

	@Override
	public void remove(final UUID id)
	{
		requireAvailable();
		stored.removeIf(entry -> entry.getId().equals(id));
	}

	private void requireAvailable()
	{
		if (!available)
		{
			throw new VaultAccessRefusedException("the vault is locked");
		}
		if (readOnly)
		{
			throw new VaultAccessRefusedException("the vault is read-only");
		}
	}

	private static PluginEntry copyOf(final PluginEntry entry)
	{
		PluginEntry copy = new PluginEntry(entry.getId());
		copy.setTitle(entry.getTitle());
		copy.setProperties(entry.getProperties());
		for (String name : entry.getAttachmentNames())
		{
			copy.setAttachment(name, entry.getAttachment(name).orElseThrow());
		}
		return copy;
	}

	/** The values of an entry's custom properties by name */
	static Map<String, String> valuesOf(final PluginEntry entry)
	{
		Map<String, String> values = new LinkedHashMap<>();
		entry.getProperties().forEach(property -> values.put(property.name(), property.value()));
		return values;
	}
}
