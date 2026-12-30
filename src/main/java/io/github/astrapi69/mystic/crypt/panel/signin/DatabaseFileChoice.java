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

import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.apache.commons.lang3.StringUtils;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import lombok.experimental.UtilityClass;

/**
 * What a file chooser shows when it asks for a database file, and the folder it starts in.
 * <p>
 * A new database is not suggested in the folder of the settings: that one is hidden, and whoever
 * deletes it to start with fresh settings would delete the database with it (#1613). A database
 * that lies there already is still found, since a chooser starts beside the database that is known.
 */
@UtilityClass
public class DatabaseFileChoice
{

	/** The extension of a database file */
	private static final String EXTENSION = "mcrdb";

	/**
	 * The chooser that asks for the file of a new database, with its title and its filter. It
	 * starts in the documents folder of the user
	 *
	 * @return the chooser
	 */
	public static JFileChooser ofANewDatabase()
	{
		JFileChooser fileChooser = startingIn(DocumentsFolder.ofTheUser());
		fileChooser.setDialogTitle(Messages.getString("signin.create.file.chooser.title",
			"Specify the database file to save"));
		fileChooser.setFileFilter(databaseFiles());
		return fileChooser;
	}

	/**
	 * A chooser that starts in the folder of the given database
	 *
	 * @param databasePath
	 *            the path of the database, null or blank when none is known
	 * @return the chooser
	 */
	public static JFileChooser beside(final String databasePath)
	{
		return startingIn(folderOf(databasePath, DocumentsFolder.ofTheUser()));
	}

	/**
	 * The folder of the given database
	 *
	 * @param databasePath
	 *            the path of the database, null or blank when none is known
	 * @param otherwise
	 *            the folder when no database is known, or when its folder is gone
	 * @return the folder
	 */
	static File folderOf(final String databasePath, final File otherwise)
	{
		if (StringUtils.isBlank(databasePath))
		{
			return otherwise;
		}
		File folder = new File(databasePath).getAbsoluteFile().getParentFile();
		return folder != null && folder.isDirectory() ? folder : otherwise;
	}

	private static JFileChooser startingIn(final File folder)
	{
		return TextAsWritten.inTheNamesOf(new JFileChooser(folder));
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
