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
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.GnuPgProgram.ImportAnswer;

/**
 * Tries a copy of secret keys once it is written, since a copy nobody tried is found to be no copy
 * on the day it is needed: every key of it that can sign signs a probe with the passphrase of the
 * copy, and gpg takes it into a GnuPG home made for the trial, where exactly the copied keys then
 * have to have their secret part. The home is deleted again
 */
final class CopyTrial
{

	/**
	 * Lets a key sign a probe, {@code OpenPgpKeyMaintenance::tryToSign} in the application
	 */
	@FunctionalInterface
	interface ProbeSigner
	{

		/**
		 * Signs a probe with a key of a file
		 *
		 * @param secretKeyFile
		 *            the file
		 * @param fingerprint
		 *            the key
		 * @param passphrase
		 *            the passphrase of the key, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the process that signs could not be started or talked to
		 */
		OpenPgpKeyMaintenanceAnswer sign(Path secretKeyFile, String fingerprint, char[] passphrase)
			throws IOException;
	}

	/**
	 * How a trial went
	 *
	 * @param passed
	 *            whether nothing spoke against the copy
	 * @param lines
	 *            what was tried and what came of it
	 */
	record TrialResult(boolean passed, List<String> lines) {
	}

	private final ProbeSigner signer;

	private final GnuPgProgram gnuPg;

	/**
	 * A trial
	 *
	 * @param signer
	 *            lets a key sign a probe
	 * @param gnuPg
	 *            the gpg of this computer
	 */
	CopyTrial(final ProbeSigner signer, final GnuPgProgram gnuPg)
	{
		this.signer = signer;
		this.gnuPg = gnuPg;
	}

	/**
	 * Tries a copy
	 *
	 * @param copy
	 *            the file with the copied keys
	 * @param keys
	 *            the keys that were copied
	 * @param passphrase
	 *            the passphrase of the copy, which is not overwritten here
	 * @return how it went
	 */
	TrialResult of(final Path copy, final List<SecretKeyInFile> keys, final char[] passphrase)
	{
		List<String> lines = new ArrayList<>();
		boolean passed = true;
		for (SecretKeyInFile key : keys)
		{
			if (key.signs())
			{
				passed &= signsAProbe(copy, key, passphrase, lines);
			}
		}
		passed &= isTakenByGnuPg(copy, keys, lines);
		return new TrialResult(passed, lines);
	}

	private boolean signsAProbe(final Path copy, final SecretKeyInFile key, final char[] passphrase,
		final List<String> lines)
	{
		String name = KeyRows.grouped(key.fingerprint());
		String reason;
		try
		{
			OpenPgpKeyMaintenanceAnswer answer = signer.sign(copy, key.fingerprint(),
				passphrase.clone());
			if (answer.outcome() == Outcome.DONE)
			{
				lines.add(String.format(ReleaseKeyMessages.getString("releasekey.copy.trial.signed",
					"%s signed a probe with the passphrase of the copy"), name));
				return true;
			}
			reason = KeyAnswerText.whyNot(answer);
		}
		catch (IOException failure)
		{
			reason = KeyAnswerText.reasonOf(failure);
		}
		lines.add(String.format(ReleaseKeyMessages.getString("releasekey.copy.trial.did.not.sign",
			"%s did not sign a probe: %s"), name, reason));
		return false;
	}

	private boolean isTakenByGnuPg(final Path copy, final List<SecretKeyInFile> keys,
		final List<String> lines)
	{
		try
		{
			Path home = Files.createTempDirectory("release-key-trial-");
			try
			{
				return isTakenInto(home, copy, keys, lines);
			}
			finally
			{
				stopAndDelete(home);
			}
		}
		catch (IOException failure)
		{
			lines.add(notTaken(KeyAnswerText.reasonOf(failure)));
			return false;
		}
	}

	private boolean isTakenInto(final Path home, final Path copy, final List<SecretKeyInFile> keys,
		final List<String> lines) throws IOException
	{
		Optional<ImportAnswer> answer = gnuPg.importInto(home, copy);
		if (answer.isEmpty())
		{
			lines.add(ReleaseKeyMessages.getString("releasekey.copy.trial.no.gpg",
				"gpg is not on this computer, so whether it takes the copy was not tried"));
			return true;
		}
		if (!answer.get().taken())
		{
			lines.add(notTaken(KeyAnswerText.printable(answer.get().said())));
			return false;
		}
		Set<String> copied = keys.stream().map(SecretKeyInFile::fingerprint)
			.collect(Collectors.toSet());
		Set<String> arrived = GnuPgHome.read(home).stream().flatMap(ring -> ring.keys().stream())
			.filter(key -> key.secret() == SecretPart.HERE).map(KeyState::fingerprint)
			.collect(Collectors.toSet());
		if (!arrived.equals(copied))
		{
			lines.add(notTaken(String.format(
				ReleaseKeyMessages.getString("releasekey.copy.trial.other.keys",
					"the secret parts of %s arrived"),
				arrived.isEmpty()
					? ReleaseKeyMessages.getString("releasekey.copy.trial.no.key", "no key")
					: arrived.stream().sorted().map(KeyRows::grouped)
						.collect(Collectors.joining(", ")))));
			return false;
		}
		lines.add(String.format(
			ReleaseKeyMessages.getString("releasekey.copy.trial.taken",
				"gpg took the copy into an empty keyring, with the secret part of %d key(s)"),
			arrived.size()));
		return true;
	}

	private static String notTaken(final String reason)
	{
		return String.format(ReleaseKeyMessages.getString("releasekey.copy.trial.not.taken",
			"The import into an empty keyring by gpg failed: %s"), reason);
	}

	private void stopAndDelete(final Path home) throws IOException
	{
		try
		{
			gnuPg.stopTheAgentOf(home);
		}
		finally
		{
			delete(home);
		}
	}

	/** Deletes the home with what is in it; the agent removes its sockets itself meanwhile */
	private static void delete(final Path home) throws IOException
	{
		Files.walkFileTree(home, new SimpleFileVisitor<Path>()
		{

			@Override
			public FileVisitResult visitFile(final Path file, final BasicFileAttributes attributes)
				throws IOException
			{
				Files.deleteIfExists(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(final Path file, final IOException failure)
				throws IOException
			{
				if (failure instanceof NoSuchFileException)
				{
					return FileVisitResult.CONTINUE;
				}
				throw failure;
			}

			@Override
			public FileVisitResult postVisitDirectory(final Path directory,
				final IOException failure) throws IOException
			{
				Files.delete(directory);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
