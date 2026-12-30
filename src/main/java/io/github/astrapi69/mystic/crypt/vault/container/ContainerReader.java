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
import java.util.Arrays;
import java.util.Collections;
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

	/**
	 * Whether the content of an envelope is a container, which its first six bytes say. The content
	 * of a database saved before 9.0 is an xml document, or an object stream that holds one or a
	 * password layer as text, and neither starts with them.
	 *
	 * @param content
	 *            what the envelope held
	 * @return true if it starts with the magic of the container
	 */
	public static boolean isContainer(final byte[] content)
	{
		return content.length >= ContainerLayout.MAGIC.length
			&& Arrays.equals(ContainerLayout.MAGIC, 0, ContainerLayout.MAGIC.length, content, 0,
				ContainerLayout.MAGIC.length);
	}

	/**
	 * The version the header of a container names, as in {@code 9.0}. Nothing else of the container
	 * is looked at, so it also names the version of a container that {@link #read} refuses.
	 *
	 * @param container
	 *            the bytes of the container, with its whole header
	 * @return the major and the minor version with a dot between them
	 */
	public static String versionOf(final byte[] container)
	{
		ByteBuffer header = ByteBuffer.wrap(container);
		return majorOf(header) + "." + minorOf(header);
	}

	private static int majorOf(final ByteBuffer header)
	{
		return Short.toUnsignedInt(header.getShort(ContainerLayout.MAJOR_OFFSET));
	}

	private static int minorOf(final ByteBuffer header)
	{
		return Short.toUnsignedInt(header.getShort(ContainerLayout.MINOR_OFFSET));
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
		int minor = minorOf(header);
		int jsonLength = checkJsonLength(header.getLong(10), container.length, limits);
		checkJsonBytes(container, jsonLength, hooks);
		int areaStart = ContainerLayout.HEADER_LENGTH + jsonLength;
		long areaCount = checkArea(container, areaStart);
		boolean readOnly = minor > ContainerLayout.MINOR;
		VaultDocument document = readDocument(container, jsonLength, readOnly, limits, hooks);
		try
		{
			hooks.document(document);
			checkIndex(container, areaStart, document.attachments(), areaCount);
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
		if (!isContainer(container))
		{
			throw new ContainerFormatException(ContainerVerdict.WRONG_MAGIC,
				"the first 6 bytes are not the container magic MCVLT1");
		}
		ByteBuffer header = ByteBuffer.wrap(container, 0, ContainerLayout.HEADER_LENGTH);
		int major = majorOf(header);
		if (major > ContainerLayout.MAJOR)
		{
			throw new ContainerFormatException(ContainerVerdict.NEWER_MAJOR,
				"the container is version " + versionOf(container)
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

	/**
	 * Proves that the area is well formed and ends exactly at the end of the container, over its
	 * length prefixes alone: no attachment byte is read and nothing is allocated that grows with
	 * the area, since a hostile area of zero-length attachments would otherwise cost an object per
	 * eight bytes before any count limit applies.
	 *
	 * @return the number of attachments the area holds
	 */
	private static long checkArea(final byte[] container, final int areaStart)
	{
		long count = 0;
		long remaining = container.length - areaStart;
		long offset = 0;
		ByteBuffer bytes = ByteBuffer.wrap(container);
		while (offset < remaining)
		{
			long length = prefixAt(bytes, areaStart, offset, remaining);
			offset += ContainerLayout.LENGTH_PREFIX + length;
			count++;
		}
		return count;
	}

	/** Reads the length prefix at the offset and refuses one that is cut or names too much. */
	private static long prefixAt(final ByteBuffer bytes, final int areaStart, final long offset,
		final long remaining)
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
		return length;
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

	/**
	 * Walks the proven area a second time, position by position, against the index: an area that
	 * ends before the index does, or goes on after it, is a mismatch.
	 */
	private static void checkIndex(final byte[] container, final int areaStart,
		final List<AttachmentInfo> index, final long areaCount)
	{
		long remaining = container.length - areaStart;
		long offset = 0;
		ByteBuffer bytes = ByteBuffer.wrap(container);
		for (int position = 0; position < index.size(); position++)
		{
			if (offset >= remaining)
			{
				throw countMismatch(index.size(), areaCount);
			}
			AttachmentInfo named = index.get(position);
			long length = bytes.getLong((int)(areaStart + offset));
			if (named.offset() != offset || named.length() != length)
			{
				throw new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH,
					"$.attachments[" + position + "] names offset " + named.offset() + " length "
						+ named.length() + " and the blob area holds offset " + offset + " length "
						+ length);
			}
			offset += ContainerLayout.LENGTH_PREFIX + length;
		}
		if (offset < remaining)
		{
			throw countMismatch(index.size(), areaCount);
		}
	}

	private static ContainerFormatException countMismatch(final int named, final long held)
	{
		return new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH,
			"the index names " + named + " attachments and the blob area holds " + held);
	}

	private static void checkDigests(final byte[] container, final int areaStart,
		final List<AttachmentInfo> index)
	{
		MessageDigest digest = ContainerLayout.sha256();
		for (int position = 0; position < index.size(); position++)
		{
			AttachmentInfo attachment = index.get(position);
			if (!ContainerLayout.digestMatches(digest, container,
				(int)(areaStart + attachment.offset() + ContainerLayout.LENGTH_PREFIX),
				(int)attachment.length(), attachment.sha256()))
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
