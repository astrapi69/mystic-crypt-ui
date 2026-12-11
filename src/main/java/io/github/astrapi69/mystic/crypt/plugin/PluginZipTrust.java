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
package io.github.astrapi69.mystic.crypt.plugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipVerdict.Outcome;

/**
 * Judges a plugin zip by its detached OpenPGP signature {@code <zip>.asc} beside it, against a
 * {@link PluginTrustSet} the caller hands in (#1093, the decision of 2026-12-10 in
 * {@code docs/decisions/plugin-api-and-zip-trust-2026-11-20.md}).
 * <p>
 * Whether a signature is valid is mystic-crypt's judgement ({@link OpenPgpSignatures}, Bouncy
 * Castle underneath); this class adds the pin of the one signing key, the zip's SHA-256 and the
 * names of the cases. It fails closed: a missing, empty, corrupt or invalid signature, an empty
 * trust set and a key that is not pinned each give a verdict that is not
 * {@linkplain PluginZipVerdict#trusted() trusted}, never an exception to be read as "nothing
 * found". Only a zip that cannot be read at all throws, since there is nothing to judge then.
 * <p>
 * Nothing here loads, unpacks or copies a zip, and no Swing type appears.
 */
public final class PluginZipTrust
{

	/** What the name of a zip's detached signature adds to the zip's name */
	public static final String SIGNATURE_SUFFIX = ".asc";

	private PluginZipTrust()
	{
	}

	/**
	 * The detached signature that belongs to a zip: its name with {@code .asc}
	 *
	 * @param zip
	 *            the plugin zip
	 * @return the path the signature is expected at, which may not exist
	 */
	public static Path signatureOf(final Path zip)
	{
		return zip.resolveSibling(zip.getFileName() + SIGNATURE_SUFFIX);
	}

	/**
	 * Judges the zip against the trust set
	 *
	 * @param zip
	 *            the plugin zip
	 * @param trust
	 *            the keys that are trusted to sign plugins
	 * @return the verdict, with the zip's SHA-256
	 * @throws IOException
	 *             when the zip is no readable file
	 */
	public static PluginZipVerdict judge(final Path zip, final PluginTrustSet trust)
		throws IOException
	{
		if (!Files.isRegularFile(zip))
		{
			throw new IOException(zip + " is not a file");
		}
		String sha256 = PluginArchives.checksumOf(zip).toLowerCase(Locale.ROOT);
		Path signature = signatureOf(zip);
		if (!Files.isRegularFile(signature))
		{
			return refused(Outcome.NO_SIGNATURE_FILE, zip, sha256, "");
		}
		if (trust.isEmpty())
		{
			return refused(Outcome.CANNOT_BE_CHECKED, zip, sha256, "no key is trusted");
		}
		OpenPgpSignatureCheck check;
		try
		{
			check = verified(zip, signature, trust);
		}
		catch (IOException cannotBeChecked)
		{
			return refused(Outcome.CANNOT_BE_CHECKED, zip, sha256, cannotBeChecked.getMessage());
		}
		return judged(check, zip, sha256, trust);
	}

	private static PluginZipVerdict judged(final OpenPgpSignatureCheck check, final Path zip,
		final String sha256, final PluginTrustSet trust)
	{
		if (!check.valid())
		{
			return new PluginZipVerdict(Outcome.SIGNATURE_NOT_VALID, zip, sha256, check.reason(),
				check.primaryKeyFingerprint(), check.signingKeyFingerprint(), check.userIds());
		}
		if (!trust.pinnedSigningFingerprints().contains(check.signingKeyFingerprint()))
		{
			return new PluginZipVerdict(Outcome.SIGNING_KEY_NOT_PINNED, zip, sha256,
				"the signature is valid, but made by the key " + check.signingKeyFingerprint()
					+ ", which is not the pinned signing key",
				check.primaryKeyFingerprint(), check.signingKeyFingerprint(), check.userIds());
		}
		return new PluginZipVerdict(Outcome.SIGNED_BY_TRUSTED_KEY, zip, sha256, "",
			check.primaryKeyFingerprint(), check.signingKeyFingerprint(), check.userIds());
	}

	private static PluginZipVerdict refused(final Outcome outcome, final Path zip,
		final String sha256, final String reason)
	{
		return new PluginZipVerdict(outcome, zip, sha256, reason, "", "", List.of());
	}

	/**
	 * The library's answer for the zip against the certificates of the trust set, which are written
	 * to a key file of their own for the call because the library reads keys from a file
	 */
	private static OpenPgpSignatureCheck verified(final Path zip, final Path signature,
		final PluginTrustSet trust) throws IOException
	{
		Path keyFile = Files.createTempFile("plugin-trust-", ".asc");
		try
		{
			String certificates = String.join("\n",
				trust.keys().stream().map(PluginTrustSet.Key::armoredCertificate).toList());
			Files.writeString(keyFile, certificates + "\n", StandardCharsets.UTF_8);
			return OpenPgpSignatures.verifyDetached(zip, signature, keyFile);
		}
		finally
		{
			Files.deleteIfExists(keyFile);
		}
	}
}
