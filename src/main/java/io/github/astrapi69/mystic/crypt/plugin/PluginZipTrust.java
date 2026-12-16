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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureKind;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipVerdict.Outcome;

/**
 * Judges a plugin zip by its detached OpenPGP signature {@code <zip>.asc} beside it, against a
 * {@link PluginTrustSet} the caller hands in (#1093, the decision of 2026-12-10 in
 * {@code docs/decisions/plugin-api-and-zip-trust-2026-11-20.md}).
 * <p>
 * Whether a signature is valid is mystic-crypt's judgement ({@link OpenPgpSignatures}, Bouncy
 * Castle underneath); this class adds the pin of one signing key per trusted certificate, the zip's
 * SHA-256 and the names of the cases. Each entry of the trust set is checked on its own, against
 * its own certificate alone: a pin counts only for the certificate it stands beside, and a zip with
 * several signatures is trusted when one of them is by the pinned key of an entry. It fails closed:
 * a missing, empty, corrupt or invalid signature, an empty trust set and a key that is not pinned
 * each give a verdict that is not {@linkplain PluginZipVerdict#trusted() trusted}, never an
 * exception to be read as "nothing found". Only a zip that cannot be read at all throws, since
 * there is nothing to judge then.
 * <p>
 * Two limits. The library answers with the first valid signature it finds for one certificate, so
 * of two signatures by two subkeys of the same certificate, one that is not pinned before the
 * pinned one makes the zip not pinned: a refusal, never a wrongful trust. And the zip is read once
 * for its SHA-256 and once per entry for its signature, so a verdict holds for the file as it was
 * read: the start check therefore judges and unpacks one private copy of the zip, and a process
 * with the user's rights that changes the plugins directory after the unpacking is outside what
 * this check defends, as the decision record states.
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
	 * @throws IllegalArgumentException
	 *             when the path names no file, as a root does
	 */
	public static Path signatureOf(final Path zip)
	{
		Path name = zip.getFileName();
		if (name == null)
		{
			throw new IllegalArgumentException(
				zip + " names no file, so no signature lies beside it");
		}
		return zip.resolveSibling(name + SIGNATURE_SUFFIX);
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
		List<AnswerOfOneKey> answers = new ArrayList<>();
		for (PluginTrustSet.Key key : trust.keys())
		{
			AnswerOfOneKey answer = answerOf(zip, signature, key);
			if (answer.isPinned())
			{
				return signedBy(Outcome.SIGNED_BY_TRUSTED_KEY, answer.check(), zip, sha256, "");
			}
			answers.add(answer);
		}
		return judged(answers, zip, sha256);
	}

	/**
	 * The verdict over the answers of all entries when none is pinned: the most telling answer
	 * decides, as {@link AnswerOfOneKey#rank()} orders them, the first entry among equals
	 */
	private static PluginZipVerdict judged(final List<AnswerOfOneKey> answers, final Path zip,
		final String sha256)
	{
		AnswerOfOneKey telling = answers.stream()
			.sorted(Comparator.comparingInt(AnswerOfOneKey::rank)).findFirst().orElseThrow();
		OpenPgpSignatureCheck check = telling.check();
		if (check == null)
		{
			return refused(Outcome.CANNOT_BE_CHECKED, zip, sha256, telling.cannotBeChecked());
		}
		if (check.valid())
		{
			return signedBy(Outcome.SIGNING_KEY_NOT_PINNED, check, zip, sha256,
				"the signature is valid, but made by the key " + check.signingKeyFingerprint()
					+ ", which is not the pinned signing key");
		}
		return refused(Outcome.SIGNATURE_NOT_VALID, zip, sha256, check.reason());
	}

	/** A verdict that names the signer, which only a signature that verified may do */
	private static PluginZipVerdict signedBy(final Outcome outcome,
		final OpenPgpSignatureCheck check, final Path zip, final String sha256, final String reason)
	{
		return new PluginZipVerdict(outcome, zip, sha256, reason, check.primaryKeyFingerprint(),
			check.signingKeyFingerprint(), check.userIds());
	}

	private static PluginZipVerdict refused(final Outcome outcome, final Path zip,
		final String sha256, final String reason)
	{
		return new PluginZipVerdict(outcome, zip, sha256, reason, "", "", List.of());
	}

	private static AnswerOfOneKey answerOf(final Path zip, final Path signature,
		final PluginTrustSet.Key key)
	{
		try
		{
			return new AnswerOfOneKey(key, onlyBinary(verifiedAgainst(zip, signature, key)), "");
		}
		catch (IOException cannotBeChecked)
		{
			return new AnswerOfOneKey(key, null, Objects.toString(cannotBeChecked.getMessage(),
				cannotBeChecked.getClass().getSimpleName()));
		}
	}

	/**
	 * The answer with a valid signature that is not a binary one made invalid: a text signature
	 * covers the text and not its line endings, so it vouches for a file only up to them, and a zip
	 * is bytes
	 */
	private static OpenPgpSignatureCheck onlyBinary(final OpenPgpSignatureCheck check)
	{
		if (!check.valid() || check.kind() == OpenPgpSignatureKind.BINARY)
		{
			return check;
		}
		return new OpenPgpSignatureCheck(false,
			"the signature is " + check.kind().inWords() + ", and only a binary signature "
				+ "vouches for the bytes of a zip",
			check.kind(), check.primaryKeyFingerprint(), check.signingKeyFingerprint(),
			check.userIds(), check.created());
	}

	/**
	 * The library's answer for the zip against the certificate of one entry alone, written to a key
	 * file of its own for the call because the library reads keys from a file. A message that names
	 * that file names the certificate instead: the file is gone when the reason is read
	 */
	private static OpenPgpSignatureCheck verifiedAgainst(final Path zip, final Path signature,
		final PluginTrustSet.Key key) throws IOException
	{
		Path keyFile = Files.createTempFile("plugin-trust-", ".asc");
		try
		{
			Files.writeString(keyFile, key.armoredCertificate() + "\n", StandardCharsets.UTF_8);
			return OpenPgpSignatures.verifyDetached(zip, signature, keyFile);
		}
		catch (IOException cannotBeChecked)
		{
			String message = Objects.toString(cannotBeChecked.getMessage(),
				cannotBeChecked.getClass().getSimpleName());
			throw new IOException(message.replace(keyFile.toString(), "the trusted certificate"),
				cannotBeChecked);
		}
		finally
		{
			Files.deleteIfExists(keyFile);
		}
	}

	/**
	 * The answer for one entry of the trust set
	 *
	 * @param key
	 *            the entry
	 * @param check
	 *            the library's check against the entry's certificate, null when it could not be
	 *            made
	 * @param cannotBeChecked
	 *            why the check could not be made, empty when it was
	 */
	private record AnswerOfOneKey(PluginTrustSet.Key key, OpenPgpSignatureCheck check,
		String cannotBeChecked) {

		/** Whether the signature is valid and made by the key pinned beside this certificate */
		boolean isPinned()
		{
			return check != null && check.valid()
				&& check.signingKeyFingerprint().equals(key.signingKeyFingerprint());
		}

		/**
		 * How telling the answer is when no entry is pinned, the lowest the most: 0 a valid
		 * signature by a key that is not pinned, 1 a signature by a key of this certificate that
		 * does not verify, 2 a check that could not be made, 3 a signature by none of its keys
		 */
		int rank()
		{
			if (check == null)
			{
				return 2;
			}
			if (check.valid())
			{
				return 0;
			}
			return check.primaryKeyFingerprint().isEmpty() ? 3 : 1;
		}
	}
}
