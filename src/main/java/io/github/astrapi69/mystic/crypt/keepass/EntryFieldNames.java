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
package io.github.astrapi69.mystic.crypt.keepass;

import java.util.Collection;
import java.util.Optional;

import org.linguafranca.pwdb.Entry;

import io.github.astrapi69.mystic.crypt.Messages;

/**
 * Which names a custom field of an entry may carry so that a KeePass export keeps every field.
 * <p>
 * The export writes the five standard properties first and then every custom property by name, and
 * KeePassJava2 keeps one value per name ({@code EntryClasses.getStringProperty} and
 * {@code getBinaryProp} compare with {@code String.equals}, so the comparison is exact and case
 * matters). A custom property named like a standard property therefore replaced the standard one,
 * and of two fields of one name only one survived the export. The "Properties" tab refuses such a
 * name when it is typed (astrapi69/mystic-crypt-ui#865); the export refuses an entry that holds one
 * already.
 */
public final class EntryFieldNames
{

	private EntryFieldNames()
	{
	}

	/** What is wrong with a name */
	public enum Problem
	{
		/** The name is empty or only blanks */
		EMPTY("entry.field.name.empty", "A property needs a name."),
		/** The name is one of the five KeePass standard names */
		STANDARD("entry.field.name.standard",
			"\"{0}\" is a standard name of an entry and would overwrite that field in a KeePass export. Choose another name."),
		/** The entry has a field of this name already */
		DUPLICATE("entry.field.name.duplicate",
			"The entry has a field named \"{0}\" already. Choose another name.");

		private final String messageKey;
		private final String defaultMessage;

		Problem(final String messageKey, final String defaultMessage)
		{
			this.messageKey = messageKey;
			this.defaultMessage = defaultMessage;
		}

		/**
		 * The words that tell a person what is wrong with the name
		 *
		 * @param name
		 *            the name, put where the text has its place holder
		 * @return the message
		 */
		public String messageFor(final String name)
		{
			return Messages.getString(messageKey, defaultMessage).replace("{0}",
				name == null ? "" : name);
		}
	}

	/**
	 * Tells what is wrong with a name for a custom property
	 *
	 * @param name
	 *            the name
	 * @param namesInUse
	 *            the names the entry's other custom properties carry
	 * @return the problem, empty when the name is fine
	 */
	public static Optional<Problem> problemOf(final String name,
		final Collection<String> namesInUse)
	{
		if (name == null || name.isBlank())
		{
			return Optional.of(Problem.EMPTY);
		}
		if (Entry.STANDARD_PROPERTY_NAMES.contains(name))
		{
			return Optional.of(Problem.STANDARD);
		}
		if (namesInUse != null && namesInUse.contains(name))
		{
			return Optional.of(Problem.DUPLICATE);
		}
		return Optional.empty();
	}
}
