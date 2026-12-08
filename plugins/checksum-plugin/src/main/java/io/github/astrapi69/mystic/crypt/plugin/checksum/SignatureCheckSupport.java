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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.regex.Pattern;

import org.bouncycastle.openpgp.PGPObjectFactory;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.operator.bc.BcKeyFingerprintCalculator;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureKind;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.plugin.checksum.SignatureCheckAnswer.ExpectedFingerprint;

/**
 * Checks a detached OpenPGP signature over a file, as a release is published with one (#1257).
 * <p>
 * Whether the signature is valid is mystic-crypt's judgement ({@link OpenPgpSignatures}); this
 * class adds what the window needs around it: it names what the user has not chosen yet, takes the
 * signature beside the file when none is chosen, refuses a secret key with a reason, and compares
 * the key that signed with a fingerprint the user expects. No Swing type appears here.
 * <p>
 * A valid signature says the file was signed by one of the given keys. Whether a key belongs to
 * whom it names is not something a signature can say; the fingerprint the signer published is what
 * answers that, which is why the answer compares one.
 */
public final class SignatureCheckSupport
{

	/** The first line gpg writes for an exported secret key in its armor */
	private static final String ARMORED_SECRET_KEY = "-----BEGIN PGP PRIVATE KEY BLOCK-----";

	/**
	 * The largest key file mystic-crypt reads (its private limit in {@link OpenPgpSignatures}, 32
	 * MiB); a larger one is refused there with its size, so it is not read here either
	 */
	private static final long LARGEST_KEY_FILE = 32L * 1024 * 1024;

	/** A full fingerprint: 40 hexadecimal digits for a version 4 key, 64 for a version 6 key */
	private static final Pattern FULL_FINGERPRINT = Pattern.compile("[0-9A-F]{40}|[0-9A-F]{64}");

	/** Every character a text component or a terminal acts on instead of showing it */
	private static final Pattern UNPRINTABLE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");

	/** Four digits and the place after them, unless the fingerprint ends there */
	private static final Pattern GROUP_OF_FOUR = Pattern.compile("(.{4})(?!$)");

	private SignatureCheckSupport()
	{
	}

	/**
	 * Checks the signature over the file against the given keys and compares the key that made it
	 * with the expected fingerprint
	 *
	 * @param file
	 *            the path of the file that was signed
	 * @param signature
	 *            the path of the signature; blank for the one beside the file
	 * @param keys
	 *            the path of the signer's public key, or of a KEYS file with several
	 * @param expectedFingerprint
	 *            the fingerprint the signer published, as the user typed it; blank for none
	 * @return the library's answer, the comparison and the signature that was checked
	 * @throws IllegalArgumentException
	 *             when something is not chosen, the expected fingerprint is not a full one or the
	 *             key file holds a secret key, each with a message that says so
	 * @throws IOException
	 *             when a file cannot be read or holds no signature or key, with the library's
	 *             message
	 */
	public static SignatureCheckAnswer check(final String file, final String signature,
		final String keys, final String expectedFingerprint) throws IOException
	{
		String expected = normalizedFingerprint(expectedFingerprint);
		Path signedFile = chosen(file, ChecksumMessages.getString("checksum.signature.refusal.file",
			"choose the file that was signed"));
		Path signatureFile = signatureFor(signedFile, signature);
		Path keyFile = chosen(keys, ChecksumMessages.getString("checksum.signature.refusal.keys",
			"choose the public key of the signer, or a KEYS file"));
		refuseASecretKey(keyFile);
		OpenPgpSignatureCheck check = OpenPgpSignatures.verifyDetached(signedFile, signatureFile,
			keyFile);
		return new SignatureCheckAnswer(check, compared(check, expected), signatureFile);
	}

	/**
	 * The detached signature published beside a file: its name with {@code .asc}, else with
	 * {@code .sig}, as gpg writes the one or the other
	 *
	 * @param file
	 *            the file that was signed
	 * @return the signature beside it, or null when there is none
	 */
	public static Path signatureBeside(final Path file)
	{
		for (String extension : new String[] { ".asc", ".sig" })
		{
			Path beside = file.resolveSibling(file.getFileName() + extension);
			if (Files.isRegularFile(beside))
			{
				return beside;
			}
		}
		return null;
	}

	/**
	 * The fingerprint as the user typed it, in the form the library gives one: without spaces,
	 * without {@code 0x}, in upper case
	 *
	 * @param typed
	 *            what the user typed, may be blank
	 * @return the fingerprint, or empty when nothing was typed
	 * @throws IllegalArgumentException
	 *             when it is not a full fingerprint; a key ID is too short to name a key
	 */
	public static String normalizedFingerprint(final String typed)
	{
		if (typed == null || typed.isBlank())
		{
			return "";
		}
		String digits = typed.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
		digits = digits.startsWith("0X") ? digits.substring(2) : digits;
		if (!FULL_FINGERPRINT.matcher(digits).matches())
		{
			throw new IllegalArgumentException(ChecksumMessages.getString(
				"checksum.signature.refusal.fingerprint",
				"the expected fingerprint is not a full one: it has 40 or 64 hexadecimal digits, "
					+ "spaces allowed; a key ID is too short to name a key"));
		}
		return digits;
	}

