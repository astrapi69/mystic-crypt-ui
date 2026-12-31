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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

/**
 * Creates the files that belong to the user alone: a database, a private key, an export of either.
 * <p>
 * Such a file is created empty, readable and writable for its owner, and the caller writes its
 * content into it afterwards. Where the file system knows no such permissions, as on Windows, the
 * file is an ordinary one and the directory decides who reads it.
 */
public final class OwnersFile
{

	private static final Set<PosixFilePermission> READ_AND_WRITTEN_BY_ITS_OWNER = Set
		.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

	private OwnersFile()
	{
	}

	/**
	 * Creates the file when there is none. One that is there stays as it is, with its content and
	 * its permissions
	 *
	 * @param file
	 *            the file
	 * @throws IOException
	 *             if it cannot be created, or cannot be written to
	 */
	public static void createIfAbsent(final Path file) throws IOException
	{
		create(file, StandardOpenOption.CREATE);
	}

	/**
	 * Creates the file, and only if its name is not taken. A directory of that name is looked for
	 * first, since Windows answers there that the access is denied
	 *
	 * @param file
	 *            the file
	 * @throws FileAlreadyExistsException
	 *             if something of that name is there, which stays as it is
	 * @throws IOException
	 *             if it cannot be created
	 */
	public static void createNew(final Path file) throws IOException
	{
		if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS))
		{
			throw new FileAlreadyExistsException(file.toString(), null,
				"a directory has this name");
		}
		create(file, StandardOpenOption.CREATE_NEW);
	}

	/**
	 * Creates the file in place of the one that is there. A new file rather than the emptied old
	 * one, so nothing of the old one, its permissions included, passes to the new content; a link
	 * is replaced itself and the file it names stays. Whether the old file may go is the caller's
	 * question, see {@link OverwriteConfirmation}
	 *
	 * @param file
	 *            the file
	 * @throws FileAlreadyExistsException
	 *             if a directory has that name, which stays as it is
	 * @throws IOException
	 *             if the old file cannot be removed or the new one not created
	 */
	public static void replace(final Path file) throws IOException
	{
		if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(file))
		{
			Files.delete(file);
		}
		createNew(file);
	}

	/**
	 * Gives a file the group and the permissions of another one, the group first, so the
	 * permissions of a group never go to a different one. Where the file system knows neither,
	 * there is nothing to do
	 *
	 * @param previous
	 *            the file to take them from
	 * @param file
	 *            the file to give them to
	 * @throws IOException
	 *             if they cannot be read or set, in which case the permissions of the file are the
	 *             ones it had
	 */
	public static void takeOverPermissions(final Path previous, final Path file) throws IOException
	{
		PosixFileAttributeView viewOfPrevious = Files.getFileAttributeView(previous,
			PosixFileAttributeView.class);
		PosixFileAttributeView viewOfFile = Files.getFileAttributeView(file,
			PosixFileAttributeView.class);
		if (viewOfPrevious == null || viewOfFile == null)
		{
			return;
		}
		PosixFileAttributes wanted = viewOfPrevious.readAttributes();
		PosixFileAttributes present = viewOfFile.readAttributes();
		if (!present.group().equals(wanted.group()))
		{
			viewOfFile.setGroup(wanted.group());
		}
		if (!present.permissions().equals(wanted.permissions()))
		{
			viewOfFile.setPermissions(wanted.permissions());
		}
	}

	private static void create(final Path file, final OpenOption howToOpen) throws IOException
	{
		Files.newByteChannel(file, Set.of(howToOpen, StandardOpenOption.WRITE), attributesOf(file))
			.close();
	}

	private static FileAttribute<?>[] attributesOf(final Path file)
	{
		return file.getFileSystem().supportedFileAttributeViews().contains("posix")
			? new FileAttribute<?>[] {
					PosixFilePermissions.asFileAttribute(READ_AND_WRITTEN_BY_ITS_OWNER) }
			: new FileAttribute<?>[0];
	}
}
