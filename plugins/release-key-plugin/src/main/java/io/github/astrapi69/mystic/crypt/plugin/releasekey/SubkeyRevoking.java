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

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Revokes a subkey another one has taken the place of, or one somebody else may have (#642): what
 * the window holds becomes a task, and the answer becomes what the window says. The public key with
 * the revocation goes into a file of its own, which {@code gpg --import} and the key servers take;
 * the file of the primary key and every GnuPG home stay as they are
 */
final class SubkeyRevoking
{

	/**
	 * The name the new file is proposed with. The reader of an offline medium knows a public copy
	 * of a release key by it
	 */
	static final String PROPOSED_NAME = "release-key-revoked-public.asc";

	/**
	 * Revokes the subkey, {@code OpenPgpKeyMaintenance::revokeSubkey} in the application
	 */
	@FunctionalInterface
	interface SubkeyRevoker
	{

		/**
		 * Revokes the subkey as the request says
		 *
		 * @param request
		 *            what is revoked
		 * @param passphrase
		 *            the passphrase of the primary key, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the process that revokes it could not be started or talked to
		 */
		OpenPgpKeyMaintenanceAnswer revoke(OpenPgpSubkeyRevocationRequest request,
			char[] passphrase) throws IOException;
	}

	private SubkeyRevoking()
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
	 * @return the task
	 * @throws IllegalArgumentException
	 *             when something is missing or cannot be, with a message that says so
	 */
	static RevocationTask taskFor(final RevokeSubkeyPanelModel model)
	{
		if (model.getPrimaryKey() == null)
		{
			throw new IllegalArgumentException(ReleaseKeyMessages.getString(
				"releasekey.revoke.refusal.key", "choose the release key the subkey belongs to"));
		}
		if (model.getSubkey() == null)
		{
			throw new IllegalArgumentException(ReleaseKeyMessages
				.getString("releasekey.revoke.refusal.subkey", "choose the subkey to revoke"));
		}
		Path primaryKeyFile = KeyFiles.existing(model.getPrimaryKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.refusal.primary.file",
				"choose the file with the secret part of the primary key"));
		return new RevocationTask(ReleaseKeySettingsContribution.homeOf(model.getGnuPgHomePath()),
			model.getPrimaryKey().fingerprint(), model.getSubkey().fingerprint(), model.getReason(),
			primaryKeyFile,
			KeyFiles.inAFolderThatIsThere(KeyFiles.unused(model.getRevokedFile(),
				ReleaseKeyMessages.getString("releasekey.revoke.refusal.new.file",
					"choose the new file for the public key with the revocation"))),
			model.getSubkeys().leavesNoneThatSigns(model.getSubkey()));
	}

	/**
	 * Revokes the subkey. The public key it is revoked in is the one the GnuPG home holds now,
	 * handed over in a temporary file
	 *
	 * @param task
	 *            what is revoked
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten before this returns
	 * @param revoker
	 *            revokes the subkey
	 * @return what the window says
	 * @throws IOException
	 *             if the home cannot be read, or the process that revokes the subkey could not be
	 *             started or talked to
	 */
	static KeyReport revoke(final RevocationTask task, final char[] passphrase,
		final SubkeyRevoker revoker) throws IOException
	{
		return reportOf(task,
			PublicKeyHandover.run(task.home(), task.primaryKey(), passphrase,
				certificateFile -> revoker.revoke(
					new OpenPgpSubkeyRevocationRequest(task.primaryKeyFile(), certificateFile,
						task.subkey(), task.reason().requested(), task.revokedFile()),
					passphrase)));
	}

	private static KeyReport reportOf(final RevocationTask task,
		final OpenPgpKeyMaintenanceAnswer answer)
	{
		if (answer.outcome() != Outcome.DONE)
		{
			return notRevoked(KeyAnswerText.whyNot(answer));
		}
		return new KeyReport(true,
			String.format(
				ReleaseKeyMessages.getString("releasekey.revoke.result.revoked",
					"The public key with the revocation is in %s"),
				PrintableText.neutralize(task.revokedFile().toString())),
			KeyAnswerText.withNotes(KeyAnswerText.printable(answer.detail()), answer.notes()) + "\n"
				+ nextAfter(task.reason()));
	}

	private static String nextAfter(final RevocationReason reason)
	{
		return reason == RevocationReason.IN_OTHER_HANDS
			? ReleaseKeyMessages.getString("releasekey.revoke.result.next.at.once",
				"The revocation counts for nobody yet, and until it does, what somebody else signs "
					+ "with the subkey counts: import the file into your GnuPG home and publish the "
					+ "public key now.")
			: ReleaseKeyMessages.getString("releasekey.revoke.result.next",
				"The revocation counts for nobody yet: import the file into your GnuPG home and "
					+ "publish the public key.");
	}

	/**
	 * The report of a subkey that was not revoked
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport notRevoked(final String details)
	{
		return new KeyReport(false, ReleaseKeyMessages
			.getString("releasekey.revoke.result.not.revoked", "No subkey was revoked"), details);
	}
}
