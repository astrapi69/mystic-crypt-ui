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
package io.github.astrapi69.mystic.crypt.vault.container;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.EntryContent;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentWriter;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;
import io.github.astrapi69.mystic.crypt.vault.content.VaultEntry;
import io.github.astrapi69.mystic.crypt.vault.content.VaultGroup;

/**
 * Documents and container bytes for the container tests. The index of {@link #built(byte[]...)} is
 * the one the mapper makes: offsets are the running sum of 8 plus each length, the SHA-256 is that
 * of the bytes.
 */
final class ContainerFixtures
{

	static final VaultContentLimits LIMITS = VaultContentLimits.STARTING_VALUES;

	static final Instant TIME = Instant.parse("2026-01-01T00:00:00Z");

	private ContainerFixtures()
	{
	}

	/** A document and the blobs its index names. */
	record Built(VaultDocument document, Map<String, byte[]> blobs) {
	}

	static String uuid(final int number)
	{
		return new UUID(0L, number).toString();
	}

	static String sha256Hex(final byte[] bytes)
	{
		try
		{
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException(e);
		}
	}

	/** One root group, one entry that names every attachment once, an index that fits the blobs. */
	static Built built(final byte[]... blobs)
	{
		List<AttachmentInfo> index = new ArrayList<>();
		Map<String, byte[]> given = new LinkedHashMap<>();
		long offset = 0;
		for (int position = 0; position < blobs.length; position++)
		{
			String id = uuid(200 + position);
			index.add(AttachmentInfo.builder().id(id).name("file-" + position + ".bin")
				.length(blobs[position].length).offset(offset).sha256(sha256Hex(blobs[position]))
				.build());
			given.put(id, blobs[position].clone());
			offset += 8 + (long)blobs[position].length;
		}
		return new Built(documentWith(index), given);
	}

	/** The document with the given index, whose every element the one entry names. */
	static VaultDocument documentWith(final List<AttachmentInfo> index)
	{
		EntryContent content = EntryContent.builder().title("an entry".toCharArray())
			.password(TestPasswords.throwawayChars()).lastModificationTime(TIME)
			.attachmentIds(index.stream().map(AttachmentInfo::id).toList()).build();
		VaultGroup root = VaultGroup.builder().id(uuid(1)).name("root").lastModificationTime(TIME)
			.lastMoveTime(TIME).build();
		VaultEntry entry = VaultEntry.builder().id(uuid(10)).groupId(uuid(1)).lastMoveTime(TIME)
			.content(content).build();
		return VaultDocument.builder().vaultId(uuid(100)).lastModificationTime(TIME)
			.groups(List.of(root)).entries(List.of(entry)).attachments(index).build();
	}

	/** The container of the document: the writer's own output. */
	static byte[] containerOf(final Built built)
	{
		return ContainerWriter.write(built.document(), built.blobs(), LIMITS);
	}

	/** The canonical JSON of the document, written by the content layer. */
	static byte[] jsonOf(final VaultDocument document)
	{
		return VaultContentWriter.toCanonicalUtf8(document, LIMITS);
	}

	/** The blob area of the given blobs: each with its 8-byte length prefix. */
	static byte[] areaOf(final byte[]... blobs)
	{
		ByteArrayOutputStream area = new ByteArrayOutputStream();
		for (byte[] blob : blobs)
		{
			area.writeBytes(ByteBuffer.allocate(8).putLong(blob.length).array());
			area.writeBytes(blob);
		}
		return area.toByteArray();
	}

	/** A container by the byte table, every field given, so that a test can break any one. */
	static byte[] container(final String magic, final int major, final int minor,
		final long jsonLength, final byte[] json, final byte[] area)
	{
		return ByteBuffer.allocate(18 + json.length + area.length)
			.put(magic.getBytes(StandardCharsets.US_ASCII)).putShort((short)major)
			.putShort((short)minor).putLong(jsonLength).put(json).put(area).array();
	}

	/** A container of the given version and JSON length over the JSON and the blobs. */
	static byte[] container(final int major, final int minor, final long jsonLength,
		final byte[] json, final byte[]... blobs)
	{
		return container("MCVLT1", major, minor, jsonLength, json, areaOf(blobs));
	}

	/** A well formed container of the JSON and the blobs. */
	static byte[] container(final byte[] json, final byte[]... blobs)
	{
		return container(9, 0, json.length, json, blobs);
	}
}
