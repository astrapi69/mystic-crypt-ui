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
package io.github.astrapi69.mystic.crypt.signing;

import java.io.IOException;
import java.util.List;

import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;

/**
 * What the host hands a plugin that signs files: {@link HardenedSigning}, in the types of the
 * plugin API (#1092)
 */
public final class SignerForPlugins implements OpenPgpSigner
{

	/** Signs in the hardened child, {@link HardenedSigning#sign} in the application */
	@FunctionalInterface
	interface HardenedSigner
	{

		/**
		 * Signs as the request says
		 *
		 * @param request
		 *            what to sign with which key
		 * @param passphrase
		 *            the passphrase of the key, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the child could not be started or talked to
		 */
		SigningAnswer sign(SigningRequest request, char[] passphrase) throws IOException;
	}

	private final HardenedSigner hardenedSigner;

	/**
	 * The signer that signs in the hardened child of the application
	 */
	public SignerForPlugins()
	{
		this(HardenedSigning::sign);
	}

	SignerForPlugins(final HardenedSigner hardenedSigner)
	{
		this.hardenedSigner = hardenedSigner;
	}

	@Override
	public OpenPgpSigningAnswer sign(final OpenPgpSigningRequest request, final char[] passphrase)
		throws IOException
	{
		SigningAnswer answer = hardenedSigner.sign(new SigningRequest(request.file(),
			KeySource.gnupgHome(request.gnuPgHome()), request.fingerprint(), request.signature()),
			passphrase);
		return new OpenPgpSigningAnswer(outcomeOf(answer), answer.detail(),
			answer.hardening().map(Hardening::warnings).orElse(List.of()));
	}

	private static Outcome outcomeOf(final SigningAnswer answer)
	{
		return switch (answer.outcome())
		{
			case SIGNED -> Outcome.SIGNED;
			case REFUSED -> Outcome.REFUSED;
			case FAILED -> Outcome.FAILED;
			case NOT_HARDENED -> Outcome.NOT_HARDENED;
		};
	}
}
