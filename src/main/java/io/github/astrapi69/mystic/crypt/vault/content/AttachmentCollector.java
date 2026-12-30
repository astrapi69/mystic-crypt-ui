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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import io.github.astrapi69.file.create.model.FileContentInfo;

/**
 * Collects the attachments of a run: each {@link FileContentInfo} becomes one index element with a
 * new UUID and its own blob, never shared (decision 7). The SHA-256 is computed from the bytes,
 * never copied from {@code checksum}, which is an MD5 for a file attached in the application
 * (docs/vault-content-9.0.md, 4.4a). The offsets follow the container's layout: the first blob at
 * 0, every next at the one before plus 8 bytes of length prefix plus its length, in the order of
 * the index.
 */
final class AttachmentCollector
{

	private static final int LENGTH_PREFIX_BYTES = 8;

	private final Supplier<String> idSource;

	private final List<AttachmentInfo> attachments = new ArrayList<>();

	private final Map<String, byte[]> blobs = new LinkedHashMap<>();

	private final List<char[]> characters = new ArrayList<>();

	private long nextOffset;

	AttachmentCollector(final Supplier<String> idSource)
	{
		this.idSource = idSource;
	}

	/**
	 * Adds one attachment.
	 *
	 * @param file
	 *            the file content of the entry or version
	 * @return the id the entry or version names it by
	 */
	String add(final FileContentInfo file)
	{
		String id = idSource.get();
		byte[] bytes = file.getContent() == null ? new byte[0] : file.getContent().clone();
		blobs.put(id, bytes);
		attachments
			.add(AttachmentInfo.builder().id(id).name(file.getName() == null ? "" : file.getName())
				.length(bytes.length).offset(nextOffset).sha256(sha256Of(bytes)).build());
		nextOffset += LENGTH_PREFIX_BYTES + (long)bytes.length;
		return id;
	}

	/**
	 * Copies characters of the model into an array the mapper owns, kept to be overwritten when the
	 * run fails.
	 *
	 * @param source
	 *            the characters, null stays null
	 * @return the copy
	 */
	char[] copyOf(final char[] source)
	{
		if (source == null)
		{
			return null;
		}
		char[] copy = source.clone();
		characters.add(copy);
		return copy;
	}

	/**
	 * Runs a mapping that collects into this collector and overwrites what was cloned until then
	 * when it fails, by an error of the JVM such as a full heap too.
	 *
	 * @param <T>
	 *            the type of what the mapping returns
	 * @param mapping
	 *            the mapping
	 * @return what the mapping returned
	 */
	<T> T wipingOnFailure(final Function<AttachmentCollector, T> mapping)
	{
		try
		{
			return mapping.apply(this);
		}
		catch (RuntimeException | Error e)
		{
			wipe();
			throw e;
		}
	}

	/** Overwrites the blobs and the characters this collector cloned, for a run that failed. */
	void wipe()
	{
		for (char[] copy : characters)
		{
			java.util.Arrays.fill(copy, '\0');
		}
		for (byte[] blob : blobs.values())
		{
			java.util.Arrays.fill(blob, (byte)0);
		}
	}

	List<AttachmentInfo> attachments()
	{
		return attachments;
	}

	Map<String, byte[]> blobs()
	{
		return blobs;
	}

	private static String sha256Of(final byte[] bytes)
	{
		try
		{
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException("the JDK has no SHA-256", e);
		}
	}
}
