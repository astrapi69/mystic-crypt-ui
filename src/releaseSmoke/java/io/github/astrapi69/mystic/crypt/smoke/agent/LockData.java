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
package io.github.astrapi69.mystic.crypt.smoke.agent;

/**
 * What the lock scenarios of the release smoke put into their database and expect to read back
 * after a lock, an unlock or a close and reopen (TC-0042, TC-0043 and TC-0046, #1004). Both the
 * agent, which types and reads, and the test, which judges what the agent saw, take it from here.
 * The password of the entry is made up per run and reaches the agent in its plan; a line carries
 * its SHA-256, as in {@link RoundTripData}.
 */
public final class LockData
{

	/** The folder the entry hangs in */
	public static final String FOLDER = "Lock folder";

	/** The entry's title, which is also the key its password has in the plan */
	public static final String ENTRY = "Lock entry";

	/** The entry's user name */
	public static final String USER_NAME = "lock user";

	/** The entry's URL */
	public static final String URL = "https://lock.example.org/";

	/** The entry's notes */
	public static final String NOTES = "kept while the database is locked";

	/**
	 * The name of the key file "Create key file..." writes, in the application's configuration
	 * directory
	 */
	public static final String KEY_FILE_NAME = "release-smoke.pem";

	private LockData()
	{
	}

	/**
	 * The line the reader reports for the folder
	 *
	 * @return the line
	 */
	public static String folderLine()
	{
		return RoundTripData.nodeLine(FOLDER);
	}

	/**
	 * The line the reader reports for the entry
	 *
	 * @param password
	 *            the entry's password
	 * @return the line
	 */
	public static String entryLine(final String password)
	{
		return RoundTripData.entryLine(FOLDER, ENTRY, USER_NAME, password, URL, NOTES);
	}
}
