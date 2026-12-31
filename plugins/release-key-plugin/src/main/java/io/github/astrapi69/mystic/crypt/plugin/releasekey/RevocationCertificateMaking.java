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

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Makes the revocation certificate of a release key (#642): what the window holds becomes a
 * request, and the answer becomes what the window says. The certificate goes into a file of its
 * own; the key is not revoked by it
 */
final class RevocationCertificateMaking
{

	/**
	 * The name the save dialog starts with. The reader of an offline medium knows a revocation
	 * certificate by it
	 */
	static final String PROPOSED_NAME = "release-key-revoke.asc";

	/**
	 * Makes the certificate, {@code OpenPgpKeyMaintenance::makeRevocationCertificate} in the
	 * application
	 */
	@FunctionalInterface
	interface CertificateMaker
	{

		/**
		 * Makes the certificate as the request says
		 *
		 * @param request
		 *            what is made
		 * @param passphrase
		 *            the passphrase of the primary key, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the process that makes it could not be started or talked to
		 */
		OpenPgpKeyMaintenanceAnswer make(OpenPgpRevocationCertificateRequest request,
			char[] passphrase) throws IOException;
	}

	private RevocationCertificateMaking()
	{
	}

	/**
	 * What the window holds as a request, checked before anybody is asked for a passphrase
	 *
	 * @param model
	 *            what the window holds
	 * @return the request
	 * @throws IllegalArgumentException
	 *             when something is missing or cannot be, with a message that says so
	 */
	static OpenPgpRevocationCertificateRequest requestFor(
		final RevocationCertificatePanelModel model)
	{
		if (model.getPrimaryKey() == null)
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.certificate.refusal.key",
					"choose the release key that gets the certificate"));
		}
		Path primaryKeyFile = KeyFiles.existing(model.getPrimaryKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.refusal.primary.file",
				"choose the file with the secret part of the primary key"));
		return new OpenPgpRevocationCertificateRequest(primaryKeyFile,
			model.getPrimaryKey().fingerprint(),
			KeyFiles.inAFolderThatIsThere(KeyFiles.unused(model.getCertificateFile(),
				ReleaseKeyMessages.getString("releasekey.certificate.refusal.new.file",
					"choose the new file for the certificate"))));
	}

	/**
	 * Makes the certificate
	 *
	 * @param request
	 *            what is made
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten by the maker
	 * @param maker
	 *            makes the certificate
	 * @return what the window says
	 * @throws IOException
	 *             if the process that makes it could not be started or talked to
	 */
	static KeyReport make(final OpenPgpRevocationCertificateRequest request,
		final char[] passphrase, final CertificateMaker maker) throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = maker.make(request, passphrase);
		if (answer.outcome() != Outcome.DONE)
		{
			return notMade(KeyAnswerText.whyNot(answer));
		}
		String said = KeyAnswerText.withNotes(KeyAnswerText.printable(answer.detail()),
			answer.notes());
		return new KeyReport(true,
			String.format(
				ReleaseKeyMessages.getString("releasekey.certificate.result.made",
					"The revocation certificate is in %s"),
				PrintableText.neutralize(request.certificateFile().toString())),
			said + "\n" + whereItBelongs(request));
	}

	/** Somebody who finds the key and its certificate together has both, so they lie apart */
	private static String whereItBelongs(final OpenPgpRevocationCertificateRequest request)
	{
		return request.certificateFile().getParent().equals(request.primaryKeyFile().getParent())
			? ReleaseKeyMessages.getString("releasekey.certificate.result.beside",
				"It lies beside the primary key: move it to another place, since whoever loses the "
					+ "one then loses the other as well.")
			: ReleaseKeyMessages.getString("releasekey.certificate.result.next",
				"Keep it apart from the key, on paper for one. The file says how it is used on the "
					+ "day it is needed.");
	}

	/**
	 * The report of a certificate that was not made
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport notMade(final String details)
	{
		return new KeyReport(false,
			ReleaseKeyMessages.getString("releasekey.certificate.result.not.made",
				"No revocation certificate was made"),
			details);
	}
}
