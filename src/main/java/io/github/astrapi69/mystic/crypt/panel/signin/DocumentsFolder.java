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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.filechooser.FileSystemView;

import lombok.experimental.UtilityClass;
import lombok.extern.java.Log;

/**
 * The documents folder of the user, which has another name in every language: {@code Dokumente} on
 * a German desktop (#1613).
 * <p>
 * On Linux the desktop writes it into the file {@code user-dirs.dirs}, one line per folder in the
 * form {@code XDG_DOCUMENTS_DIR="$HOME/Dokumente"}; the value starts with {@code $HOME/} or with a
 * slash, and lines that start with {@code #} are comments (user-dirs.dirs(5), xdg-user-dirs 0.19).
 * The file is made to be run by a shell; here it is only read as text.
 */
@Log
@UtilityClass
public class DocumentsFolder
{

	/**
	 * The line that names the documents folder. The value may hold a character with a backslash in
	 * front of it, as in a shell. Nothing is tried twice, so a damaged file costs no time
	 */
	private static final Pattern DOCUMENTS_LINE = Pattern.compile("\\s*+XDG_DOCUMENTS_DIR\\s*+="
		+ "\\s*+\"([^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+)\"\\s*+(?:#.*+)?+");

	private static final String HOME = "$HOME";

	/**
	 * The documents folder of the user who runs the application
	 *
	 * @return the folder, or the home folder where there is none
	 */
	public static File ofTheUser()
	{
		return find(System.getProperty("os.name", ""), new File(System.getProperty("user.home")),
			System.getenv("XDG_CONFIG_HOME"),
			() -> FileSystemView.getFileSystemView().getDefaultDirectory());
	}

	/**
	 * Finds the documents folder
	 *
	 * @param operatingSystem
	 *            the name of the operating system, as in the system property {@code os.name}
	 * @param home
	 *            the home folder of the user
	 * @param configHome
	 *            the value of {@code XDG_CONFIG_HOME}, or null; {@code .config} in the home folder
	 *            stands in for a value that is missing or not absolute
	 * @param windowsDocuments
	 *            asks Windows for the folder; only used there
	 * @return the folder, which exists, or the home folder
	 */
	static File find(final String operatingSystem, final File home, final String configHome,
		final Supplier<File> windowsDocuments)
	{
		String name = operatingSystem.toLowerCase(Locale.ROOT);
		Optional<File> documents;
		if (name.startsWith("windows"))
		{
			documents = Optional.ofNullable(windowsDocuments.get());
		}
		else if (name.startsWith("mac"))
		{
			documents = Optional.of(new File(home, "Documents"));
		}
		else
		{
			documents = namedByTheDesktop(home, userDirs(home, configHome));
		}
		return documents.filter(File::isDirectory).orElse(home);
	}

	private static File userDirs(final File home, final String configHome)
	{
		File folder = configHome != null && new File(configHome).isAbsolute()
			? new File(configHome)
			: new File(home, ".config");
		return new File(folder, "user-dirs.dirs");
	}

	/** As in a shell, the last line that names the folder counts */
	private static Optional<File> namedByTheDesktop(final File home, final File userDirs)
	{
		if (!userDirs.isFile())
		{
			return Optional.empty();
		}
		try
		{
			// a character that is no UTF-8 is replaced instead of refusing the whole file
			return new String(Files.readAllBytes(userDirs.toPath()), StandardCharsets.UTF_8).lines()
				.map(DOCUMENTS_LINE::matcher).filter(Matcher::matches).map(line -> line.group(1))
				.reduce((earlier, later) -> later).flatMap(value -> folderOf(home, value));
		}
		catch (IOException e)
		{
			log.log(Level.WARNING,
				"The documents folder is not known, the home folder is suggested instead: "
					+ userDirs + " cannot be read",
				e);
			return Optional.empty();
		}
	}

	private static Optional<File> folderOf(final File home, final String value)
	{
		if (value.equals(HOME) || value.startsWith(HOME + "/"))
		{
			return Optional.of(new File(home, unescaped(value.substring(HOME.length()))));
		}
		return value.startsWith("/") ? Optional.of(new File(unescaped(value))) : Optional.empty();
	}

	private static String unescaped(final String value)
	{
		return value.replaceAll("\\\\(.)", "$1");
	}
}
