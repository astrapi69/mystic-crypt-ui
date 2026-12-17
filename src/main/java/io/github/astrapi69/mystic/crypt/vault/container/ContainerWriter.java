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
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.MappedDocument;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentWriter;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;

/**
 * Writes the 9.0 container (docs/vault-container-9.0.md), major 9 and minor 0, around the canonical
 * JSON of {@link VaultContentWriter}.
 *
 * <p>
 * A document whose index does not agree with the blobs is refused instead of written: a blob
 * missing or without an index element, an offset that is not the running sum of 8 plus each length,
 * a length that is not the blob's, a SHA-256 that is not the bytes'. The content layer's own proof
 * (the reader accepts the document, within the limits) runs first. The canonical JSON array is
 * overwritten as soon as it is copied into the container; the container holds the secrets, and the
 * caller overwrites it once it is written to the envelope. The caller's blob map is read once per
 * attachment, so the check and the copy see the same arrays.
 *
 * <p>
 * Contract for the save path: the writer always writes minor 0 and cannot tell where a document
 * came from. A vault that was read read-only ({@link ReadContainer#readOnly()}, a container of a
 * newer minor) must never be handed to it; the save path refuses it, as the decision record,
 * section 5, says ("refuses every write"). Nothing here enforces that, since no save path is wired
 * to this class yet.
 */
public final class ContainerWriter
{

	private ContainerWriter()
	{
	}

	/**
	 * Writes the result of the mapper.
	 *
	 * @param mapped
	 *            the document and its blobs
	 * @param limits
	 *            the ceilings the reader proof uses
	 * @return the container bytes
	 * @throws ContainerFormatException
	 *             if the index does not agree with the blobs
	 */
	public static byte[] write(final MappedDocument mapped, final VaultContentLimits limits)
	{
		return write(mapped.document(), mapped.blobs(), limits);
	}

	/**
	 * Writes a document and its blobs.
	 *
	 * @param document
	 *            the model
	 * @param blobs
	 *            the bytes of each attachment by attachment id
	 * @param limits
	 *            the ceilings the reader proof uses
	 * @return the container bytes
	 * @throws ContainerFormatException
	 *             if the index does not agree with the blobs
	 * @throws io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException
	 *             if the document is refused by the content layer
	 * @throws IllegalArgumentException
	 *             if the container would not fit into a Java array
	 */
	public static byte[] write(final VaultDocument document, final Map<String, byte[]> blobs,
		final VaultContentLimits limits)
	{
		return write(document, blobs, limits, json -> {
		});
	}

	/**
	 * Writes like {@link #write(VaultDocument, Map, VaultContentLimits)} and tells the hook of the
	 * canonical JSON array, so that a test can prove that it is overwritten.
	 */
	static byte[] write(final VaultDocument document, final Map<String, byte[]> blobs,
		final VaultContentLimits limits, final Consumer<byte[]> jsonHook)
	{
		List<byte[]> given = takeBlobs(document.attachments(), blobs);
		checkBlobs(document.attachments(), given, blobs.size());
		byte[] json = VaultContentWriter.toCanonicalUtf8(document, limits);
		jsonHook.accept(json);
		try
		{
			return assemble(json, document.attachments(), given);
		}
		finally
		{
			Arrays.fill(json, (byte)0);
		}
	}

	/**
	 * Reads the caller's map once per attachment, so that the check and the copy see the same
	 * arrays whatever the map does between two reads; null stands for a blob that was not given.
	 */
	private static List<byte[]> takeBlobs(final List<AttachmentInfo> index,
		final Map<String, byte[]> blobs)
	{
		List<byte[]> given = new ArrayList<>(index.size());
		for (AttachmentInfo attachment : index)
		{
			given.add(blobs.get(attachment.id()));
		}
		return given;
	}

	private static void checkBlobs(final List<AttachmentInfo> index, final List<byte[]> given,
		final int blobCount)
	{
		long expectedOffset = 0;
		MessageDigest digest = ContainerLayout.sha256();
		for (int position = 0; position < index.size(); position++)
		{
			AttachmentInfo attachment = index.get(position);
			String path = "$.attachments[" + position + "]";
			byte[] blob = given.get(position);
			if (blob == null)
			{
				throw new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH,
					path + " names a blob that was not given");
			}
			if (attachment.offset() != expectedOffset || attachment.length() != blob.length)
			{
				throw new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH,
					path + " names offset " + attachment.offset() + " length " + attachment.length()
						+ " and the blob needs offset " + expectedOffset + " length "
						+ blob.length);
			}
			if (!ContainerLayout.digestMatches(digest, blob, 0, blob.length, attachment.sha256()))
			{
				throw new ContainerFormatException(ContainerVerdict.CHECKSUM_MISMATCH,
					"the SHA-256 of the blob of " + path + " is not the one the index names");
			}
			expectedOffset += ContainerLayout.LENGTH_PREFIX + (long)blob.length;
		}
		if (blobCount != index.size())
		{
			throw new ContainerFormatException(ContainerVerdict.INDEX_MISMATCH,
				blobCount + " blobs were given and the index names " + index.size());
		}
	}

	private static byte[] assemble(final byte[] json, final List<AttachmentInfo> index,
		final List<byte[]> given)
	{
		long areaLength = 0;
		for (AttachmentInfo attachment : index)
		{
			areaLength += ContainerLayout.LENGTH_PREFIX + attachment.length();
		}
		long total = ContainerLayout.HEADER_LENGTH + (long)json.length + areaLength;
		if (total > Integer.MAX_VALUE - 8)
		{
			throw new IllegalArgumentException(
				"the container would hold " + total + " bytes, which a Java array cannot");
		}
		ByteBuffer out = ByteBuffer.allocate((int)total);
		try
		{
			out.put(ContainerLayout.MAGIC).putShort((short)ContainerLayout.MAJOR)
				.putShort((short)ContainerLayout.MINOR).putLong(json.length).put(json);
			for (byte[] blob : given)
			{
				out.putLong(blob.length).put(blob);
			}
			return out.array();
		}
		catch (RuntimeException | Error e)
		{
			Arrays.fill(out.array(), (byte)0);
			throw e;
		}
	}
}
