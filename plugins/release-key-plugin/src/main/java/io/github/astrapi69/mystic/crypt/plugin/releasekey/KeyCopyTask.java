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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.nio.file.Path;
import java.util.List;

import org.bouncycastle.openpgp.api.OpenPGPCertificate;

/**
 * A copy that was asked for, with everything checked that can be checked without a passphrase
 *
 * @param purpose
 *            what it is for
 * @param secretKeyFile
 *            the file the keys are read from
 * @param publicKey
 *            what the copy says of the keys beside the file, null when the GnuPG home does not know
 *            them
 * @param keys
 *            the keys that are copied, at least one, all of one primary key
 * @param copies
 *            the new files, one or two
 */
record KeyCopyTask(CopyPurpose purpose, Path secretKeyFile, OpenPGPCertificate publicKey,
	List<SecretKeyInFile> keys, List<Path> copies) {

	/**
	 * Keeps copies of the lists
	 *
	 * @param purpose
	 *            what it is for
	 * @param secretKeyFile
	 *            the file the keys are read from
	 * @param publicKey
	 *            what the copy says of the keys beside the file, or null
	 * @param keys
	 *            the keys that are copied
	 * @param copies
	 *            the new files
	 */
	KeyCopyTask {
		keys = List.copyOf(keys);
		copies = List.copyOf(copies);
	}
}
