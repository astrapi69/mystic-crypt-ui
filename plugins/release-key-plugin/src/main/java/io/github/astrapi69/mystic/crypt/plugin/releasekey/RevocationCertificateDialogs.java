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

import java.util.List;
import java.util.Optional;

import javax.swing.JComponent;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Asks for the passphrase of the primary key in a dialog that says what the certificate does and
 * what it does not
 */
final class RevocationCertificateDialogs implements RevocationCertificateQuestions
{

	@Override
	public Optional<char[]> passphrase(final JComponent parent,
		final OpenPgpRevocationCertificateRequest request)
	{
		return PassphraseDialog.ask(parent,
			List.of(
				String.format(
					ReleaseKeyMessages.getString("releasekey.subkey.passphrase.question",
						"Type the passphrase of the primary key %s"),
					KeyRows.grouped(request.primaryKeyFingerprint())),
				String.format(
					ReleaseKeyMessages.getString("releasekey.certificate.passphrase.file",
						"to make its revocation certificate in %s."),
					PrintableText.neutralize(request.certificateFile().toString())),
				ReleaseKeyMessages.getString("releasekey.certificate.passphrase.meaning",
					"This does not revoke the key. Whoever imports the certificate later does.")),
			ReleaseKeyMessages.getString("releasekey.certificate.button.make",
				"Make the Certificate"));
	}
}
