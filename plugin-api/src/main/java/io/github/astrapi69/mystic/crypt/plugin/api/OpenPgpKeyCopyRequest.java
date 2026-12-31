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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Which keys an {@link OpenPgpKeyMaintenance} is asked to copy, and where to. The passphrases are
 * no part of it
 *
 * @param secretKeyFile
 *            the file with the secret keys, the offline copy for one; it is only read
 * @param certificateFile
 *            the file with the public key, whose newer signatures the copy takes over, a later
 *            expiry for one; it holds every key named and is only read. Null for a copy that says
 *            of the keys what the file with the secret keys says
 * @param fingerprints
 *            the full fingerprints of the keys to copy, a primary key and its subkeys or some of
 *            them; at least one
 * @param copyFile
 *            the new file for the copy; one that is there is never overwritten
 */
public record OpenPgpKeyCopyRequest(Path secretKeyFile, Path certificateFile,
	List<String> fingerprints, Path copyFile) {

	/**
	 * Checks that every part is given and keeps a copy of the list
	 *
	 * @param secretKeyFile
	 *            the file with the secret keys
	 * @param certificateFile
	 *            the file with the public key, or null
	 * @param fingerprints
	 *            the full fingerprints of the keys to copy
	 * @param copyFile
	 *            the new file for the copy
	 */
	public OpenPgpKeyCopyRequest {
		Objects.requireNonNull(secretKeyFile, "secretKeyFile");
		fingerprints = List.copyOf(fingerprints);
		if (fingerprints.isEmpty())
		{
			throw new IllegalArgumentException("name at least one key to copy");
		}
		Objects.requireNonNull(copyFile, "copyFile");
	}
}
