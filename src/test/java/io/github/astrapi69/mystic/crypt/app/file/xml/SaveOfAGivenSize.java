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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/**
 * Saves a database of a given size, started as a program of its own by
 * {@link ASaveTheDiskCannotTakeInFullTest}, which limits how large a file it may write. It prints
 * what the save said
 */
final class SaveOfAGivenSize
{

	/** What is printed when the save came back without an exception */
	static final String WRITTEN = "written";

	/** What every byte of the new database is, so that none of it can be the previous one */
	static final byte CONTENT = 9;

	private SaveOfAGivenSize()
	{
	}

	/**
	 * Saves the database
	 *
	 * @param arguments
	 *            the database file and the number of bytes to save
	 */
	public static void main(final String[] arguments)
	{
		byte[] content = new byte[Integer.parseInt(arguments[1])];
		Arrays.fill(content, CONTENT);
		try
		{
			VaultFileWriter.write(new File(arguments[0]), content);
			System.out.println(WRITTEN);
		}
		catch (IOException notWritten)
		{
			System.out.println(notWritten);
		}
	}
}
