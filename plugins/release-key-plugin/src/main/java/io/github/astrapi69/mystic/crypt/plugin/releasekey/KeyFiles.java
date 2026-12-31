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
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;

import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * The files with keys a window names, checked before anybody is asked for a passphrase
 */
final class KeyFiles
{

	private KeyFiles()
	{
	}

	/**
	 * A file that is read
	 *
	 * @param typed
	 *            the file as typed or chosen
	 * @param whenBlank
	 *            what to say when none is named
	 * @return the file
	 * @throws IllegalArgumentException
	 *             when none is named or it is no file, with a message that says so
	 */
	static Path existing(final String typed, final String whenBlank)
	{
		Path file = named(typed, whenBlank);
		if (!Files.isRegularFile(file))
		{
			throw new IllegalArgumentException(
				String.format(ReleaseKeyMessages.getString("releasekey.sign.refusal.not.a.file",
					"%s is not a file"), PrintableText.neutralize(file.toString())));
		}
		return file;
	}

	/**
	 * A file that is written: a key is never overwritten, and a link that leads nowhere is there as
	 * well
	 *
	 * @param typed
	 *            the file as typed or chosen
	 * @param whenBlank
	 *            what to say when none is named
	 * @return the file
	 * @throws IllegalArgumentException
	 *             when none is named or something of that name is there, with a message that says
	 *             so
	 */
	static Path unused(final String typed, final String whenBlank)
	{
		Path file = named(typed, whenBlank);
		if (Files.exists(file, LinkOption.NOFOLLOW_LINKS))
		{
			throw new IllegalArgumentException(String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.refusal.there",
					"%s is there already, and a key is never overwritten: choose another name"),
				PrintableText.neutralize(file.toString())));
		}
		return file;
	}

	/**
	 * A file of the given name in the folder of another one, to propose it
	 *
	 * @param typed
	 *            the other file as typed or chosen
	 * @param name
	 *            the name of the file
	 * @return the proposal, empty as long as no other file is named
	 */
	static String beside(final String typed, final String name)
	{
		if (typed.isBlank())
		{
			return "";
		}
		try
		{
			return Path.of(typed.trim()).resolveSibling(name).toString();
		}
		catch (InvalidPathException noNameHere)
		{
			return "";
		}
	}

	/**
	 * Refuses a file whose folder is not there
	 *
	 * @param file
	 *            the file
	 * @return the file
	 * @throws IllegalArgumentException
	 *             when its folder is not there, with a message that says so
	 */
	static Path inAFolderThatIsThere(final Path file)
	{
		if (!Files.isDirectory(file.getParent()))
		{
			throw new IllegalArgumentException(String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.refusal.no.folder",
					"there is no folder %s"),
				PrintableText.neutralize(file.getParent().toString())));
		}
		return file;
	}

	/**
	 * Makes the folder of a file, for its owner alone, unless it is there
	 *
	 * @param file
	 *            the file
	 * @throws IOException
	 *             if the folder cannot be made
	 */
	static void makeFolderOf(final Path file) throws IOException
	{
		Path folder = file.getParent();
		if (!Files.isDirectory(folder))
		{
			Files.createDirectory(folder,
				folder.getFileSystem().supportedFileAttributeViews().contains("posix")
					? new FileAttribute<?>[] { PosixFilePermissions
						.asFileAttribute(PosixFilePermissions.fromString("rwx------")) }
					: new FileAttribute<?>[0]);
		}
	}

	private static Path named(final String typed, final String whenBlank)
	{
		if (typed.isBlank())
		{
			throw new IllegalArgumentException(whenBlank);
		}
		return Path.of(typed.trim()).toAbsolutePath();
	}
}
