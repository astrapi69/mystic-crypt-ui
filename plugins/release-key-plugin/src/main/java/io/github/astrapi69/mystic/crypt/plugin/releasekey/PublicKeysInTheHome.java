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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPCertificate;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.OpenPGPKeyReader;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * What a GnuPG home says of the keys of a file. A file with secret keys says of them what was true
 * when it was written; what the primary key signed later, a new expiry or a revocation, is in the
 * public key the home holds. Both together are what a new copy says
 *
 * @param joined
 *            what the file and the home say together, by the fingerprint of the primary key; a key
 *            the home does not hold is not among them
 * @param message
 *            the line that names the home, or says why it could not be read; empty when it holds
 *            none of the keys
 */
record PublicKeysInTheHome(Map<String, OpenPGPCertificate> joined, String message) {

	/**
	 * Keeps a copy of the map
	 *
	 * @param joined
	 *            what the file and the home say together
	 * @param message
	 *            the line about it
	 */
	PublicKeysInTheHome {
		joined = Map.copyOf(joined);
	}

	/**
	 * Looks the keys of a file up in a home
	 *
	 * @param keysOfTheFile
	 *            the keys, by the fingerprint of their primary key
	 * @param home
	 *            the GnuPG home; one that is not there knows nothing, which is no failure
	 * @param reader
	 *            reads a public key
	 * @return what the home knows of them
	 */
	static PublicKeysInTheHome of(final Map<String, OpenPGPKey> keysOfTheFile, final Path home,
		final OpenPGPKeyReader reader)
	{
		if (!Files.isDirectory(home))
		{
			return new PublicKeysInTheHome(Map.of(), "");
		}
		Map<String, OpenPGPCertificate> joined = new HashMap<>();
		try
		{
			for (Map.Entry<String, OpenPGPKey> key : keysOfTheFile.entrySet())
			{
				Optional<byte[]> inTheHome = GnuPgHome.certificateOf(home, key.getKey());
				if (inTheHome.isPresent())
				{
					joined.put(key.getKey(), OpenPGPCertificate.join(key.getValue().toCertificate(),
						reader.parseCertificate(inTheHome.get())));
				}
			}
		}
		// a key box that is damaged or being written ends in an unchecked one (mystic-crypt#440)
		catch (IOException | PGPException | RuntimeException failure)
		{
			return new PublicKeysInTheHome(Map.of(), KeyAnswerText.unreadable(home, failure));
		}
		return new PublicKeysInTheHome(joined,
			joined.isEmpty()
				? ""
				: String.format(
					ReleaseKeyMessages.getString("releasekey.copy.keys.known",
						"Use and expiry are as %s has them now"),
					PrintableText.neutralize(home.toString())));
	}

	/**
	 * The lines of a window about the file and the home as one
	 *
	 * @param ofTheFile
	 *            the line about the file
	 * @return that line, with the one about the home behind it when there is one
	 */
	String behind(final String ofTheFile)
	{
		return String.join(". ",
			message.isEmpty() ? List.of(ofTheFile) : List.of(ofTheFile, message));
	}
}
