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

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The one entry a user picked for a plugin's action (#1120, #1092): its title, its password and its
 * custom properties, and nothing else of it. It shares no array with the vault, and nothing leads
 * back there: an action reads the entry and cannot change it.
 */
public final class PickedEntry
{

	private final char[] title;

	private final char[] password;

	private final List<EntryProperty> properties;

	/**
	 * An entry for one call of an action; the host makes it at the user's click
	 *
	 * @param title
	 *            the title, copied
	 * @param password
	 *            the password, copied
	 * @param properties
	 *            the custom properties in their order
	 */
	public PickedEntry(final char[] title, final char[] password,
		final List<EntryProperty> properties)
	{
		this.title = title.clone();
		this.password = password.clone();
		this.properties = List.copyOf(properties);
	}

	/**
	 * The title people read
	 *
	 * @return this entry's own buffer, overwritten by {@link #wipe()}; empty when the entry has no
	 *         title
	 */
	public char[] getTitle()
	{
		return title;
	}

	/**
	 * The password
	 *
	 * @return this entry's own buffer, overwritten by {@link #wipe()}; empty when the entry has no
	 *         password
	 */
	public char[] getPassword()
	{
		return password;
	}

	/**
	 * The custom properties in their order, several of one name included
	 *
	 * @return the properties, not to be changed
	 */
	public List<EntryProperty> getProperties()
	{
		return properties;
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
	 * Overwrites the title and the password. The action calls it once it no longer needs them, also
	 * when it fails; the values of the custom properties are text and cannot be overwritten
	 */
	public void wipe()
	{
		Arrays.fill(title, '\0');
		Arrays.fill(password, '\0');
	}

	/**
	 * Names nothing of the entry, since all of it may be a secret
	 */
	@Override
	public String toString()
	{
		return "PickedEntry[]";
	}
}
