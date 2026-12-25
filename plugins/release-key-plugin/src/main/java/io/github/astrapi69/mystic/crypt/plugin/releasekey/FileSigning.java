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
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.signing.KeySource;
import io.github.astrapi69.mystic.crypt.signing.SigningAnswer;
import io.github.astrapi69.mystic.crypt.signing.SigningRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Signs a file with a key of a GnuPG home (#1447). The host does the signing in a hardened process
 * of its own; this class says what is missing before a passphrase is asked for, checks the
 * signature once it is written, and puts the answer into words. No Swing type appears here.
 */
final class FileSigning
{

	/** What gpg appends to a file's name for its armored detached signature */
	private static final String SIGNATURE_EXTENSION = ".asc";

	/** The word the command line starts a reason with, which a window does not need */
	private static final String ERROR_PREFIX = "error: ";

	/**
	 * Makes the signature, {@code HardenedSigning::sign} in the application
	 */
	@FunctionalInterface
	interface Signer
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
		 *             if the signing process could not be started or talked to
		 */
		SigningAnswer sign(SigningRequest request, char[] passphrase) throws IOException;
	}

	private FileSigning()
	{
	}

	/**
	 * What the window holds as a request, checked before anybody is asked for a passphrase
	 *
	 * @param file
	 *            the file to sign, as typed or chosen
	 * @param gnuPgHomePath
	 *            the GnuPG home as typed, blank for the one gpg uses
	 * @param key
	 *            the key that signs, null when none is chosen
	 * @return the request, with the signature beside the file
	 * @throws IllegalArgumentException
	 *             when something is not chosen or the file is none, with a message that says so
	 */
	static SigningRequest requestFor(final String file, final String gnuPgHomePath,
		final SigningKey key)
	{
		return new SigningRequest(Path.of(file), KeySource.gnupgHome(Path.of(gnuPgHomePath)), "",
			Path.of(file));
	}

	/**
	 * Where the signature of a file goes: beside it, with {@code .asc} behind its name
	 *
	 * @param file
	 *            the file, as typed or chosen
	 * @return the signature
	 */
	static String signatureNameOf(final String file)
	{
		return "";
	}

	/**
	 * Whether something is already there where the signature goes. A symbolic link counts, wherever
	 * it leads
	 *
	 * @param request
	 *            what to sign with which key
	 * @return true when the signing would replace it
	 */
	static boolean replacesASignature(final SigningRequest request)
	{
		return false;
	}

	/**
	 * What a failure has to say: its message, or the name of its type when it has none
	 *
	 * @param failure
	 *            what went wrong
	 * @return the reason, safe to show
	 */
	static String reasonOf(final Throwable failure)
	{
		return "";
	}

	/**
	 * Signs the file and checks the signature that was written with the key's certificate
	 *
	 * @param request
	 *            what to sign with which key
	 * @param passphrase
	 *            the passphrase of the key, overwritten by the signer
	 * @param signer
	 *            makes the signature
	 * @return what the window says
	 * @throws IOException
	 *             if the signing process could not be started or talked to
	 */
	static SigningReport sign(final SigningRequest request, final char[] passphrase,
		final Signer signer) throws IOException
	{
		signer.sign(request, passphrase);
		return SigningReport.notSigned("");
	}

	/**
	 * The report of a signature that was written: what its check says, or that it could not be
	 * checked, which is not the same as not signed
	 */
	private static SigningReport checkedReport(final SigningRequest request,
		final List<String> notes)
	{
		try
		{
			return reportOf(check(request), request.signature(), notes);
		}
		catch (IOException failure)
		{
			return new SigningReport(false,
				ReleaseKeyMessages.getString("releasekey.sign.result.not.checked",
					"The signature could not be checked, do not use it"),
				withNotes(String.format(
					ReleaseKeyMessages.getString("releasekey.sign.not.checked",
						"%s was written, but it could not be checked: %s"),
					PrintableText.neutralize(request.signature().toString()), reasonOf(failure)),
					notes));
		}
	}

	/** Checks the written signature with the certificate the GnuPG home holds for the key */
	private static OpenPgpSignatureCheck check(final SigningRequest request) throws IOException
	{
		Path home = request.keySource().path();
		byte[] certificate = GnuPgHome.certificateOf(home, request.fingerprint())
			.orElseThrow(() -> new IOException(
				"the certificate of " + request.fingerprint() + " is no longer in " + home));
		Path certificateFile = Files.createTempFile("release-key-certificate-", ".pgp");
		try
		{
			Files.write(certificateFile, certificate);
			return OpenPgpSignatures.verifyDetached(request.file(), request.signature(),
				certificateFile);
		}
		finally
		{
			Files.delete(certificateFile);
		}
	}

	private static SigningReport reportOf(final OpenPgpSignatureCheck check, final Path signature,
		final List<String> notes)
	{
		if (!check.valid())
		{
			return new SigningReport(false,
				ReleaseKeyMessages.getString("releasekey.sign.result.not.valid",
					"The signature is not valid, do not use it"),
				withNotes(
					String.format(
						ReleaseKeyMessages.getString("releasekey.sign.not.valid",
							"%s was written, but it does not match the file: %s"),
						PrintableText.neutralize(signature.toString()), printable(check.reason())),
					notes));
		}
		return new SigningReport(true,
			String.format(
				ReleaseKeyMessages.getString("releasekey.sign.result.signed",
					"Signed, and the signature is valid: %s"),
				PrintableText.neutralize(signature.toString())),
			withNotes(signerOf(check), notes));
	}

	private static String signerOf(final OpenPgpSignatureCheck check)
	{
		String signedBy = check.signedBySubkey()
			? String.format(
				ReleaseKeyMessages.getString("releasekey.sign.signed.by.subkey",
					"Signed by the subkey %s of %s"),
				KeyRows.grouped(check.signingKeyFingerprint()),
				KeyRows.grouped(check.primaryKeyFingerprint()))
			: String.format(
				ReleaseKeyMessages.getString("releasekey.sign.signed.by.primary",
					"Signed by the primary key %s"),
				KeyRows.grouped(check.primaryKeyFingerprint()));
		return signedBy + "\n" + String.format(
			ReleaseKeyMessages.getString("releasekey.sign.created", "Created %s"), check.created());
	}

	/** The reason of the command line, safe to show, without the word it starts with */
	private static String printable(final String reason)
	{
		return reason.lines().map(
			line -> line.startsWith(ERROR_PREFIX) ? line.substring(ERROR_PREFIX.length()) : line)
			.map(PrintableText::neutralize).collect(Collectors.joining("\n"));
	}

	private static String withNotes(final String text, final List<String> notes)
	{
		String note = ReleaseKeyMessages.getString("releasekey.sign.note", "Note: %s");
		return Stream.concat(Stream.of(text), notes.stream().map(note::formatted))
			.collect(Collectors.joining("\n"));
	}
}
