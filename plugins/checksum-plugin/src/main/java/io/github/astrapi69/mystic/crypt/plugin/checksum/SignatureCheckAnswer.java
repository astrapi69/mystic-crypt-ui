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

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * The answer of the signature check (#1257): the library's judgement, how the key that signed
 * compares with the fingerprint the user expects, and which signature was checked.
 * <p>
 * The words say "signed by this key" and never that the key is to be trusted: a signature cannot
 * say who holds a key, the published fingerprint can.
 *
 * @param check
 *            the library's answer
 * @param expected
 *            how the expected fingerprint compares
 * @param signature
 *            the signature that was checked, the chosen one or the one beside the file
 */
public record SignatureCheckAnswer(OpenPgpSignatureCheck check, ExpectedFingerprint expected,
	Path signature) {

	/** How the key that made the signature compares with the fingerprint the user expects */
	public enum ExpectedFingerprint
	{
		/** No fingerprint was given, so nothing was compared */
		NOT_GIVEN,
		/** The primary key or the signing subkey has the expected fingerprint */
		MATCHES,
		/** Neither the primary key nor the signing subkey has the expected fingerprint */
		DOES_NOT_MATCH
	}

	/**
	 * The answer in one line: not valid with the library's reason, valid, or valid and compared
	 * with the expected fingerprint
	 *
	 * @return the verdict
	 */
	public String verdict()
	{
		if (!check.valid())
		{
			return MessageFormat
				.format(
					ChecksumMessages.getString("checksum.signature.verdict.not.valid",
						"the signature is NOT valid: {0}"),
					PrintableText.neutralize(check.reason()));
		}
		return switch (expected)
		{
			case NOT_GIVEN -> ChecksumMessages.getString("checksum.signature.verdict.valid",
				"the signature is valid: the file is signed by the key below");
			case MATCHES -> ChecksumMessages.getString("checksum.signature.verdict.matches",
				"the signature is valid and made by the key with the expected fingerprint");
			case DOES_NOT_MATCH -> ChecksumMessages.getString(
				"checksum.signature.verdict.does.not.match",
				"the signature is valid, but the key that made it does NOT have the expected "
					+ "fingerprint");
		};
	}

	/**
	 * The signer, one fact a line: the primary key and the signing subkey of a given key that made
	 * the signature, its user IDs, the time the signature states, what it covers and how the
	 * expected fingerprint compares. A signer that is none of the given keys is not named
	 *
	 * @return the lines, separated by line feeds
	 */
	public String details()
	{
		List<String> lines = new ArrayList<>(signer());
		lines
			.add(MessageFormat.format(
				ChecksumMessages.getString("checksum.signature.details.made.at",
					"Made at: {0} (the time the signature states)"),
				String.valueOf(check.created())));
		lines.add(MessageFormat.format(
			ChecksumMessages.getString("checksum.signature.details.kind", "Kind: {0}"),
			SignatureCheckSupport.inWords(check.kind())));
		if (expected != ExpectedFingerprint.NOT_GIVEN)
		{
			lines.add(comparison());
		}
		return String.join("\n", lines);
	}

	/** The lines that name a given key that made the signature, none for another key */
	private List<String> signer()
	{
		List<String> lines = new ArrayList<>();
		if (check.primaryKeyFingerprint().isEmpty())
		{
			return lines;
		}
		lines
			.add(MessageFormat.format(
				ChecksumMessages.getString("checksum.signature.details.primary.key",
					"Primary key: {0}"),
				SignatureCheckSupport.grouped(check.primaryKeyFingerprint())));
		if (check.signedBySubkey())
		{
			lines.add(MessageFormat.format(
				ChecksumMessages.getString("checksum.signature.details.signing.subkey",
					"Signing subkey: {0}"),
				SignatureCheckSupport.grouped(check.signingKeyFingerprint())));
		}
		String userIdLine = ChecksumMessages.getString("checksum.signature.details.user.id",
			"User ID: {0}");
		check.userIds().forEach(userId -> lines
			.add(MessageFormat.format(userIdLine, PrintableText.neutralize(userId))));
		return lines;
	}

	/** The line that says how the expected fingerprint compares, when one was given */
	private String comparison()
	{
		return expected == ExpectedFingerprint.MATCHES
			? ChecksumMessages.getString("checksum.signature.details.matches",
				"Expected fingerprint: matches")
			: ChecksumMessages.getString("checksum.signature.details.does.not.match",
				"Expected fingerprint: does NOT match");
	}
}
