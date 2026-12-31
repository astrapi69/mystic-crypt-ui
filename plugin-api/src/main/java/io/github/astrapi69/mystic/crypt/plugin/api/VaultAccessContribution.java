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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.util.List;
import java.util.Optional;

import org.pf4j.ExtensionPoint;

/**
 * Declared by a plugin that keeps entries in the vault
 * (docs/decisions/plugin-vault-access-2026-10-31.md). The host connects it with a
 * {@link VaultAccess} bound to its marker, but only when the marker lies in the plugin's own
 * namespace: the plugin's id without the {@code -plugin} suffix, then a dot. A plugin with id
 * {@code lethenon-plugin} may mark {@code lethenon.wallet}, never another plugin's entries.
 * <p>
 * A plugin that keeps two kinds of entries brings two contributions, each with a marker of its own:
 * the host connects each with an access that reaches the entries of that marker alone
 */
public interface VaultAccessContribution extends ExtensionPoint
{

	/**
	 * The name of the custom property that marks this plugin's entries
	 *
	 * @return the marker, in the plugin's own namespace
	 */
	String getEntryMarker();

	/**
	 * Hands the plugin its access; called once, by the host
	 *
	 * @param access
	 *            the access bound to this plugin's marker
	 */
	void connect(VaultAccess access);

	/**
	 * Called before the host locks or closes the vault, while the entries are still there, so the
	 * plugin can drop and overwrite what it holds. The default holds nothing and does nothing
	 */
	default void vaultClosing()
	{
	}

	/**
	 * The line the host shows before something leaves the vault: in the dialog of a KDBX export,
	 * and before an attachment of an entry this plugin marks is saved to a file. One or two short
	 * sentences on what the file holds and what is needed to use it, in the user's language. Asked
	 * anew each time, so the line can say what the plugin finds in the vault at that moment. The
	 * default says nothing (#810)
	 *
	 * @param export
	 *            what leaves the vault
	 * @return the line, or empty when there is nothing to say
	 */
	default Optional<String> exportNotice(final VaultExport export)
	{
		return Optional.empty();
	}

	/**
	 * The line for an export that holds only some entries, {@link VaultExport#SELECTED_ENTRIES}
	 * (#1118). The host asks only a plugin that marks at least one of the chosen entries, and hands
	 * it those of them as they go into the file: with the fields the user chose and nothing else,
	 * so the line can say what the file really holds. They are copies; changing them changes
	 * nothing in the vault. The default gives the line of {@link #exportNotice(VaultExport)}
	 *
	 * @param export
	 *            what leaves the vault
	 * @param entries
	 *            the chosen entries this plugin marks, as they are written to the file
	 * @return the line, or empty when there is nothing to say
	 */
	default Optional<String> exportNotice(final VaultExport export, final List<PluginEntry> entries)
	{
		return exportNotice(export);
	}
}
