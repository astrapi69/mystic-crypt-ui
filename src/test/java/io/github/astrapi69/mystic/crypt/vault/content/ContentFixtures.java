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

import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Documents for the tests of the vault content model: the canonical example of
 * docs/vault-content-9.0.md section 3 as a test resource, and small documents built from the model.
 */
final class ContentFixtures
{

	static final Instant TIME = Instant.parse("2026-01-01T00:00:00Z");

	private static final String EXAMPLE_RESOURCE = "/vault/content/canonical-example-9.0.json";

	private ContentFixtures()
	{
	}

	/** The id with the number n, in the form the format requires. */
	static String uuid(final int number)
	{
		return new UUID(0L, number).toString();
	}

	/** The canonical example of section 3 of the specification, without its line break. */
	static String exampleText()
	{
		try (InputStream stream = ContentFixtures.class.getResourceAsStream(EXAMPLE_RESOURCE))
		{
			if (stream == null)
			{
				throw new IllegalStateException("the resource " + EXAMPLE_RESOURCE + " is missing");
			}
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8).stripTrailing();
		}
		catch (IOException e)
		{
			throw new IllegalStateException("the resource " + EXAMPLE_RESOURCE + " is unreadable",
				e);
		}
	}

	/** Replaces the one occurrence of a text; the test fails when there are none or several. */
	static String replaceOnce(final String text, final String from, final String to)
	{
		int first = text.indexOf(from);
		if (first < 0 || text.indexOf(from, first + 1) >= 0)
		{
			fail("the anchor must occur exactly once in the example: " + from);
		}
		return text.substring(0, first) + to + text.substring(first + from.length());
	}

	static VaultGroup rootGroup()
	{
		return VaultGroup.builder().id(uuid(1)).name("root").lastModificationTime(TIME)
			.lastMoveTime(TIME).build();
	}

	/** A child of the root group; the id is uuid(number). */
	static VaultGroup childGroup(final int number)
	{
		return VaultGroup.builder().id(uuid(number)).parentId(uuid(1)).name("group " + number)
			.lastModificationTime(TIME).lastMoveTime(TIME).build();
	}

	static EntryContent content(final String title)
	{
		return EntryContent.builder().title(title == null ? null : title.toCharArray())
			.lastModificationTime(TIME).build();
	}

	/** An entry in the root group; the id is uuid(number). */
	static VaultEntry entry(final int number, final EntryContent content)
	{
		return VaultEntry.builder().id(uuid(number)).groupId(uuid(1)).lastMoveTime(TIME)
			.content(content).build();
	}

	/** One root group, nothing else. */
	static VaultDocument minimal()
	{
		return VaultDocument.builder().vaultId(uuid(100)).lastModificationTime(TIME)
			.groups(List.of(rootGroup())).build();
	}

	/** The minimal document with one entry in the root group. */
	static VaultDocument withEntry(final EntryContent content)
	{
		return minimal().toBuilder().entries(List.of(entry(10, content))).build();
	}

	/** An attachment of the index; the id is uuid(number), the sha256 a well formed one. */
	static AttachmentInfo attachment(final int number, final long length, final long offset)
	{
		return AttachmentInfo.builder().id(uuid(number)).name("file " + number).length(length)
			.offset(offset).sha256("0".repeat(64)).build();
	}

	/** The minimal document with one entry that names the given attachments, each once. */
	static VaultDocument withAttachments(final AttachmentInfo... attachments)
	{
		List<String> ids = java.util.Arrays.stream(attachments).map(AttachmentInfo::id).toList();
		EntryContent content = content("with files").toBuilder().attachmentIds(ids).build();
		return withEntry(content).toBuilder().attachments(List.of(attachments)).build();
	}
}
