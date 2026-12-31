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

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyExtensionRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest;

/**
 * What the host connected this plugin with to make and change keys (#642): it works in a protected
 * process of the application. Until the host connects it, as in a panel test without a running
 * application, no key can be made
 */
final class HostKeyMaintenance implements OpenPgpKeyMaintenance
{

	private static final HostKeyMaintenance CURRENT = new HostKeyMaintenance();

	private volatile OpenPgpKeyMaintenance keyMaintenance;

	HostKeyMaintenance()
	{
	}

	/**
	 * The key maintenance of this plugin
	 *
	 * @return the one the host connects
	 */
	static HostKeyMaintenance current()
	{
		return CURRENT;
	}

	/**
	 * Takes what the host hands over
	 *
	 * @param keyMaintenance
	 *            what makes and changes the keys
	 */
	void connect(final OpenPgpKeyMaintenance keyMaintenance)
	{
		this.keyMaintenance = keyMaintenance;
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer makeSigningSubkey(final OpenPgpSubkeyRequest request,
		final char[] passphrase) throws IOException
	{
		return connectedOrWiping(passphrase).makeSigningSubkey(request, passphrase);
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer extendSubkey(final OpenPgpSubkeyExtensionRequest request,
		final char[] passphrase) throws IOException
	{
		return connectedOrWiping(passphrase).extendSubkey(request, passphrase);
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer revokeSubkey(final OpenPgpSubkeyRevocationRequest request,
		final char[] passphrase) throws IOException
	{
		return connectedOrWiping(passphrase).revokeSubkey(request, passphrase);
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer makeRevocationCertificate(
		final OpenPgpRevocationCertificateRequest request, final char[] passphrase)
		throws IOException
	{
		return connectedOrWiping(passphrase).makeRevocationCertificate(request, passphrase);
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer copySecretKeys(final OpenPgpKeyCopyRequest request,
		final char[] passphrase, final char[] copyPassphrase) throws IOException
	{
		return connectedOrWiping(passphrase, copyPassphrase).copySecretKeys(request, passphrase,
			copyPassphrase);
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer tryToSign(final Path secretKeyFile, final String fingerprint,
		final char[] passphrase) throws IOException
	{
		return connectedOrWiping(passphrase).tryToSign(secretKeyFile, fingerprint, passphrase);
	}

	/** What the host connected; without it the passphrases are overwritten and nothing is done */
	private OpenPgpKeyMaintenance connectedOrWiping(final char[]... passphrases) throws IOException
	{
		OpenPgpKeyMaintenance connected = keyMaintenance;
		if (connected == null)
		{
			for (char[] passphrase : passphrases)
			{
				Arrays.fill(passphrase, '\0');
			}
			throw new IOException(ReleaseKeyMessages.getString("releasekey.key.not.connected",
				"the application did not hand this plugin the work with keys"));
		}
		return connected;
	}
}
