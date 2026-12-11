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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the round trip of the release smoke types into the application and what it expects to read
 * back after a restart (TC-0011 to TC-0015, #1004): the folders, the entries with their five text
 * fields, the custom fields and the attachments. Both the agent, which types and reads, and the
 * test, which judges what the agent saw, take it from here, so that a line the agent reports and
 * the line the test expects are made by the same code from the same facts.
 * <p>
 * Passwords are no part of it: they are made up per run by the test and reach the agent in its
 * plan. A line carries the SHA-256 of a password, never the password.
 */
public final class RoundTripData
{

	/** The folders the entries hang in, under the root of the tree */
	public static final List<String> FOLDERS = List.of("Bank", "Mail", "Shop");

	/** How many entries each folder gets */
	public static final int ENTRIES_PER_FOLDER = 2;

	/** The entry that gets the custom fields and the attachments */
	public static final String ENTRY_WITH_EXTRAS = "Bank entry 1";

	/** The custom fields of that entry, in the order they are added */
	public static final Map<String, String> PROPERTIES = new LinkedHashMap<>(Map.of("pin", "4711"));

	static
	{
		PROPERTIES.put("seed", "JBSWY3DPEHPK3PXP");
	}

	/** The name of the attached text file */
	public static final String TEXT_NAME = "gruesse.txt";

	/** The content of the attached text file, UTF-8 */
	public static final String TEXT = "Grüße aus Köln, ß und €\n";

	/** The name of the attached binary file, which holds every byte value once */
	public static final String BINARY_NAME = "all-bytes.bin";

	private RoundTripData()
	{
	}

	/**
	 * The title of an entry
	 *
	 * @param folder
	 *            the folder it hangs in
	 * @param number
	 *            its number in that folder, from 1
	 * @return the title
	 */
	public static String title(final String folder, final int number)
	{
		return folder + " entry " + number;
	}

	/**
	 * The user name of an entry
	 *
	 * @param folder
	 *            the folder it hangs in
	 * @param number
	 *            its number in that folder, from 1
	 * @return the user name
	 */
	public static String userName(final String folder, final int number)
	{
		return "user-" + folder.toLowerCase() + "-" + number;
	}

	/**
	 * The URL of an entry, with a query and a character outside ASCII
	 *
	 * @param folder
	 *            the folder it hangs in
	 * @param number
	 *            its number in that folder, from 1
	 * @return the URL
	 */
	public static String url(final String folder, final int number)
	{
		return "https://" + folder.toLowerCase() + ".example/login?a=" + number + "&b=ä";
	}

	/**
	 * The notes of an entry, on two lines and with characters outside ASCII
	 *
	 * @param folder
	 *            the folder it hangs in
	 * @param number
	 *            its number in that folder, from 1
	 * @return the notes
	 */
	public static String notes(final String folder, final int number)
	{
		return "Notiz " + number + " für " + folder + "\nzweite Zeile: Grüße, ß, €";
	}

	/**
	 * The content of the attached binary file: every byte value from 0 to 255, once, in order
	 *
	 * @return the bytes
	 */
	public static byte[] binaryContent()
	{
		byte[] everyByte = new byte[256];
		for (int value = 0; value < everyByte.length; value++)
		{
			everyByte[value] = (byte)value;
		}
		return everyByte;
	}

	/**
	 * The line that says a folder is in the tree
	 *
	 * @param path
	 *            the names of the folders from the root's child down, joined with a slash
	 * @return the line
	 */
	public static String nodeLine(final String path)
	{
		return "node " + path;
	}

	/**
	 * The line for an entry's five text fields
	 *
	 * @param path
	 *            the folder it hangs in
	 * @param title
	 *            its title
	 * @param userName
	 *            its user name
	 * @param password
	 *            its password, of which the line carries the SHA-256
	 * @param url
	 *            its URL
	 * @param notes
	 *            its notes
	 * @return the line
	 */
	public static String entryLine(final String path, final String title, final String userName,
		final String password, final String url, final String notes)
	{
		return "entry " + path + " | title=" + oneLine(title) + " | user=" + oneLine(userName)
			+ " | password.sha256=" + sha256Hex(password.getBytes(StandardCharsets.UTF_8))
			+ " | url=" + oneLine(url) + " | notes=" + oneLine(notes);
	}

	/**
	 * The line for one custom field of an entry
	 *
	 * @param path
	 *            the folder the entry hangs in
	 * @param title
	 *            the entry's title
	 * @param key
	 *            the custom field's name
	 * @param value
	 *            the custom field's value
	 * @return the line
	 */
	public static String propertyLine(final String path, final String title, final String key,
		final String value)
	{
		return "property " + path + " | " + oneLine(title) + " | " + oneLine(key) + "="
			+ oneLine(value);
	}

	/**
	 * The line for one attachment of an entry
	 *
	 * @param path
	 *            the folder the entry hangs in
	 * @param title
	 *            the entry's title
	 * @param name
	 *            the attachment's name
	 * @return the line
	 */
	public static String attachmentLine(final String path, final String title, final String name)
	{
		return "attachment " + path + " | " + oneLine(title) + " | " + oneLine(name);
	}

	/**
	 * Puts a text on one line: a backslash, a line feed and a carriage return are written as
	 * {@code \\}, {@code \n} and {@code \r}, so that two different texts never give the same line
	 *
	 * @param text
	 *            any text
	 * @return the text on one line
	 */
	public static String oneLine(final String text)
	{
		return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
	}

	/**
	 * The SHA-256 of bytes
	 *
	 * @param bytes
	 *            the bytes
	 * @return the checksum as lower case hex
	 */
	public static String sha256Hex(final byte[] bytes)
	{
		try
		{
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException missing)
		{
			throw new IllegalStateException("this Java runtime has no SHA-256", missing);
		}
	}
}
