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

import java.util.Arrays;
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;

/**
 * What {@link ContainerReader} reads out of a container.
 *
 * @param document
 *            the logical model, which owns the character members of its entries
 * @param blobs
 *            the bytes of each attachment by attachment id, in the order of the index; copies the
 *            result owns
 * @param readOnly
 *            true if the container's minor version is newer than the reader's: the reader read what
 *            it knows, and the caller must refuse every write of this vault (decision record,
 *            section 5): {@link ContainerWriter} stamps minor 0 on whatever it is given and does
 *            not check this flag, so the save path has to
 */
public record ReadContainer(VaultDocument document, Map<String, byte[]> blobs, boolean readOnly) {

	/**
	 * Overwrites the attachment bytes and the character members of the entries of this result with
	 * zeros, for a caller that is done with it.
	 */
	public void wipe()
	{
		document.wipe();
		for (byte[] blob : blobs.values())
		{
			Arrays.fill(blob, (byte)0);
		}
	}
}
