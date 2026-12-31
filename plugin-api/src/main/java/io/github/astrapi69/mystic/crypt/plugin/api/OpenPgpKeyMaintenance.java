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

import java.io.IOException;
import java.nio.file.Path;

/**
 * Makes and changes OpenPGP keys for a plugin (#642). The host does it in a process of its own,
 * which gets the passphrase only after it reported that no other process can attach to it and that
 * it writes no core dump, and never as an argument. Until then the passphrase is in the memory of
 * the application, where the plugin asked for it. Every key goes into a new file: no file that is
 * there is overwritten, and no GnuPG home is written to
 */
public interface OpenPgpKeyMaintenance
{

	/**
	 * Makes a subkey that signs, binds it to the primary key and writes it into a file of its own.
	 * The subkey is protected with the passphrase of the primary key. It takes a few seconds, since
	 * a process is started, so it does not belong on the event dispatch thread
	 *
	 * @param request
	 *            which primary key gets what kind of subkey, and where it is written
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the process could not be started or talked to
	 */
	OpenPgpKeyMaintenanceAnswer makeSigningSubkey(OpenPgpSubkeyRequest request, char[] passphrase)
		throws IOException;

	/**
	 * Gives a subkey a later expiry, one that has expired already as well, and writes the public
	 * key that says so into a new file, which {@code gpg --import} and the key servers take. The
	 * subkey stays the same key. A copy of its secret part goes on naming the old day. It takes a
	 * few seconds, since a process is started, so it does not belong on the event dispatch thread
	 *
	 * @param request
	 *            which subkey expires when, with which files, and where the public key is written
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the process could not be started or talked to
	 */
	OpenPgpKeyMaintenanceAnswer extendSubkey(OpenPgpSubkeyExtensionRequest request,
		char[] passphrase) throws IOException;

	/**
	 * Revokes a subkey another one has taken the place of and writes the public key with the
	 * revocation into a new file, which {@code gpg --import} and the key servers take. The reason
	 * is always "superseded": what the subkey signed before still counts, and nothing it signs
	 * afterwards does. A subkey whose secret part somebody else may have needs another reason and
	 * is not to be revoked with this. It takes a few seconds, since a process is started, so it
	 * does not belong on the event dispatch thread
	 *
	 * @param request
	 *            which subkey is revoked, with which files, and where the revocation is written
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the process could not be started or talked to
	 */
	OpenPgpKeyMaintenanceAnswer revokeSubkey(OpenPgpSubkeyRevocationRequest request,
		char[] passphrase) throws IOException;

	/**
	 * Makes the revocation certificate of a primary key, the one to keep for the day its secret
	 * part is lost or somebody else has it, and writes it into a new file. The key is not revoked
	 * by this: whoever imports the certificate revokes it, for good. The file says how, and a colon
	 * before its first line of armor keeps it from being imported by accident. It takes a few
	 * seconds, since a process is started, so it does not belong on the event dispatch thread
	 *
	 * @param request
	 *            which primary key gets one, and where it is written
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the process could not be started or talked to
	 */
	OpenPgpKeyMaintenanceAnswer makeRevocationCertificate(
		OpenPgpRevocationCertificateRequest request, char[] passphrase) throws IOException;

	/**
	 * Copies single keys of a secret key file into a new file, protected with a passphrase of its
	 * own. A primary key that is not named is in the copy as a stub without its secret part, and a
	 * subkey that is not named is not in it. It takes a few seconds, since a process is started, so
	 * it does not belong on the event dispatch thread
	 *
	 * @param request
	 *            which keys are copied from which file into which one
	 * @param passphrase
	 *            the passphrase that opens the keys, overwritten with zeros before this returns
	 * @param copyPassphrase
	 *            the passphrase that protects the copy, which may be the same; an empty one is
	 *            refused. Overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the process could not be started or talked to
	 */
	OpenPgpKeyMaintenanceAnswer copySecretKeys(OpenPgpKeyCopyRequest request, char[] passphrase,
		char[] copyPassphrase) throws IOException;

	/**
	 * Signs a few bytes made up here with one key of a secret key file, to see that the passphrase
	 * opens the key and that it signs. The signature is checked and thrown away, and the file is
	 * only read. It takes a few seconds, since a process is started, so it does not belong on the
	 * event dispatch thread
	 *
	 * @param secretKeyFile
	 *            the file with the secret key, a copy for one
	 * @param fingerprint
	 *            the full fingerprint of the key that signs
	 * @param passphrase
	 *            the passphrase of the key, overwritten with zeros before this returns
	 * @return how it ended; the details name the file that was signed, which is gone by then
	 * @throws IOException
	 *             if the process could not be started or talked to
	 */
	OpenPgpKeyMaintenanceAnswer tryToSign(Path secretKeyFile, String fingerprint, char[] passphrase)
		throws IOException;
}
