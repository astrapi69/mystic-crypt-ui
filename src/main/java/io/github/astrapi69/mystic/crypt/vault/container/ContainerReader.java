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

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.ContentMinorVersion;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentReader;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * Reads the 9.0 container (docs/vault-container-9.0.md) around the JSON content.
 *
 * <p>
 * The order of the checks is the table's, "the first that applies is the verdict": the header, the
 * JSON length, the byte limit of the JSON (before anything of it is decoded,
 * docs/vault-content-9.0.md 2.7), the byte order mark, UTF-8 validity, the walk of the blob area
 * over its length prefixes alone, then the content layer, which refuses the limits of the index
 * before a single blob byte is read, then the index against the area, then the SHA-256 of every
 * blob, and only then are the blobs copied. A newer minor is read with
 * {@link ContentMinorVersion#NEWER} and reported read-only.
 *
 * <p>
 * Secrets: the JSON bytes are judged by {@link Utf8Validator}, which never keeps characters, and
 * decoded by the content layer straight into {@code char[]}. The reader's own copy of the JSON
 * bytes is overwritten on every path; a document that was read and then refused (the index, a
 * checksum) is overwritten too, and so are blob copies when the copying fails half way. The array
 * handed in stays the caller's, who overwrites it once it is read.
 */
public final class ContainerReader
{

	private ContainerReader()
	{
	}

	/** Lets a test see the buffers the reader makes, to prove that they are overwritten. */
	interface Hooks
	{
		/** The reader's copy of the JSON bytes. */
		default void json(final byte[] copy)
		{
		}

		/** The scratch array of the UTF-8 validation. */
		default void scratch(final char[] scratch)
		{
		}

		/** The document the content layer read, before the index and the digests are checked. */
		default void document(final VaultDocument document)
		{
		}

		/** A copy of one blob, told right after it was made. */
		default void blob(final byte[] copy)
		{
		}
	}

	private static final Hooks NO_HOOKS = new Hooks()
	{
	};

	/** One attachment as the area holds it: where its length prefix is and what it says. */
	private record Slot(long offset, long length) {
	}

	/**
	 * Reads a container.
	 *
	 * @param container
	 *            the bytes of the container
	 * @param limits
	 *            the ceilings
	 * @return the document, the blobs and whether it is read-only
	 * @throws ContainerFormatException
	 *             if the container is refused
	 */
	public static ReadContainer read(final byte[] container, final VaultContentLimits limits)
	{
		return read(container, limits, NO_HOOKS);
	}

	static ReadContainer read(final byte[] container, final VaultContentLimits limits,
		final Hooks hooks)
	{
		ByteBuffer header = readHeader(container);
		int minor = Short.toUnsignedInt(header.getShort(8));
		int jsonLength = checkJsonLength(header.getLong(10), container.length, limits);
		checkJsonBytes(container, jsonLength, hooks);
		int areaStart = ContainerLayout.HEADER_LENGTH + jsonLength;
		List<Slot> slots = walkArea(container, areaStart);
		boolean readOnly = minor > ContainerLayout.MINOR;
		VaultDocument document = readDocument(container, jsonLength, readOnly, limits, hooks);
		try
		{
			hooks.document(document);
			checkIndex(document.attachments(), slots);
			checkDigests(container, areaStart, document.attachments());
			Map<String, byte[]> blobs = copyBlobs(container, areaStart, document.attachments(),
				hooks);
			return new ReadContainer(document, Collections.unmodifiableMap(blobs), readOnly);
		}
		catch (RuntimeException | Error e)
		{
			document.wipe();
			throw e;
		}
	}

	private static ByteBuffer readHeader(final byte[] container)
	{
		if (container.length < ContainerLayout.HEADER_LENGTH)
		{
			throw new ContainerFormatException(ContainerVerdict.TRUNCATED_HEADER,
				"the container holds " + container.length + " bytes and its header needs "
					+ ContainerLayout.HEADER_LENGTH);
		}
		if (!Arrays.equals(ContainerLayout.MAGIC, 0, ContainerLayout.MAGIC.length, container, 0,
			ContainerLayout.MAGIC.length))
		{
			throw new ContainerFormatException(ContainerVerdict.WRONG_MAGIC,
				"the first 6 bytes are not the container magic MCVLT1");
		}
		ByteBuffer header = ByteBuffer.wrap(container, 0, ContainerLayout.HEADER_LENGTH);
		int major = Short.toUnsignedInt(header.getShort(6));
		int minor = Short.toUnsignedInt(header.getShort(8));
		if (major > ContainerLayout.MAJOR)
		{
			throw new ContainerFormatException(ContainerVerdict.NEWER_MAJOR,
				"the container is version " + major + "." + minor
					+ " and needs a reader for version " + major + " or newer; this reader reads "
					+ ContainerLayout.MAJOR + "." + ContainerLayout.MINOR);
		}
		if (major < ContainerLayout.MAJOR)
		{
			throw new ContainerFormatException(ContainerVerdict.UNKNOWN_MAJOR,
				"the container's major version is " + major + ", and no container below "
					+ ContainerLayout.MAJOR + " exists");
		}
		return header;
	}

	private static int checkJsonLength(final long jsonLength, final int containerLength,
		final VaultContentLimits limits)
	{
		long available = containerLength - ContainerLayout.HEADER_LENGTH;
		if (jsonLength < 0 || jsonLength > available)
		{
			throw new ContainerFormatException(ContainerVerdict.JSON_PAST_THE_END,
				"the JSON length is " + Long.toUnsignedString(jsonLength) + " bytes and only "
					+ available + " follow the header");
		}
		try
		{
			VaultContentLimits.checkCount(jsonLength, limits.maxDocumentBytes(), "maxDocumentBytes",
				"the JSON document");
		}
		catch (JsonFormatException e)
		{
			throw new ContainerFormatException(ContainerVerdict.CONTENT_REFUSED, e.getMessage(), e);
		}
		return (int)jsonLength;
	}

	private static void checkJsonBytes(final byte[] container, final int jsonLength,
		final Hooks hooks)
	{
		int start = ContainerLayout.HEADER_LENGTH;
		if (jsonLength >= 3 && (container[start] & 0xff) == 0xef
			&& (container[start + 1] & 0xff) == 0xbb && (container[start + 2] & 0xff) == 0xbf)
		{
			throw new ContainerFormatException(ContainerVerdict.JSON_WITH_BOM,
				"the JSON starts with a byte order mark, which the format does not allow");
		}
		if (!Utf8Validator.isValid(container, start, jsonLength, hooks::scratch))
		{
			throw new ContainerFormatException(ContainerVerdict.JSON_NOT_UTF8,
				"the JSON is not valid UTF-8");
		}
	}

	/** Walks the area over its length prefixes alone; no attachment byte is read. */
	private static List<Slot> walkArea(final byte[] container, final int areaStart)
	{
		List<Slot> slots = new ArrayList<>();
		long remaining = container.length - areaStart;
		long offset = 0;
		ByteBuffer bytes = ByteBuffer.wrap(container);
		while (offset < remaining)
		{
			if (remaining - offset < ContainerLayout.LENGTH_PREFIX)
			{
				throw new ContainerFormatException(ContainerVerdict.TRUNCATED_ATTACHMENT,
					"the length prefix of the attachment at offset " + offset
						+ " of the blob area runs past the end of the container");
			}
			long length = bytes.getLong((int)(areaStart + offset));
			if (length < 0 || length > remaining - offset - ContainerLayout.LENGTH_PREFIX)
			{
				throw new ContainerFormatException(ContainerVerdict.TRUNCATED_ATTACHMENT,
					"the attachment at offset " + offset + " of the blob area names "
						+ Long.toUnsignedString(length) + " bytes and fewer follow");
			}
			slots.add(new Slot(offset, length));
			offset += ContainerLayout.LENGTH_PREFIX + length;
		}
		return slots;
	}

	private static VaultDocument readDocument(final byte[] container, final int jsonLength,
		final boolean readOnly, final VaultContentLimits limits, final Hooks hooks)
	{
		byte[] json = Arrays.copyOfRange(container, ContainerLayout.HEADER_LENGTH,
			ContainerLayout.HEADER_LENGTH + jsonLength);
		hooks.json(json);
		try
		{
			return VaultContentReader.readUtf8(json, limits,
				readOnly ? ContentMinorVersion.NEWER : ContentMinorVersion.SAME_OR_OLDER);
		}
		catch (JsonFormatException e)
		{
			throw new ContainerFormatException(ContainerVerdict.CONTENT_REFUSED, e.getMessage(), e);
		}
		finally
		{
			Arrays.fill(json, (byte)0);
		}
	}

	private static void checkIndex(final List<AttachmentInfo> index, final List<Slot> slots)
	{
		if (index.size() != slots.size())
		{
			throw new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH, "the index names "
				+ index.size() + " attachments and the blob area holds " + slots.size());
		}
		for (int position = 0; position < slots.size(); position++)
		{
			AttachmentInfo named = index.get(position);
			Slot held = slots.get(position);
			if (named.offset() != held.offset() || named.length() != held.length())
			{
				throw new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH,
					"$.attachments[" + position + "] names offset " + named.offset() + " length "
						+ named.length() + " and the blob area holds offset " + held.offset()
						+ " length " + held.length());
			}
		}
	}

	private static void checkDigests(final byte[] container, final int areaStart,
		final List<AttachmentInfo> index)
	{
		MessageDigest digest = ContainerLayout.sha256();
		HexFormat hex = HexFormat.of();
		for (int position = 0; position < index.size(); position++)
		{
			AttachmentInfo attachment = index.get(position);
			digest.update(container,
				(int)(areaStart + attachment.offset() + ContainerLayout.LENGTH_PREFIX),
				(int)attachment.length());
			if (!MessageDigest.isEqual(digest.digest(), hex.parseHex(attachment.sha256())))
			{
				throw new ContainerFormatException(ContainerVerdict.CHECKSUM_MISMATCH,
					"the SHA-256 of the bytes of $.attachments[" + position
						+ "] is not the one the index names");
			}
		}
	}

	private static Map<String, byte[]> copyBlobs(final byte[] container, final int areaStart,
		final List<AttachmentInfo> index, final Hooks hooks)
	{
		Map<String, byte[]> blobs = new LinkedHashMap<>();
		try
		{
			for (AttachmentInfo attachment : index)
			{
				int from = (int)(areaStart + attachment.offset() + ContainerLayout.LENGTH_PREFIX);
				byte[] copy = Arrays.copyOfRange(container, from, from + (int)attachment.length());
				blobs.put(attachment.id(), copy);
				hooks.blob(copy);
			}
			return blobs;
		}
		catch (RuntimeException | Error e)
		{
			for (byte[] copy : blobs.values())
			{
				Arrays.fill(copy, (byte)0);
			}
			throw e;
		}
	}
}
