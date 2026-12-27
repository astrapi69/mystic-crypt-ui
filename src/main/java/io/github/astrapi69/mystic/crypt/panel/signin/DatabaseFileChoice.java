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
package io.github.astrapi69.mystic.crypt.panel.signin;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

import io.github.astrapi69.mystic.crypt.Messages;
import lombok.experimental.UtilityClass;

/**
 * What a file chooser shows when it asks for a database file
 */
@UtilityClass
public class DatabaseFileChoice
{

	/** The extension of a database file */
	private static final String EXTENSION = "mcrdb";

	/**
	 * Sets the title and the filter a chooser has when it asks for the file of a new database
	 *
	 * @param fileChooser
	 *            the chooser to set up
	 */
	public static void ofANewDatabase(final JFileChooser fileChooser)
	{
		fileChooser.setDialogTitle(Messages.getString("signin.create.file.chooser.title",
			"Specify the database file to save"));
		fileChooser.setFileFilter(databaseFiles());
	}

	/**
	 * The filter that shows database files only
	 *
	 * @return the filter
	 */
	public static FileNameExtensionFilter databaseFiles()
	{
		return new FileNameExtensionFilter(
			Messages.getString("signin.file.filter", "Mystic crypt files (*.mcrdb)"), EXTENSION);
	}
}
