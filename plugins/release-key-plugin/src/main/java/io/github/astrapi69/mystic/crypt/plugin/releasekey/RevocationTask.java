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

/**
 * Which subkey is revoked, as the window held it at the click
 *
 * @param home
 *            the GnuPG home that knows the release key
 * @param primaryKey
 *            the fingerprint of its primary key
 * @param subkey
 *            the fingerprint of the subkey
 * @param reason
 *            why it is revoked
 * @param primaryKeyFile
 *            the file with the secret part of the primary key
 * @param revokedFile
 *            the new file for the public key with the revocation
 * @param leavesNoneThatSigns
 *            whether no other subkey of the release key can sign once this one is revoked
 */
record RevocationTask(Path home, String primaryKey, String subkey, RevocationReason reason,
	Path primaryKeyFile, Path revokedFile, boolean leavesNoneThatSigns) {
}
