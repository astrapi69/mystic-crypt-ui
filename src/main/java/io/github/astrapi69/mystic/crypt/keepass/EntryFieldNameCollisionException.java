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

import java.util.Optional;

import io.github.astrapi69.mystic.crypt.Messages;

/**
 * An entry that cannot be written to a KeePass file because one of its custom properties or
 * attachments would overwrite another field of it: the library keeps one value per name, so the
 * export refuses the entry instead of losing a value silently (astrapi69/mystic-crypt-ui#865).
 * <p>
 * The text of the exception holds no value of the entry. What the person is told is built from the
 * bundle by {@link #refusalText()} and names the entry by its title and path and the field by its
 * name, which is a label the person typed and not a secret.
 */
public final class EntryFieldNameCollisionException extends IllegalArgumentException
{

	private static final long serialVersionUID = 1L;

	/** Which kind of field has the name */
	public enum Kind
	{
		/** A custom property */
		PROPERTY,
		/** An attachment */
		ATTACHMENT
	}

	private final String entryTitle;
	private final String entryPath;
	private final String fieldName;
	private final Kind kind;
	private final EntryFieldNames.Problem problem;

	/**
	 * Creates the refusal
	 *
	 * @param entryTitle
	 *            the title of the entry, may be empty
	 * @param entryPath
	 *            the path of the entry in the tree, may be null
	 * @param fieldName
	 *            the name of the field
	 * @param kind
	 *            what kind of field has the name
	 * @param problem
	 *            what is wrong with the name
	 */
	public EntryFieldNameCollisionException(final String entryTitle, final String entryPath,
		final String fieldName, final Kind kind, final EntryFieldNames.Problem problem)
	{
		super("a " + kind + " name would overwrite another field of the entry: " + problem);
		this.entryTitle = entryTitle == null ? "" : entryTitle;
		this.entryPath = entryPath;
		this.fieldName = fieldName == null ? "" : fieldName;
		this.kind = kind;
		this.problem = problem;
	}

	/**
	 * The title of the entry
	 *
	 * @return the title, empty when the entry has none
	 */
	public String getEntryTitle()
	{
		return entryTitle;
	}

	/**
	 * The path of the entry in the tree
	 *
	 * @return the path, empty when the entry has none
	 */
	public Optional<String> getEntryPath()
	{
		return Optional.ofNullable(entryPath).filter(path -> !path.isBlank());
	}

	/**
	 * The name of the field that would overwrite another
	 *
	 * @return the name
	 */
	public String getFieldName()
	{
		return fieldName;
	}

	/**
	 * What kind of field has the name
	 *
	 * @return the kind
	 */
	public Kind getKind()
	{
		return kind;
	}

	/**
	 * What is wrong with the name
	 *
	 * @return the problem
	 */
	public EntryFieldNames.Problem getProblem()
	{
		return problem;
	}

	/**
	 * What the export tells the person: which entry, which field and why it was refused
	 *
	 * @return the text, from the bundle
	 */
	public String refusalText()
	{
		String entry = "\"" + entryTitle + "\""
			+ getEntryPath()
				.map(path -> " (" + Messages.getString("keepass.export.failed.entry.path", "path")
					+ ": " + path + ")")
				.orElse("");
		String reason = kind == Kind.ATTACHMENT
			? Messages
				.getString("entry.attachment.name.duplicate",
					"The entry has an attachment named \"{0}\" more than once.")
				.replace("{0}", fieldName)
			: problem.messageFor(fieldName);
		return Messages.getString("keepass.export.failed.field.collision",
			"Could not export the entry {0}, because a field of it would overwrite another one in the KeePass file. The file was not written.")
			.replace("{0}", entry) + " " + reason;
	}
}
