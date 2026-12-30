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
import java.util.Objects;
import java.util.Optional;

/**
 * A custom property of an entry, as a plugin reads and writes it (#1092). An entry may hold several
 * of one name.
 *
 * @param name
 *            the property's name, never null
 * @param value
 *            its value, never null
 * @param isProtected
 *            whether the value is masked in the application and marked as protected in a KeePass
 *            export. The host keeps this per name: a name is protected when one of its properties
 *            is
 */
public record EntryProperty(String name, String value, boolean isProtected) {

	/**
	 * Checks that name and value are given
	 */
	public EntryProperty {
		Objects.requireNonNull(name, "name");
		Objects.requireNonNull(value, "value");
	}

	/**
	 * The property of the given name, the last one when there are several
	 */
	static Optional<EntryProperty> named(final String name, final List<EntryProperty> properties)
	{
		return properties.reversed().stream().filter(property -> property.name().equals(name))
			.findFirst();
	}

	/**
	 * Names the property without its value, which may be a secret
	 */
	@Override
	public String toString()
	{
		return "EntryProperty[name=" + name + ", isProtected=" + isProtected + "]";
	}
}
