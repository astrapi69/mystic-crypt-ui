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

import java.util.Map;

/**
 * The result of mapping today's model to the 9.0 document.
 *
 * @param document
 *            the logical model
 * @param blobs
 *            the bytes of each attachment by attachment id, in the order of
 *            {@link VaultDocument#attachments()}; the container slice writes them
 * @param report
 *            what was repaired on the way
 */
public record MappedDocument(VaultDocument document, Map<String, byte[]> blobs,
	MappingReport report) {

	/**
	 * Overwrites the attachment bytes and the character members of the entries of this result with
	 * zeros. The mapper cloned them from the model, so they are the caller's to wipe once the
	 * container slice has written them.
	 */
	public void wipe()
	{
		document.wipe();
		for (byte[] blob : blobs.values())
		{
			java.util.Arrays.fill(blob, (byte)0);
		}
	}
}
