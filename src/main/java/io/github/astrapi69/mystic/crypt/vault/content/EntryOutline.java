/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.vault.content;

import java.time.Instant;
import java.util.List;

/**
 * An entry, or an earlier version of one, without what the user keeps in it: its modification time,
 * the names and flags of its custom fields, the ids of its attachments, its {@code extensions} and
 * unknown members. That is what {@link VaultSidecar} needs to find them again.
 */
final class EntryOutline
{

	private EntryOutline()
	{
	}

	/** The document with the outline of every entry in place of the entry's contents. */
	static VaultDocument of(final VaultDocument document)
	{
		return document.toBuilder().entries(document.entries().stream()
			.map(entry -> entry.toBuilder().content(of(entry.content()))
				.history(entry.history().stream().map(EntryOutline::of).toList()).build())
			.toList()).build();
	}

	/** The outline of a content nothing is known about but its time. */
	static EntryContent at(final Instant modificationTime)
	{
		return EntryContent.builder().lastModificationTime(modificationTime).build();
	}

	/**
	 * The outline of the same content, or of what an edit at the given time made of it. An edit may
	 * remove one of two fields of one name, and which one is left cannot be seen here; so none of
	 * them is known as unprotected any more.
	 */
	static EntryContent dated(final EntryContent outline, final Instant modificationTime)
	{
		if (outline.lastModificationTime().equals(modificationTime))
		{
			return outline;
		}
		return outline
			.toBuilder().lastModificationTime(modificationTime).customFields(outline.customFields()
				.stream().map(field -> field.toBuilder().protectedValue(true).build()).toList())
			.build();
	}

	private static EntryContent of(final EntryContent content)
	{
		List<CustomField> fields = content.customFields().stream()
			.map(field -> field.toBuilder().value("").build()).toList();
		return at(content.lastModificationTime()).toBuilder().customFields(fields)
			.attachmentIds(content.attachmentIds()).extensions(content.extensions())
			.additionalMembers(content.additionalMembers()).build();
	}
}
