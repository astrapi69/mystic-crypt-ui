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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.io.OwnersFile;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.CopyTrial.TrialResult;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Copies secret keys of a release key into files of their own (#642): what the window holds becomes
 * a task, and the answer and the trial of the copy become what the window says. What the GnuPG home
 * knows of the keys beside the file, a later expiry for one, goes into the copy too. The file the
 * keys are read from and every GnuPG home stay as they are
 */
final class KeyCopying
{

	/**
	 * Copies the keys, {@code OpenPgpKeyMaintenance::copySecretKeys} in the application
	 */
	@FunctionalInterface
	interface KeyCopier
	{

		/**
		 * Copies the keys as the request says
		 *
		 * @param request
		 *            which keys are copied from which file into which one
		 * @param passphrase
		 *            the passphrase that opens the keys, overwritten before this returns
		 * @param copyPassphrase
		 *            the passphrase that protects the copy, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the process that copies them could not be started or talked to
		 */
		OpenPgpKeyMaintenanceAnswer copy(OpenPgpKeyCopyRequest request, char[] passphrase,
			char[] copyPassphrase) throws IOException;
	}

	/** The name of the copy for a build server, as the release-key steps name it */
	private static final String BUILD_SERVER_COPY = "ci-subkey.asc";

	/** The name of the copy for this computer, as the release-key steps name it */
	private static final String THIS_COMPUTER_COPY = "daily-subkeys.asc";

	private KeyCopying()
	{
	}

	/**
	 * The keys a purpose starts with, of those the file holds the secret part of: all of them for
	 * the offline media, the subkeys for this computer, and the last subkey that signs, which is
	 * the newest one, for a build server
	 *
	 * @param purpose
	 *            what the copy is for
	 * @param keys
	 *            the keys of the file
	 * @return the fingerprints of the proposed keys, in a set of their own that may be changed
	 */
	static Set<String> proposedKeys(final CopyPurpose purpose, final List<SecretKeyInFile> keys)
	{
		List<String> proposed = keys.stream().filter(SecretKeyInFile::secretHere)
			.filter(key -> switch (purpose)
			{
			case OFFLINE_MEDIA -> true;
			case BUILD_SERVER -> isASigningSubkey(key);
			case THIS_COMPUTER -> !key.primary();
			}).map(SecretKeyInFile::fingerprint).toList();
		return new LinkedHashSet<>(purpose == CopyPurpose.BUILD_SERVER && proposed.size() > 1
			? List.of(proposed.getLast())
			: proposed);
	}

	private static boolean isASigningSubkey(final SecretKeyInFile key)
	{
		return !key.primary() && key.signs();
	}

	/**
	 * The file a purpose starts with: one in the working folder of the release-key steps for a
	 * build server and for this computer, and nothing for the offline media, whose folders only the
	 * user knows
	 *
	 * @param purpose
	 *            what the copy is for
	 * @param userHome
	 *            the home of the user
	 * @return the proposal, or empty
	 */
	static String proposedFile(final CopyPurpose purpose, final Path userHome)
	{
		return switch (purpose)
		{
			case OFFLINE_MEDIA -> "";
			case BUILD_SERVER -> inTheHome(userHome, WorkingCopies.BUILD_SERVER_FOLDER,
				BUILD_SERVER_COPY);
			case THIS_COMPUTER -> inTheHome(userHome, WorkingCopies.THIS_COMPUTER_FOLDER,
				THIS_COMPUTER_COPY);
		};
	}

	private static String inTheHome(final Path userHome, final String folder, final String name)
	{
		return userHome.resolve(folder).resolve(name).toAbsolutePath().toString();
	}

	/**
	 * The name a new file is proposed with, one the reader of an offline medium knows a copy by
	 *
	 * @param keys
	 *            the keys that are copied
	 * @return the name
	 */
	static String proposedName(final List<SecretKeyInFile> keys)
	{
		boolean primary = keys.stream().anyMatch(SecretKeyInFile::primary);
		boolean subkeys = keys.stream().anyMatch(key -> !key.primary());
		if (primary && !subkeys)
		{
			return "release-key-primary-secret.asc";
		}
		return primary ? "release-key-secret.asc" : "release-key-signing-secret.asc";
	}

	/**
	 * The keys that are ticked in the window
	 *
	 * @param model
	 *            what the window holds
	 * @return the keys, in the order of the file
	 */
	static List<SecretKeyInFile> chosenKeys(final KeyCopyPanelModel model)
	{
		return model.getKeys().keys().stream()
			.filter(key -> model.getChosen().contains(key.fingerprint())).toList();
	}

	/**
	 * What the window holds as a task, checked before anybody is asked for a passphrase
	 *
	 * @param model
	 *            what the window holds
	 * @param userHome
	 *            the home of the user, whose working folder of the release-key steps is made when
	 *            it is not there
	 * @return the task
	 * @throws IllegalArgumentException
	 *             when something is missing or cannot be, with a message that says so
	 */
	static KeyCopyTask taskFor(final KeyCopyPanelModel model, final Path userHome)
	{
		Path secretKeyFile = KeyFiles.existing(model.getSecretKeyFile(), ReleaseKeyMessages
			.getString("releasekey.copy.refusal.file", "choose the file with the secret keys"));
		if (!model.getSecretKeyFile().equals(model.getReadFile()))
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.copy.refusal.not.read",
					"read the file first: the list shows the keys of another one"));
		}
		List<SecretKeyInFile> keys = chosenKeys(model);
		refuseWhatCannotBeCopied(model.getPurpose(), keys);
		return new KeyCopyTask(model.getPurpose(), secretKeyFile,
			model.getKeys().publicKeys().get(keys.getFirst().primaryKeyFingerprint()), keys,
			copiesOf(model, userHome));
	}

	private static void refuseWhatCannotBeCopied(final CopyPurpose purpose,
		final List<SecretKeyInFile> keys)
	{
		if (keys.isEmpty())
		{
			throw new IllegalArgumentException(ReleaseKeyMessages
				.getString("releasekey.copy.refusal.no.key", "tick at least one key to copy"));
		}
		if (keys.stream().map(SecretKeyInFile::primaryKeyFingerprint).distinct().count() > 1)
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.copy.refusal.two.primary.keys",
					"tick keys of one primary key only: a copy holds no others"));
		}
		if (purpose == CopyPurpose.BUILD_SERVER
			&& (keys.size() > 1 || !isASigningSubkey(keys.getFirst())))
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.copy.refusal.server",
					"a build server gets one subkey that signs, nothing else and never the "
						+ "primary key"));
		}
		if (purpose == CopyPurpose.THIS_COMPUTER
			&& keys.stream().anyMatch(SecretKeyInFile::primary))
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.copy.refusal.computer",
					"a copy for this computer is without the primary key, which stays on the "
						+ "offline media: tick subkeys only"));
		}
	}

	private static List<Path> copiesOf(final KeyCopyPanelModel model, final Path userHome)
	{
		Path first = KeyFiles.unused(model.getFirstCopy(), ReleaseKeyMessages
			.getString("releasekey.copy.refusal.new.file", "choose the new file for the copy"));
		if (model.getPurpose() != CopyPurpose.OFFLINE_MEDIA)
		{
			Path ofTheSteps = Path.of(proposedFile(model.getPurpose(), userHome)).getParent();
			return List.of(first.getParent().equals(ofTheSteps)
				? first
				: KeyFiles.inAFolderThatIsThere(first));
		}
		KeyFiles.inAFolderThatIsThere(first);
		if (model.getSecondCopy().isBlank())
		{
			return List.of(first);
		}
		Path second = KeyFiles.inAFolderThatIsThere(KeyFiles.unused(model.getSecondCopy(), ""));
		if (second.normalize().equals(first.normalize()))
		{
			throw new IllegalArgumentException(ReleaseKeyMessages.getString(
				"releasekey.copy.refusal.same.file", "name two different files, on two media"));
		}
		return List.of(first, second);
	}

	/**
	 * Copies the keys, writes the same copy onto the second medium and tries it
	 *
	 * @param task
	 *            what is copied
	 * @param passphrases
	 *            what opens the keys and what protects the copy, overwritten before this returns
	 * @param copier
	 *            copies the keys
	 * @param trial
	 *            tries the copy
	 * @return what the window says
	 * @throws IOException
	 *             if the folder of the copy could not be made, or the process that copies the keys
	 *             could not be started or talked to
	 */
	static KeyReport copy(final KeyCopyTask task, final CopyPassphrases passphrases,
		final KeyCopier copier, final CopyTrial trial) throws IOException
	{
		char[] forTheTrial = passphrases.ofTheCopy().clone();
		try
		{
			Path first = task.copies().getFirst();
			KeyFiles.makeFolderOf(first);
			OpenPgpKeyMaintenanceAnswer answer = firstCopyOf(task, passphrases, copier);
			if (answer.outcome() != Outcome.DONE)
			{
				return notCopied(KeyAnswerText.whyNot(answer));
			}
			List<String> lines = new ArrayList<>();
			lines.add(KeyAnswerText.printable(answer.detail()));
			if (task.publicKey() != null)
			{
				lines.add(ReleaseKeyMessages.getString("releasekey.copy.public.key",
					"The copy also says what your GnuPG home says of the keys, a later expiry for "
						+ "one"));
			}
			boolean onBoth = isOnTheSecondMedium(task, lines);
			TrialResult tried = trial.of(first, task.keys(), forTheTrial);
			lines.addAll(tried.lines());
			if (tried.passed() && task.purpose() == CopyPurpose.THIS_COMPUTER)
			{
				lines.add(ReleaseKeyMessages.getString("releasekey.copy.next.computer",
					"gpg does not know the copy yet: import the file, then delete it"));
			}
			return new KeyReport(onBoth && tried.passed(), messageFor(task, onBoth, tried.passed()),
				KeyAnswerText.withNotes(String.join("\n", lines), answer.notes()));
		}
		finally
		{
			Arrays.fill(forTheTrial, '\0');
			passphrases.overwrite();
		}
	}

	/** Lets the keys be copied, with the public key in a file for as long as that takes */
	private static OpenPgpKeyMaintenanceAnswer firstCopyOf(final KeyCopyTask task,
		final CopyPassphrases passphrases, final KeyCopier copier) throws IOException
	{
		if (task.publicKey() == null)
		{
			return copier.copy(requestOf(task, null), passphrases.opening(),
				passphrases.ofTheCopy());
		}
		return PublicKeyHandover.inAFile(task.publicKey().getEncoded(),
			certificateFile -> copier.copy(requestOf(task, certificateFile), passphrases.opening(),
				passphrases.ofTheCopy()));
	}

	private static OpenPgpKeyCopyRequest requestOf(final KeyCopyTask task,
		final Path certificateFile)
	{
		return new OpenPgpKeyCopyRequest(task.secretKeyFile(), certificateFile,
			task.keys().stream().map(SecretKeyInFile::fingerprint).toList(),
			task.copies().getFirst());
	}

	/** Writes the bytes of the first copy into the second file, which needs no passphrase */
	private static boolean isOnTheSecondMedium(final KeyCopyTask task, final List<String> lines)
	{
		Path first = task.copies().getFirst();
		if (task.copies().size() == 1)
		{
			if (task.purpose() == CopyPurpose.OFFLINE_MEDIA)
			{
				lines.add(ReleaseKeyMessages.getString("releasekey.copy.one.medium",
					"This is one copy: keep a second one on another medium, in another place"));
			}
			return true;
		}
		Path second = task.copies().getLast();
		try
		{
			OwnersFile.writeNew(second, Files.readAllBytes(first));
			if (Files.mismatch(first, second) == -1)
			{
				lines.add(String.format(ReleaseKeyMessages.getString("releasekey.copy.second",
					"The same copy is in %s"), PrintableText.neutralize(second.toString())));
				return true;
			}
			lines.add(String.format(
				ReleaseKeyMessages.getString("releasekey.copy.second.differs",
					"%s is not the same as the first copy"),
				PrintableText.neutralize(second.toString())));
		}
		catch (IOException failure)
		{
			lines.add(String.format(
				ReleaseKeyMessages.getString("releasekey.copy.second.failed",
					"%s was not written: %s"),
				PrintableText.neutralize(second.toString()), KeyAnswerText.reasonOf(failure)));
		}
		return false;
	}

	private static String messageFor(final KeyCopyTask task, final boolean onBoth,
		final boolean passed)
	{
		if (!passed)
		{
			return ReleaseKeyMessages.getString("releasekey.copy.result.not.passed",
				"The copy was written, but it did not pass its trial, do not rely on it");
		}
		if (!onBoth)
		{
			return ReleaseKeyMessages.getString("releasekey.copy.result.first.only",
				"Only the first copy was written");
		}
		return String.format(
			ReleaseKeyMessages.getString("releasekey.copy.result.copied", "Copied into %s"),
			task.copies().stream().map(copy -> PrintableText.neutralize(copy.toString()))
				.collect(Collectors.joining(", ")));
	}

	/**
	 * The report of a copy that was not written
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport notCopied(final String details)
	{
		return new KeyReport(false,
			ReleaseKeyMessages.getString("releasekey.copy.result.not.copied", "No key was copied"),
			details);
	}
}
