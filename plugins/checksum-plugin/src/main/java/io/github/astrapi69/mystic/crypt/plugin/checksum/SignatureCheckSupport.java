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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.io.IOException;
import java.nio.file.Path;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureKind;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.plugin.checksum.SignatureCheckAnswer.ExpectedFingerprint;

/**
 * Not built yet (#1257): only what the tests compile against, and a check that hands the three
 * paths to the library unchanged.
 */
public final class SignatureCheckSupport
{

	private SignatureCheckSupport()
	{
	}

	public static Path signatureBeside(final Path file)
	{
		throw new UnsupportedOperationException("#1257");
	}

	public static SignatureCheckAnswer check(final String file, final String signature,
		final String keys, final String expectedFingerprint) throws IOException
	{
		return new SignatureCheckAnswer(
			OpenPgpSignatures.verifyDetached(Path.of(file), Path.of(signature), Path.of(keys)),
			ExpectedFingerprint.NOT_GIVEN);
	}

	public static String normalizedFingerprint(final String typed)
	{
		throw new UnsupportedOperationException("#1257");
	}

	public static String grouped(final String fingerprint)
	{
		return fingerprint;
	}

	public static String printable(final String text)
	{
		return text;
	}

	public static String inWords(final OpenPgpSignatureKind kind)
	{
		return "";
	}
}
