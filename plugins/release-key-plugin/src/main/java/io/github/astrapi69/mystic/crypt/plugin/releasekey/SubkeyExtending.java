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
import java.time.LocalDate;
import java.time.ZoneOffset;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyExtensionRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Gives a subkey of a release key a later expiry (#642): what the window holds becomes a task, and
 * the answer becomes what the window says. The public key with the new expiry goes into a file of
 * its own, which {@code gpg --import} and the key servers take; the file of the primary key and
 * every GnuPG home stay as they are
 */
final class SubkeyExtending
{

	/**
	 * The name the new file is proposed with. The reader of an offline medium knows a public copy
	 * of a release key by it
	 */
	static final String PROPOSED_NAME = "release-key-extended-public.asc";

	/**
	 * Extends the expiry, {@code OpenPgpKeyMaintenance::extendSubkey} in the application
	 */
	@FunctionalInterface
	interface SubkeyExtender
	{

		/**
		 * Extends the expiry as the request says
		 *
		 * @param request
		 *            what is extended
		 * @param passphrase
		 *            the passphrase of the primary key, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the process that extends it could not be started or talked to
		 */
		OpenPgpKeyMaintenanceAnswer extend(OpenPgpSubkeyExtensionRequest request, char[] passphrase)
			throws IOException;
	}

	private SubkeyExtending()
	{
	}

	/**
	 * Where the new file is proposed: beside the file of the primary key
	 *
	 * @param primaryKeyFile
	 *            the file of the primary key, as typed or chosen
	 * @return the proposal, empty as long as no file is named
	 */
	static String proposedFileFor(final String primaryKeyFile)
	{
		return KeyFiles.beside(primaryKeyFile, PROPOSED_NAME);
	}

	/**
	 * What the window holds as a task, checked before anybody is asked for a passphrase
	 *
	 * @param model
	 *            what the window holds
	 * @param today
	 *            the day of today in UTC, after which the subkey has to expire
	 * @return the task
	 * @throws IllegalArgumentException
	 *             when something is missing or cannot be, with a message that says so
	 */
	static ExtensionTask taskFor(final ExtendSubkeyPanelModel model, final LocalDate today)
	{
		if (model.getPrimaryKey() == null)
		{
			throw new IllegalArgumentException(ReleaseKeyMessages.getString(
				"releasekey.revoke.refusal.key", "choose the release key the subkey belongs to"));
		}
		if (model.getSubkey() == null)
		{
			throw new IllegalArgumentException(ReleaseKeyMessages.getString(
				"releasekey.extend.refusal.subkey", "choose the subkey that gets a later expiry"));
		}
		Path primaryKeyFile = KeyFiles.existing(model.getPrimaryKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.refusal.primary.file",
				"choose the file with the secret part of the primary key"));
		return new ExtensionTask(ReleaseKeySettingsContribution.homeOf(model.getGnuPgHomePath()),
			model.getPrimaryKey().fingerprint(), model.getSubkey(),
			laterThanNow(SubkeyMaking.expiryOf(model.getExpires(), today), model.getSubkey()),
			primaryKeyFile,
			KeyFiles.inAFolderThatIsThere(KeyFiles.unused(model.getExtendedFile(),
				ReleaseKeyMessages.getString("releasekey.extend.refusal.new.file",
					"choose the new file for the public key with the new expiry"))));
	}

	private static LocalDate laterThanNow(final LocalDate expires, final SigningKey subkey)
	{
		if (!expires.atStartOfDay(ZoneOffset.UTC).toInstant().isAfter(subkey.expires()))
		{
			throw new IllegalArgumentException(String.format(
				ReleaseKeyMessages.getString("releasekey.extend.refusal.not.later",
					"the subkey expires on %s already: type a later day"),
				KeyRows.dayOf(subkey.expires())));
		}
		return expires;
	}

	/**
	 * Extends the expiry. The public key it is extended in is the one the GnuPG home holds now,
	 * handed over in a temporary file
	 *
	 * @param task
	 *            what is extended
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten before this returns
	 * @param extender
	 *            extends the expiry
	 * @return what the window says
	 * @throws IOException
	 *             if the home cannot be read, or the process that extends the expiry could not be
	 *             started or talked to
	 */
	static KeyReport extend(final ExtensionTask task, final char[] passphrase,
		final SubkeyExtender extender) throws IOException
	{
		return reportOf(task,
			PublicKeyHandover.run(task.home(), task.primaryKey(), passphrase,
				certificateFile -> extender.extend(
					new OpenPgpSubkeyExtensionRequest(task.primaryKeyFile(), certificateFile,
						task.subkey().fingerprint(), task.expires(), task.extendedFile()),
					passphrase)));
	}

	private static KeyReport reportOf(final ExtensionTask task,
		final OpenPgpKeyMaintenanceAnswer answer)
	{
		if (answer.outcome() != Outcome.DONE)
		{
			return notExtended(KeyAnswerText.whyNot(answer));
		}
		return new KeyReport(true,
			String.format(
				ReleaseKeyMessages.getString("releasekey.extend.result.extended",
					"The public key with the new expiry is in %s"),
				PrintableText.neutralize(task.extendedFile().toString())),
			KeyAnswerText.withNotes(KeyAnswerText.printable(answer.detail()), answer.notes()) + "\n"
				+ ReleaseKeyMessages.getString("releasekey.extend.result.next",
					"The new expiry counts for nobody yet: import the file into your GnuPG home and "
						+ "publish the public key. The copies of the secret key, on the offline media "
						+ "for one, go on naming the old day: once the file is imported, copy the "
						+ "secret keys again."));
	}

	/**
	 * The report of a subkey whose expiry was not extended
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport notExtended(final String details)
	{
		return new KeyReport(false, ReleaseKeyMessages
			.getString("releasekey.extend.result.not.extended", "No expiry was extended"), details);
	}
}
