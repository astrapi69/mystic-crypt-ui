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
package io.github.astrapi69.mystic.crypt.keepass;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.linguafranca.pwdb.format.KdbxCredentials;

import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;

/**
 * Why an import of a KeePass file was refused, as far as it can be told: the classification that
 * the words of the dialog and the log record follow. It has no Swing type, and it holds no text of
 * an exception - the message of an exception can hold the text of a vault - only what the file says
 * in its unencrypted outer header, and the name of an element of the KDBX schema
 *
 * @param kind
 *            the cause
 * @param detail
 *            what the words name: the algorithm of an unsupported key derivation function or
 *            cipher, the element this version cannot read; empty for every other kind
 */
public record KeePassImportCause(Kind kind, String detail) {

	/** The kinds of cause an import is refused with */
	public enum Kind
	{
		/** the library read the file, and this application's conversion of it failed */
		CONVERSION_FAILED,
		/** a KDBX 3.1 file with a protected attachment, which the import cannot read yet */
		PROTECTED_ATTACHMENTS,
		/** a key derivation function this version cannot read */
		UNSUPPORTED_KEY_DERIVATION,
		/** a cipher this version cannot read */
		UNSUPPORTED_CIPHER,
		/** an element of the file's XML this version cannot read */
		UNSUPPORTED_ELEMENT,
		/** the password or the key file is wrong */
		WRONG_CREDENTIALS,
		/** anything else: unreadable, damaged, or not a KeePass file */
		UNKNOWN
	}

	/** The key derivation functions the library reads: AES-KDF and Argon2d */
	private static final Set<UUID> KEY_DERIVATIONS_READ = Set.of(KdbxOuterHeader.AES_KDF,
		UUID.fromString("EF636DDF-8C29-444B-91F7-A9A403E30A0C"));

	/** The ciphers the library reads: AES-256 and ChaCha20 */
	private static final Set<UUID> CIPHERS_READ = Set.of(
		UUID.fromString("31C1F2E6-BF71-4350-BE58-05216AFC5AFF"),
		UUID.fromString("D6038A2B-8B6F-4CB5-A524-339A31DBB59A"));

	private static final UUID ARGON2ID = UUID.fromString("9E298B19-56DB-4773-B23D-FC3EC6F0A1E6");

	private static final UUID AES_KDF_UUID_7C02BB82 = UUID
		.fromString("7C02BB82-79A7-4AC0-927D-114A00648238");

	private static final UUID TWOFISH = UUID.fromString("AD68F29F-576F-4BB9-A36A-D47AF965346C");

	/**
	 * The texts of the library for a wrong password or key file, in KDBX 4 and in KDBX 3.1
	 * (KeePassJava2 3.1.0, {@code KdbxHeader} and {@code KdbxSerializer}). The library has no
	 * exception type for it, so the texts are matched, and {@code KeePassImportRefusalCauseTest}
	 * pins them against the library
	 */
	private static final String[] WRONG_CREDENTIALS_TEXTS = { "Header HMAC does not match",
			"Inconsistent stream start bytes" };

	/** An element name is a name of the KDBX schema; nothing else is shown */
	private static final Pattern SCHEMA_NAME = Pattern.compile("[\\p{L}\\p{N}_.:-]{1,64}");

	private static final String SHOWN_INSTEAD = "?";

	private static final int LONGEST_NAME = 64;

	/**
	 * Classifies a refusal
	 *
	 * @param file
	 *            the KeePass file that was to be imported
	 * @param credentials
	 *            the credentials it was to be opened with, or null when they could not be made
	 * @param refusal
	 *            what the import failed with; its text is never read
	 * @return the cause
	 */
	public static KeePassImportCause of(final File file, final KdbxCredentials credentials,
		final Throwable refusal)
	{
		if (causeChain(refusal).stream()
			.anyMatch(KeePassConversionFailedException.class::isInstance))
		{
			return new KeePassImportCause(Kind.CONVERSION_FAILED, "");
		}
		if (credentials != null && Kdbx31ProtectedAttachments.in(file, credentials))
		{
			return new KeePassImportCause(Kind.PROTECTED_ATTACHMENTS, "");
		}
		Optional<KeePassImportCause> algorithm = unsupportedAlgorithm(file);
		if (algorithm.isPresent())
		{
			return algorithm.get();
		}
		return ofTheRefusal(refusal);
	}

	private static KeePassImportCause ofTheRefusal(final Throwable refusal)
	{
		for (Throwable each : causeChain(refusal))
		{
			if (each instanceof UnrecognizedPropertyException unrecognized)
			{
				return new KeePassImportCause(Kind.UNSUPPORTED_ELEMENT,
					schemaName(unrecognized.getPropertyName()));
			}
			if (each.getClass() == IllegalStateException.class && saysTheCredentialsAreWrong(each))
			{
				return new KeePassImportCause(Kind.WRONG_CREDENTIALS, "");
			}
		}
		return new KeePassImportCause(Kind.UNKNOWN, "");
	}

	private static boolean saysTheCredentialsAreWrong(final Throwable refusal)
	{
		String text = refusal.getMessage();
		if (text == null)
		{
			return false;
		}
		for (String known : WRONG_CREDENTIALS_TEXTS)
		{
			if (text.startsWith(known))
			{
				return true;
			}
		}
		return false;
	}

	private static Optional<KeePassImportCause> unsupportedAlgorithm(final File file)
	{
		Optional<KdbxOuterHeader> header = KdbxOuterHeader.read(file);
		if (header.isEmpty())
		{
			return Optional.empty();
		}
		Optional<UUID> keyDerivation = header.get().keyDerivation()
			.filter(uuid -> !KEY_DERIVATIONS_READ.contains(uuid));
		if (keyDerivation.isPresent())
		{
			return Optional.of(new KeePassImportCause(Kind.UNSUPPORTED_KEY_DERIVATION,
				nameOfKeyDerivation(keyDerivation.get())));
		}
		return header.get().cipher().filter(uuid -> !CIPHERS_READ.contains(uuid))
			.map(uuid -> new KeePassImportCause(Kind.UNSUPPORTED_CIPHER, nameOfCipher(uuid)));
	}

	private static String nameOfKeyDerivation(final UUID uuid)
	{
		if (ARGON2ID.equals(uuid))
		{
			return "Argon2id";
		}
		if (AES_KDF_UUID_7C02BB82.equals(uuid))
		{
			return "AES-KDF with the UUID " + uuid;
		}
		return uuid.toString();
	}

	private static String nameOfCipher(final UUID uuid)
	{
		return TWOFISH.equals(uuid) ? "Twofish" : uuid.toString();
	}

	/** The element name when it is a name of the schema; otherwise the part that is, cut short */
	private static String schemaName(final String name)
	{
		if (name == null)
		{
			return SHOWN_INSTEAD;
		}
		if (SCHEMA_NAME.matcher(name).matches())
		{
			return name;
		}
		String cut = name.length() > LONGEST_NAME ? name.substring(0, LONGEST_NAME) : name;
		return cut.replaceAll("[^\\p{L}\\p{N}_.:-]", SHOWN_INSTEAD);
	}

	/**
	 * The refusal and its causes, outermost first, each once
	 *
	 * @param refusal
	 *            the refusal
	 * @return the chain of exceptions
	 */
	static List<Throwable> causeChain(final Throwable refusal)
	{
		Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		List<Throwable> chain = new ArrayList<>();
		for (Throwable each = refusal; each != null && seen.add(each); each = each.getCause())
		{
			chain.add(each);
		}
		return chain;
	}
}
