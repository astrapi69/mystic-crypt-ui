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
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.GnuPgProgram.ImportAnswer;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Hands a file to gpg (#642): gpg itself writes into its home, this application never does. The
 * file goes into an empty home first, so that the user reads what it holds and what would change
 * before anything does, and the home is compared with what it was afterwards
 */
final class GnuPgImporting
{

	/**
	 * Asks the user whether gpg may take the file
	 */
	@FunctionalInterface
	interface Consent
	{

		/**
		 * Asks, off the event dispatch thread
		 *
		 * @param proposal
		 *            what the file holds and where it goes
		 * @return true only when the user said so
		 * @throws IOException
		 *             if nobody could be asked
		 */
		boolean givenFor(ImportProposal proposal) throws IOException;
	}

	private GnuPgImporting()
	{
	}

	/**
	 * What the window holds as a task
	 *
	 * @param model
	 *            what the window holds
	 * @return the task
	 * @throws IllegalArgumentException
	 *             when something is missing or cannot be, with a message that says so
	 */
	static ImportTask taskFor(final GnuPgImportPanelModel model)
	{
		Path file = KeyFiles.existing(model.getKeyFile(), ReleaseKeyMessages
			.getString("releasekey.import.refusal.file", "choose the file gpg is to take"));
		return new ImportTask(
			ReleaseKeySettingsContribution.homeOf(model.getGnuPgHomePath()).toAbsolutePath(), file);
	}

	/**
	 * Lets gpg take the file, once the user saw what it holds
	 *
	 * @param task
	 *            the file and the home
	 * @param gnuPg
	 *            the gpg of this computer
	 * @param consent
	 *            asks the user
	 * @return what the window says
	 * @throws IOException
	 *             if a home could not be read, or gpg does not end
	 */
	static KeyReport importFile(final ImportTask task, final GnuPgProgram gnuPg,
		final Consent consent) throws IOException
	{
		List<KeyRingState> before = GnuPgHome.read(task.home());
		Optional<ImportAnswer> tried;
		List<KeyRingState> held;
		try (TrialHome trial = TrialHome.create(gnuPg))
		{
			tried = trial.importKeys(task.file());
			held = trial.keys();
		}
		if (tried.isEmpty())
		{
			return notImported(ReleaseKeyMessages.getString("releasekey.import.refusal.no.gpg",
				"gpg is not on this computer"));
		}
		if (held.isEmpty())
		{
			return notImported(whyNothingIsTaken(tried.get()));
		}
		if (!consent.givenFor(new ImportProposal(task, held, KeyChanges.between(before, held))))
		{
			return notImported(ReleaseKeyMessages.getString("releasekey.import.cancelled",
				"the import was cancelled"));
		}
		return imported(task, gnuPg, before);
	}

	private static String whyNothingIsTaken(final ImportAnswer answer)
	{
		return ReleaseKeyMessages.getString("releasekey.import.refusal.no.key",
			"The file holds no key. A revocation certificate is not imported here: it ends the "
				+ "key for good.")
			+ "\n" + saidByGnuPg(answer);
	}

	private static KeyReport imported(final ImportTask task, final GnuPgProgram gnuPg,
		final List<KeyRingState> before) throws IOException
	{
		Optional<ImportAnswer> answer = gnuPg.importInto(task.home(), task.file());
		if (answer.isEmpty())
		{
			return notImported(ReleaseKeyMessages.getString("releasekey.import.refusal.no.gpg",
				"gpg is not on this computer"));
		}
		String changes = KeyChanges.between(before, GnuPgHome.read(task.home())).stream()
			.filter(KeyChange::changed).map(KeyChanges::lineOf).collect(Collectors.joining("\n"));
		return answer.get().taken()
			? new KeyReport(true,
				String.format(
					ReleaseKeyMessages.getString("releasekey.import.result.imported",
						"gpg took the file into %s"),
					PrintableText.neutralize(task.home().toString())),
				changes.isEmpty() ? nothingNew() : changes)
			: new KeyReport(false,
				ReleaseKeyMessages.getString("releasekey.import.result.trouble",
					"gpg did not take the whole file"),
				(changes.isEmpty()
					? ReleaseKeyMessages.getString("releasekey.import.result.none.changed",
						"No key changed.")
					: changes) + "\n" + saidByGnuPg(answer.get()));
	}

	private static String nothingNew()
	{
		return ReleaseKeyMessages.getString("releasekey.import.result.nothing.new",
			"No key changed: the home had each of them, with the same secret part, expiry and "
				+ "revocation. gpg does not replace a secret part it has, so its passphrase "
				+ "is the one it was.");
	}

	private static String saidByGnuPg(final ImportAnswer answer)
	{
		return String.format(
			ReleaseKeyMessages.getString("releasekey.import.gpg.said", "gpg said: %s"),
			KeyAnswerText.printable(answer.said()));
	}

	/**
	 * The report of a file gpg did not get
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport notImported(final String details)
	{
		return new KeyReport(false, ReleaseKeyMessages
			.getString("releasekey.import.result.not.imported", "Nothing was imported"), details);
	}
}
