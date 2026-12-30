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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * An entry of the vault as the plugin that keeps it sees it (#1092): its title, its custom
 * properties and its attachments. The host keeps more of an entry, its user name, password, notes,
 * expiry date, times and earlier versions among it; a plugin is not handed those, and handing the
 * entry back leaves them as they are.
 * <p>
 * It shares nothing with the vault: changing it changes nothing there until it is handed to
 * {@link VaultAccess#add} or {@link VaultAccess#change}
 */
public final class PluginEntry
{

	private final UUID id;

	private final List<EntryProperty> properties = new ArrayList<>();

	private final Map<String, byte[]> attachments = new LinkedHashMap<>();

	private char[] title = new char[0];

	/**
	 * A new entry with an identifier of its own, for {@link VaultAccess#add}
	 */
	public PluginEntry()
	{
		this(UUID.randomUUID());
	}

	/**
	 * An entry with the given identifier; the host makes one for each entry it hands out
	 *
	 * @param id
	 *            the entry's identifier
	 */
	public PluginEntry(final UUID id)
	{
		this.id = Objects.requireNonNull(id, "id");
	}

	/**
	 * The identifier, the same as long as the entry exists
	 *
	 * @return the identifier
	 */
	public UUID getId()
	{
		return id;
	}

	/**
	 * The title people read
	 *
	 * @return a copy of the title, empty when the entry has none
	 */
	public char[] getTitle()
	{
		return title.clone();
	}

	/**
	 * Gives the entry a title
	 *
	 * @param title
	 *            the title; the entry keeps a copy
	 */
	public void setTitle(final char[] title)
	{
		this.title = title.clone();
	}

	/**
	 * The custom properties in their order, several of one name included
	 *
	 * @return the properties as they are now, not to be changed
	 */
	public List<EntryProperty> getProperties()
	{
		return List.copyOf(properties);
	}

	/**
	 * Replaces every custom property
	 *
	 * @param properties
	 *            the properties, in the order they should be stored
	 */
	public void setProperties(final List<EntryProperty> properties)
	{
		List<EntryProperty> replacement = List.copyOf(properties);
		this.properties.clear();
		this.properties.addAll(replacement);
	}

	/**
	 * The custom property of the given name
	 *
	 * @param name
	 *            the name
	 * @return the property, the last one when there are several, or empty when there is none
	 */
	public Optional<EntryProperty> getProperty(final String name)
	{
		return EntryProperty.named(name, properties);
	}

	/**
	 * Sets one custom property after the others, in place of every property of its name; the others
	 * stay as they are
	 *
	 * @param property
	 *            the property
	 */
	public void setProperty(final EntryProperty property)
	{
		removeProperty(property.name());
		properties.add(property);
	}

	/**
	 * Removes every custom property of the given name
	 *
	 * @param name
	 *            the name
	 */
	public void removeProperty(final String name)
	{
		properties.removeIf(property -> property.name().equals(name));
	}

	/**
	 * The names of the attachments in their order, each once
	 *
	 * @return the names as they are now, not to be changed
	 */
	public List<String> getAttachmentNames()
	{
		return List.copyOf(attachments.keySet());
	}

	/**
	 * The content of an attachment
	 *
	 * @param name
	 *            the attachment's name
	 * @return a copy of its content, of the first one when the vault's entry has several of that
	 *         name, or empty when there is none
	 */
	public Optional<byte[]> getAttachment(final String name)
	{
		return Optional.ofNullable(attachments.get(name)).map(byte[]::clone);
	}

	/**
	 * Sets an attachment: replaces the content of the one with that name, or adds it after the
	 * others
	 *
	 * @param name
	 *            the attachment's name
	 * @param content
	 *            the content; the entry keeps a copy
	 */
	public void setAttachment(final String name, final byte[] content)
	{
		attachments.put(Objects.requireNonNull(name, "name"), content.clone());
	}

	/**
	 * Names the entry by its identifier only, since the rest may hold a secret
	 */
	@Override
	public String toString()
	{
		return "PluginEntry[id=" + id + "]";
	}
}
