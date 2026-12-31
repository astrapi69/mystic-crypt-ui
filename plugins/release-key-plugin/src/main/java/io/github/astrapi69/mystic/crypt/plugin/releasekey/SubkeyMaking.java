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
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Makes a new signing subkey for a release key (#642): what the window holds becomes a request, and
 * the answer becomes what the window says. The subkey goes into a file of its own, which
 * {@code gpg --import} takes; the file of the primary key and every GnuPG home stay as they are
 */
final class SubkeyMaking
{

	/** How long a new subkey is valid when nobody says otherwise, as the release-key steps do */
	static final int YEARS_VALID = 2;

	/**
	 * The name the new file is proposed with. The reader of an offline medium knows a copy of a
	 * release key by it
	 */
	private static final String PROPOSED_NAME = "release-key-signing-secret.asc";

	private SubkeyMaking()
	{
	}

	/**
	 * Where the new file is proposed: beside the file of the primary key, so on the offline medium
	 * and not on this computer
	 *
	 * @param primaryKeyFile
	 *            the file of the primary key, as typed or chosen
	 * @return the proposal, empty as long as no file is named
	 */
	static String proposedFileFor(final String primaryKeyFile)
	{
		if (primaryKeyFile.isBlank())
		{
			return "";
		}
		try
		{
			return Path.of(primaryKeyFile.trim()).resolveSibling(PROPOSED_NAME).toString();
		}
		catch (InvalidPathException noNameHere)
		{
			return "";
		}
	}

	/**
	 * What the window holds as a request, checked before anybody is asked for a passphrase
	 *
	 * @param model
	 *            what the window holds
	 * @param today
	 *            the day of today in UTC, after which the subkey has to expire
	 * @return the request
	 * @throws IllegalArgumentException
	 *             when something is missing or cannot be, with a message that says so
	 */
	static OpenPgpSubkeyRequest requestFor(final NewSubkeyPanelModel model, final LocalDate today)
	{
		if (model.getPrimaryKey() == null)
		{
			throw new IllegalArgumentException(ReleaseKeyMessages.getString(
				"releasekey.subkey.refusal.key", "choose the release key that gets the subkey"));
		}
		Path primaryKeyFile = primaryKeyFileOf(model.getPrimaryKeyFile());
		LocalDate expires = expiryOf(model.getExpires(), today);
		return new OpenPgpSubkeyRequest(primaryKeyFile, model.getPrimaryKey().fingerprint(),
			model.getAlgorithm(), expires, newFileOf(model.getSubkeyFile()));
	}

	private static Path primaryKeyFileOf(final String typed)
	{
		if (typed.isBlank())
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.subkey.refusal.primary.file",
					"choose the file with the secret part of the primary key"));
		}
		Path file = pathOf(typed);
		if (!Files.isRegularFile(file))
		{
			throw new IllegalArgumentException(
				String.format(ReleaseKeyMessages.getString("releasekey.sign.refusal.not.a.file",
					"%s is not a file"), PrintableText.neutralize(file.toString())));
		}
		return file;
	}

	private static LocalDate expiryOf(final String typed, final LocalDate today)
	{
		LocalDate expires;
		try
		{
			expires = LocalDate.parse(typed.trim());
		}
		catch (DateTimeParseException noDay)
		{
			throw new IllegalArgumentException(String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.refusal.no.day",
					"type the day the subkey expires as year-month-day, for example %s"),
				today.plusYears(YEARS_VALID)), noDay);
		}
		if (!expires.isAfter(today))
		{
			throw new IllegalArgumentException(
				String.format(ReleaseKeyMessages.getString("releasekey.subkey.refusal.past",
					"the subkey has to expire after today, not on %s"), expires));
		}
		return expires;
	}

	/** A key is never overwritten, and a link that leads nowhere is there as well */
	private static Path newFileOf(final String typed)
	{
		if (typed.isBlank())
		{
			throw new IllegalArgumentException(ReleaseKeyMessages.getString(
				"releasekey.subkey.refusal.new.file", "choose the new file for the subkey"));
		}
		Path file = pathOf(typed);
		if (Files.exists(file, LinkOption.NOFOLLOW_LINKS))
		{
			throw new IllegalArgumentException(String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.refusal.there",
					"%s is there already, and a key is never overwritten: choose another name"),
				PrintableText.neutralize(file.toString())));
		}
		if (!Files.isDirectory(file.getParent()))
		{
			throw new IllegalArgumentException(String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.refusal.no.folder",
					"there is no folder %s"),
				PrintableText.neutralize(file.getParent().toString())));
		}
		return file;
	}

	private static Path pathOf(final String typed)
	{
		return Path.of(typed.trim()).toAbsolutePath();
	}

	/**
	 * Makes the subkey
	 *
	 * @param request
	 *            what is made
	 * @param passphrase
	 *            the passphrase of the primary key, overwritten by the maintenance
	 * @param keyMaintenance
	 *            makes the subkey
	 * @return what the window says
	 * @throws IOException
	 *             if the process that makes it could not be started or talked to
	 */
	static KeyReport make(final OpenPgpSubkeyRequest request, final char[] passphrase,
		final OpenPgpKeyMaintenance keyMaintenance) throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = keyMaintenance.makeSigningSubkey(request, passphrase);
		String said = KeyAnswerText.printable(answer.detail());
		if (answer.outcome() == Outcome.DONE)
		{
			return new KeyReport(true,
				String.format(
					ReleaseKeyMessages.getString("releasekey.subkey.result.made",
						"The new signing subkey is in %s"),
					PrintableText.neutralize(request.subkeyFile().toString())),
				KeyAnswerText.withNotes(said, answer.notes()));
		}
		return notMade(answer.outcome() == Outcome.NOT_HARDENED
			? String.format(ReleaseKeyMessages.getString("releasekey.key.not.hardened",
				"The process that works with the key is not protected as it has to be, so it was "
					+ "not given the passphrase: %s"),
				said)
			: KeyAnswerText.withNotes(said, answer.notes()));
	}

	/**
	 * The report of a subkey that was not made
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport notMade(final String details)
	{
		return new KeyReport(false,
			ReleaseKeyMessages.getString("releasekey.subkey.result.not.made", "No subkey was made"),
			details);
	}
}
