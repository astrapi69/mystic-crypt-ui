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
}
