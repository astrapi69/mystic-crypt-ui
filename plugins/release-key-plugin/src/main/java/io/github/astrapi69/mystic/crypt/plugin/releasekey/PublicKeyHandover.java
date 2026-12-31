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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;

/**
 * Hands the public key of a release key to the process that works with its secret keys, in a
 * temporary file that is gone afterwards
 */
final class PublicKeyHandover
{

	/**
	 * What is done with the public key
	 */
	@FunctionalInterface
	interface PublicKeyStep
	{

		/**
		 * Works with the public key
		 *
		 * @param certificateFile
		 *            the file that holds it, as long as this runs
		 * @return how it ended
		 * @throws IOException
		 *             if the process that works with it could not be started or talked to
		 */
		OpenPgpKeyMaintenanceAnswer with(Path certificateFile) throws IOException;
	}

	private PublicKeyHandover()
	{
	}

	/**
	 * Hands over the public key the GnuPG home holds now
	 *
	 * @param home
	 *            the GnuPG home that knows the release key
	 * @param primaryKey
	 *            the fingerprint of its primary key
	 * @param passphrase
	 *            the passphrase the step works with, overwritten before this returns
	 * @param step
	 *            what is done with the public key
	 * @return how it ended
	 * @throws IOException
	 *             if the home cannot be read or does not hold the key any more, or the process that
	 *             works with it could not be started or talked to
	 */
	static OpenPgpKeyMaintenanceAnswer run(final Path home, final String primaryKey,
		final char[] passphrase, final PublicKeyStep step) throws IOException
	{
		try
		{
			return inAFile(PrimaryKeys.certificateOf(home, primaryKey), step);
		}
		finally
		{
			Arrays.fill(passphrase, '\0');
		}
	}

	/**
	 * Hands a public key over
	 *
	 * @param certificate
	 *            the encoded public key
	 * @param step
	 *            what is done with it
	 * @return how it ended
	 * @throws IOException
	 *             if the process that works with it could not be started or talked to
	 */
	static OpenPgpKeyMaintenanceAnswer inAFile(final byte[] certificate, final PublicKeyStep step)
		throws IOException
	{
		Path folder = Files.createTempDirectory("release-key-public-");
		Path certificateFile = folder.resolve("public-key.gpg");
		try
		{
			Files.write(certificateFile, certificate);
			return step.with(certificateFile);
		}
		finally
		{
			Files.deleteIfExists(certificateFile);
			Files.delete(folder);
		}
	}
}
