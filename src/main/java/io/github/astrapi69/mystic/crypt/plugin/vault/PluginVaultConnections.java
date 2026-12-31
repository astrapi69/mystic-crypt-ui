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
package io.github.astrapi69.mystic.crypt.plugin.vault;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;

import io.github.astrapi69.mystic.crypt.keepass.EntryExportChoice;
import io.github.astrapi69.mystic.crypt.lock.LockSteps;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSignerContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultExport;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCrypt;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCryptContribution;
import lombok.extern.java.Log;

/**
 * Connects the plugins that keep entries in the vault, each with an access bound to a marker in its
 * own namespace, and tells them before the vault locks or closes
 * (docs/decisions/plugin-vault-access-2026-10-31.md). A plugin that declares one of the other
 * abilities of the host, the encryption by the vault's key file or the signing of files, is handed
 * it here as well
 */
@Log
public final class PluginVaultConnections
{

	private static final String PLUGIN_SUFFIX = "-plugin";

	private final VaultState vault;

	private final List<VaultAccessContribution> connected = new ArrayList<>();

	/**
	 * The connections over one vault state
	 *
	 * @param vault
	 *            the vault's state
	 */
	public PluginVaultConnections(final VaultState vault)
	{
		this.vault = vault;
	}

	/**
	 * Connects a plugin, when its marker lies in its own namespace. A plugin that fails here is
	 * logged and stops neither the start nor the others; one that fails after it was handed the
	 * access still hears that the vault is closing, since it may hold on to it
	 *
	 * @param pluginId
	 *            the plugin's id, as its descriptor gives it
	 * @param contribution
	 *            the plugin's declaration
	 * @return true when the plugin is connected, false when its marker is refused or it fails
	 */
	public boolean connect(final String pluginId, final VaultAccessContribution contribution)
	{
		return connects(pluginId, () -> connectWithItsMarker(pluginId, contribution));
	}

	/**
	 * Hands a plugin the encryption by the signed-in vault's key file (#678). A plugin that fails
	 * here is logged and stops neither the start nor the others
	 *
	 * @param pluginId
	 *            the plugin's id, as its descriptor gives it
	 * @param contribution
	 *            the plugin's declaration
	 * @param keyCrypt
	 *            the encryption, which never hands out the key
	 * @return true when the plugin is connected, false when it fails
	 */
	public static boolean connect(final String pluginId,
		final VaultKeyCryptContribution contribution, final VaultKeyCrypt keyCrypt)
	{
		return connects(pluginId, () -> {
			contribution.connect(keyCrypt);
			return true;
		});
	}

	/**
	 * Hands a plugin what signs files for it (#1092). A plugin that fails here is logged and stops
	 * neither the start nor the others
	 *
	 * @param pluginId
	 *            the plugin's id, as its descriptor gives it
	 * @param contribution
	 *            the plugin's declaration
	 * @param signer
	 *            the signer
	 * @return true when the plugin is connected, false when it fails
	 */
	public static boolean connect(final String pluginId,
		final OpenPgpSignerContribution contribution, final OpenPgpSigner signer)
	{
		return connects(pluginId, () -> {
			contribution.connect(signer);
			return true;
		});
	}

	/**
	 * Hands a plugin what makes and changes OpenPGP keys for it (#642). A plugin that fails here is
	 * logged and stops neither the start nor the others
	 *
	 * @param pluginId
	 *            the plugin's id, as its descriptor gives it
	 * @param contribution
	 *            the plugin's declaration
	 * @param keyMaintenance
	 *            the maintenance of keys
	 * @return true when the plugin is connected, false when it fails
	 */
	public static boolean connect(final String pluginId,
		final OpenPgpKeyMaintenanceContribution contribution,
		final OpenPgpKeyMaintenance keyMaintenance)
	{
		return connects(pluginId, () -> {
			contribution.connect(keyMaintenance);
			return true;
		});
	}

	private static boolean connects(final String pluginId, final BooleanSupplier connection)
	{
		try
		{
			return connection.getAsBoolean();
		}
		catch (RuntimeException | LinkageError failed)
		{
			log.log(Level.SEVERE, "the plugin " + pluginId + " failed while it was connected",
				failed);
			return false;
		}
	}

	private boolean connectWithItsMarker(final String pluginId,
		final VaultAccessContribution contribution)
	{
		String marker = contribution.getEntryMarker();
		if (!isInNamespace(pluginId, marker))
		{
			log.warning("the plugin " + pluginId + " asked for vault entries marked '" + marker
				+ "', outside its namespace '" + namespaceOf(pluginId)
				+ ".': it gets no vault access");
			return false;
		}
		if (connected.stream().noneMatch(known -> known == contribution))
		{
			connected.add(contribution);
			contribution.connect(new MarkedEntryAccess(marker, vault));
		}
		return true;
	}

