/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.util.List;

/**
 * What the upgrade scenarios of the release smoke put into the database the previous release writes
 * and expect to read back from the candidate (TC-0050, TC-0051, TC-0152 and TC-0170, #1004). Both
 * the agent, which types and reads, and the test, which judges what the agent saw, take it from
 * here. The passwords of the entries are made up per run and reach the agent in its plan; a line
 * carries their SHA-256, as in {@link RoundTripData}.
 */
public final class UpgradeData
{

	/** The folder the previous release makes */
	public static final String FOLDER = "Archive";

	/** The first entry of that folder */
	public static final String FIRST = "Archive entry 1";

	/** The second entry of that folder, the one the candidate changes */
	public static final String SECOND = "Archive entry 2";

	/** The title the candidate gives the second entry, whose password changes with it */
	public static final String SECOND_CHANGED = "Archive entry 2, changed";

	/** The titles of the entries the previous release makes by hand */
	public static final List<String> TITLES = List.of(FIRST, SECOND);

	/** The entry of the KeePass file the previous release imports */
	public static final String KEEPASS_TITLE = "Titel test foo";

	/** The custom field of that entry the file marks as protected */
	public static final String PROTECTED_NAME = "key";

	/** The custom field of that entry the file leaves plain, and its value */
	public static final String PLAIN_NAME = "foo";

	/** The value of that plain field */
	public static final String PLAIN_VALUE = "bar";

	/** What the Properties table shows in place of a protected value */
	public static final String MASK = "********";

	private UpgradeData()
	{
	}

	/**
	 * The user name of an entry
	 *
	 * @param title
	 *            the entry's title
	 * @return the user name
	 */
	public static String userName(final String title)
	{
		return "user of " + title.toLowerCase(java.util.Locale.ROOT).replace(' ', '-');
	}

	/**
	 * The URL of an entry
	 *
	 * @param title
	 *            the entry's title
	 * @return the URL
	 */
	public static String url(final String title)
	{
		return "https://archive.example/" + title.replace(' ', '-').replace(",", "") + "?ä=1";
	}

	/**
	 * The notes of an entry
	 *
	 * @param title
	 *            the entry's title
	 * @return the notes, two lines with umlauts
	 */
	public static String notes(final String title)
	{
		return "Notiz zu " + title + "\nzweite Zeile: Grüße, ß, €";
	}

	/**
	 * The line the reader reports for one of the entries of the folder
	 *
	 * @param title
	 *            the entry's title as it stands in the database
	 * @param userNameOf
	 *            the title the user name was made from
	 * @param password
	 *            the entry's password
	 * @return the line
	 */
	public static String entryLine(final String title, final String userNameOf,
		final String password)
	{
		return RoundTripData.entryLine(FOLDER, title, userName(userNameOf), password,
			url(userNameOf), notes(userNameOf));
	}

	/**
	 * The line the reader reports for the second entry after the candidate changed it
	 *
	 * @param newPassword
	 *            the new password
	 * @return the line
	 */
	public static String changedLine(final String newPassword)
	{
		return entryLine(SECOND_CHANGED, SECOND, newPassword);
	}

	/**
	 * What a copy of a row of the Properties table puts on the clipboard: the name, a tab and what
	 * the table shows
	 *
	 * @param name
	 *            the row's name
	 * @param shown
	 *            what the table shows in the second column
	 * @return the text
	 */
	public static String copiedRow(final String name, final String shown)
	{
		return name + "\t" + shown;
	}
}
