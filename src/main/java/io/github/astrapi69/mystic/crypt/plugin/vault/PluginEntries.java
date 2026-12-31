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
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PickedEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;

/**
 * Translates between the entries of the vault and what a plugin sees of one (#1092). The vault's
 * class is the one its files are written from and stays inside the host; a plugin gets a
 * {@link PluginEntry} or a {@link PickedEntry}, and only what is different in the entry it hands
 * back reaches the vault's own
 */
public final class PluginEntries
{

	private PluginEntries()
	{
	}

	/**
	 * What the plugin that keeps an entry sees of it. An entry without an identifier, which opening
	 * a vault leaves none of, gets one here that the vault does not know
	 *
	 * @param entry
	 *            the vault's entry, which is left as it is
	 * @return its identifier, title, custom properties and attachments, sharing nothing with it
	 */
	static PluginEntry keptEntryOf(final MysticCryptEntryModelBean entry)
	{
		PluginEntry kept = new PluginEntry(
			Objects.requireNonNullElseGet(entry.getId(), UUID::randomUUID));
		kept.setTitle(orEmpty(entry.getTitle()));
		kept.setProperties(propertiesOf(entry));
		for (FileContentInfo attachment : attachmentsOf(entry))
		{
			String name = nameOf(attachment);
			if (!kept.getAttachmentNames().contains(name))
			{
				kept.setAttachment(name, contentOf(attachment));
			}
		}
		return kept;
	}

	/**
	 * What an action sees of the entry the user picked
	 *
	 * @param entry
	 *            the vault's entry, which is left as it is
	 * @return its title, password and custom properties, sharing no array with it
	 */
	public static PickedEntry pickedEntryOf(final MysticCryptEntryModelBean entry)
	{
		return new PickedEntry(orEmpty(entry.getTitle()), orEmpty(entry.getPassword()),
			propertiesOf(entry));
	}

	/**
	 * A new entry of the vault from the one a plugin made
	 *
	 * @param entry
	 *            the plugin's entry
	 * @return the vault's entry, sharing nothing with it
	 */
	static MysticCryptEntryModelBean newEntryFrom(final PluginEntry entry)
	{
		MysticCryptEntryModelBean stored = MysticCryptEntryModelBean.builder().id(entry.getId())
			.build();
		takeOver(entry, stored);
		return stored;
	}

	/**
	 * Takes what a plugin changed onto the vault's entry. What the plugin left as it was, and what
	 * it was never handed, stays as it is, the checksum and the path of an attachment included
	 *
	 * @param changed
	 *            the plugin's entry
	 * @param stored
	 *            the vault's entry, changed in place
	 */
	static void takeOver(final PluginEntry changed, final MysticCryptEntryModelBean stored)
	{
		if (!Arrays.equals(orEmpty(stored.getTitle()), changed.getTitle()))
		{
			stored.setTitle(changed.getTitle());
		}
		if (!propertiesOf(stored).equals(changed.getProperties()))
		{
			takeOverProperties(changed.getProperties(), stored);
		}
		stored.setResources(attachmentsAfter(changed, attachmentsOf(stored)));
	}

	private static void takeOverProperties(final List<EntryProperty> changed,
		final MysticCryptEntryModelBean stored)
	{
		Set<String> protectedNames = VaultEntryProperties.protectedNamesOf(stored);
		propertiesOf(stored).forEach(property -> protectedNames.remove(property.name()));
		List<KeyValuePair<String, String>> properties = new ArrayList<>();
		for (EntryProperty property : changed)
		{
			properties.add(new KeyValuePair<>(property.name(), property.value()));
			if (property.isProtected())
			{
				protectedNames.add(property.name());
			}
		}
		stored.setProperties(properties);
		stored.setProtectedPropertyKeys(protectedNames);
	}

	private static List<FileContentInfo> attachmentsAfter(final PluginEntry changed,
		final List<FileContentInfo> stored)
	{
		List<FileContentInfo> attachments = new ArrayList<>(stored);
		for (String name : changed.getAttachmentNames())
		{
			byte[] content = changed.getAttachment(name).orElseThrow();
			int index = indexOf(name, attachments);
			if (index < 0)
			{
				attachments.add(attachment(name, content));
			}
			else if (!Arrays.equals(contentOf(attachments.get(index)), content))
			{
				attachments.set(index, attachment(name, content));
			}
		}
		return attachments;
	}

	private static int indexOf(final String name, final List<FileContentInfo> attachments)
	{
		for (int index = 0; index < attachments.size(); index++)
		{
			if (nameOf(attachments.get(index)).equals(name))
			{
				return index;
			}
		}
		return -1;
	}

	private static FileContentInfo attachment(final String name, final byte[] content)
	{
		return FileContentInfo.builder().name(name).content(content).build();
	}

	private static List<EntryProperty> propertiesOf(final MysticCryptEntryModelBean entry)
	{
		if (entry.getProperties() == null)
		{
			return List.of();
		}
		Set<String> protectedNames = VaultEntryProperties.protectedNamesOf(entry);
		return entry.getProperties().stream()
			.map(property -> new EntryProperty(Objects.requireNonNullElse(property.getKey(), ""),
				Objects.requireNonNullElse(property.getValue(), ""),
				protectedNames.contains(property.getKey())))
			.toList();
	}

	private static List<FileContentInfo> attachmentsOf(final MysticCryptEntryModelBean entry)
	{
		return Objects.requireNonNullElse(entry.getResources(), List.of());
	}

	private static String nameOf(final FileContentInfo attachment)
	{
		return Objects.requireNonNullElse(attachment.getName(), "");
	}

	private static byte[] contentOf(final FileContentInfo attachment)
	{
		return Objects.requireNonNullElseGet(attachment.getContent(), () -> new byte[0]);
	}

	private static char[] orEmpty(final char[] text)
	{
		return Objects.requireNonNullElseGet(text, () -> new char[0]);
	}
}