	/**
	 * Tells every connected plugin that the vault is about to be locked or closed. A plugin that
	 * fails here is logged and does not stop the lock or the others
	 */
	public void vaultClosing()
	{
		for (VaultAccessContribution contribution : connected)
		{
			LockSteps.runEach(contribution::vaultClosing);
		}
	}

	/**
	 * The lines the connected plugins give before the whole vault is exported to a KeePass file
	 * (#810)
	 *
	 * @return the lines, in the order the plugins were connected; empty when none gives one
	 */
	public List<String> databaseExportNotices()
	{
		List<String> notices = new ArrayList<>();
		for (VaultAccessContribution contribution : connected)
		{
			noticeOf(contribution, VaultExport.DATABASE).ifPresent(notices::add);
		}
		return notices;
	}

	/**
	 * The lines the connected plugins give before chosen entries are exported to a KeePass file of
	 * their own (#1118). Only a plugin that marks at least one of the chosen entries is asked, and
	 * it is handed those entries as they go into the file, so its line follows the choice of fields
	 *
	 * @param selected
	 *            the chosen entries of the vault, which are left as they are
	 * @param choice
	 *            what of each entry goes into the file
	 * @return the lines, in the order the plugins were connected; empty when none gives one
	 */
	public List<String> selectedEntriesExportNotices(final List<MysticCryptEntryModelBean> selected,
		final EntryExportChoice choice)
	{
		List<String> notices = new ArrayList<>();
		for (VaultAccessContribution contribution : connected)
		{
			List<PluginEntry> marked = selected.stream()
				.filter(entry -> VaultEntryProperties.valuesOf(entry).keySet()
					.contains(contribution.getEntryMarker()))
				.map(choice::exportedCopyOf).map(PluginEntries::keptEntryOf).toList();
			if (!marked.isEmpty())
			{
				noticeOf(contribution, VaultExport.SELECTED_ENTRIES, marked)
					.ifPresent(notices::add);
			}
		}
		return notices;
	}

	/**
	 * What the plugins that mark an entry say before one of the entry's attachments is saved to a
	 * file (#810): a line of each, since an entry can carry several markers (#1281)
	 *
	 * @param entry
	 *            the entry whose attachment is about to leave the vault
	 * @return the lines, one below the other, or empty when no connected plugin marks the entry or
	 *         none gives a line
	 */
	public Optional<String> attachmentExportNotice(final MysticCryptEntryModelBean entry)
	{
		Set<String> names = VaultEntryProperties.valuesOf(entry).keySet();
		return connected.stream()
			.filter(contribution -> names.contains(contribution.getEntryMarker()))
			.map(contribution -> noticeOf(contribution, VaultExport.ATTACHMENT))
			.flatMap(Optional::stream).reduce((lines, line) -> lines + "\n" + line);
	}

	/**
	 * A plugin's line, or none when it gives a blank one or fails: the line informs the user, and a
	 * plugin that cannot give it does not stop the export
	 */
	private static Optional<String> noticeOf(final VaultAccessContribution contribution,
		final VaultExport export)
	{
		return noticeOf(contribution, export, null);
	}

	/**
	 * A plugin's line for an export of the given entries, or of what the export says when there are
	 * none
	 */
	private static Optional<String> noticeOf(final VaultAccessContribution contribution,
		final VaultExport export, final List<PluginEntry> entries)
	{
		try
		{
			Optional<String> notice = entries == null
				? contribution.exportNotice(export)
				: contribution.exportNotice(export, entries);
			return notice == null ? Optional.empty() : notice.filter(line -> !line.isBlank());
		}
		catch (RuntimeException | LinkageError failed)
		{
			log.log(Level.SEVERE, "a plugin failed to give its line for the export of " + export,
				failed);
			return Optional.empty();
		}
	}

	private static boolean isInNamespace(final String pluginId, final String marker)
	{
		String prefix = namespaceOf(pluginId) + ".";
		return marker != null && marker.startsWith(prefix) && prefix.length() < marker.length();
	}

	private static String namespaceOf(final String pluginId)
	{
		return pluginId.endsWith(PLUGIN_SUFFIX)
			? pluginId.substring(0, pluginId.length() - PLUGIN_SUFFIX.length())
			: pluginId;
	}
}