	/**
	 * The fingerprint in groups of four digits, as gpg shows one, so that it can be compared with a
	 * published one group by group
	 *
	 * @param fingerprint
	 *            the fingerprint as the library gives it
	 * @return the grouped fingerprint
	 */
	public static String grouped(final String fingerprint)
	{
		return GROUP_OF_FOUR.matcher(fingerprint).replaceAll("$1 ");
	}

	/**
	 * The text on one line, with {@code ?} for every character a text component or a terminal would
	 * act on instead of showing it: control characters, format characters such as the direction
	 * overrides, and the line and paragraph separators. A user ID is chosen by whoever made the
	 * key, and must not start a line that looks like one the window wrote, nor turn its text
	 * around.
	 * <p>
	 * The same replacement as mystic-crypt's command line ({@code CliSupport.printable}), which is
	 * not public; written here a second time until the library offers it (mystic-crypt#402).
	 *
	 * @param text
	 *            the text, from a key or from the library
	 * @return the text on one line
	 */
	public static String printable(final String text)
	{
		return UNPRINTABLE.matcher(String.valueOf(text)).replaceAll("?");
	}

	/**
	 * What a signature covers, in the words of the window's language; in English the library's own
	 *
	 * @param kind
	 *            the kind the library found
	 * @return the kind in a few words
	 */
	public static String inWords(final OpenPgpSignatureKind kind)
	{
		return switch (kind)
		{
			case BINARY -> ChecksumMessages.getString("checksum.signature.kind.binary",
				kind.inWords());
			case TEXT -> ChecksumMessages.getString("checksum.signature.kind.text", kind.inWords());
			case NOT_OVER_A_FILE -> ChecksumMessages
				.getString("checksum.signature.kind.not.over.a.file", kind.inWords());
		};
	}

	/**
	 * The signature to check: the chosen one, else the one beside the file
	 *
	 * @param signedFile
	 *            the file that was signed
	 * @param signature
	 *            the chosen signature, may be blank
	 * @return the signature to check
	 */
	private static Path signatureFor(final Path signedFile, final String signature)
	{
		if (signature != null && !signature.isBlank())
		{
			return Path.of(signature.trim());
		}
		Path beside = signatureBeside(signedFile);
		if (beside == null)
		{
			throw new IllegalArgumentException(
				ChecksumMessages.getString("checksum.signature.refusal.signature",
					"choose the signature: there is no .asc or .sig beside the file"));
		}
		return beside;
	}

	/**
	 * The path the user chose, or a refusal that names what to choose
	 *
	 * @param path
	 *            the path as typed or chosen
	 * @param notChosen
	 *            what to say when it is blank
	 * @return the path
	 */
	private static Path chosen(final String path, final String notChosen)
	{
		if (path == null || path.isBlank())
		{
			throw new IllegalArgumentException(notChosen);
		}
		return Path.of(path.trim());
	}

	/**
	 * Refuses a key file that holds a secret key. mystic-crypt refuses it too, but says only that
	 * the file holds no public key it can read (measured with 13.14 in the first run of the tests,
	 * gradle.yml 48033005590); the user who chose their own secret key needs to hear that a check
	 * needs the public key only
	 *
	 * @param keys
	 *            the key file
	 * @throws IOException
	 *             when the file cannot be read
	 */
	private static void refuseASecretKey(final Path keys) throws IOException
	{
		if (holdsASecretKey(keys))
		{
			throw new IllegalArgumentException(MessageFormat
				.format(ChecksumMessages.getString("checksum.signature.refusal.secret.key",
					"{0} holds a secret key; a check needs only the public key of the signer, "
						+ "choose that one"),
					keys.toString()));
		}
	}

	private static boolean holdsASecretKey(final Path keys) throws IOException
	{
		if (!Files.isRegularFile(keys) || Files.size(keys) > LARGEST_KEY_FILE)
		{
			// the library refuses both, with the path and the reason
			return false;
		}
		byte[] content = Files.readAllBytes(keys);
		return new String(content, StandardCharsets.ISO_8859_1).contains(ARMORED_SECRET_KEY)
			|| startsWithABinarySecretKey(content);
	}

	/**
	 * Whether the content is a binary key ring whose first key ring is a secret one, as gpg
	 * {@code --export-secret-keys} writes it without armor
	 *
	 * @param content
	 *            the content of the key file
	 * @return true for a binary secret key ring
	 */
	private static boolean startsWithABinarySecretKey(final byte[] content)
	{
		try
		{
			return new PGPObjectFactory(content, new BcKeyFingerprintCalculator())
				.nextObject() instanceof PGPSecretKeyRing;
		}
		catch (IOException | RuntimeException notBinaryOpenPgp)
		{
			// armored or no OpenPGP at all; the library reads the file next and says what it holds
			return false;
		}
	}

	private static ExpectedFingerprint compared(final OpenPgpSignatureCheck check,
		final String expected)
	{
		if (expected.isEmpty())
		{
			return ExpectedFingerprint.NOT_GIVEN;
		}
		return expected.equals(check.primaryKeyFingerprint())
			|| expected.equals(check.signingKeyFingerprint())
				? ExpectedFingerprint.MATCHES
				: ExpectedFingerprint.DOES_NOT_MATCH;
	}
}
