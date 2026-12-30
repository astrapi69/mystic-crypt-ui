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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What {@link OwnersFile} creates, read back from the disk: the permissions, the content, and what
 * was there before
 */
class OwnersFileTest
{

	private static final String OWNER_ALONE = "rw-------";

	@TempDir
	private Path directory;

	private static void assumePosix()
	{
		assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"),
			"the file system knows no POSIX permissions");
	}

	private static String permissionsOf(final Path file) throws IOException
	{
		return PosixFilePermissions.toString(Files.getPosixFilePermissions(file));
	}

	private Path fileWith(final String name, final String content, final String permissions)
		throws IOException
	{
		Path file = Files.writeString(directory.resolve(name), content);
		Files.setPosixFilePermissions(file, PosixFilePermissions.fromString(permissions));
		return file;
	}

	@Test
	@DisplayName("createIfAbsent creates an empty file for its owner")
	void createIfAbsent_createsAnEmptyFileForItsOwner() throws IOException
	{
		assumePosix();
		Path file = directory.resolve("new");

		OwnersFile.createIfAbsent(file);

		assertEquals(OWNER_ALONE, permissionsOf(file));
		assertEquals(0, Files.size(file));
	}

	@Test
	@DisplayName("createIfAbsent leaves a file that is there as it is")
	void createIfAbsent_leavesAFileThatIsThereAsItIs() throws IOException
	{
		assumePosix();
		Path file = fileWith("there", "its content", "rw-r-----");

		OwnersFile.createIfAbsent(file);

		assertEquals("rw-r-----", permissionsOf(file));
		assertEquals("its content", Files.readString(file));
	}

	@Test
	@DisplayName("createNew creates a file for its owner")
	void createNew_createsAFileForItsOwner() throws IOException
	{
		assumePosix();
		Path file = directory.resolve("new");

		OwnersFile.createNew(file);

		assertEquals(OWNER_ALONE, permissionsOf(file));
	}

	@Test
	@DisplayName("createNew refuses a name that is taken and leaves the file there")
	void createNew_refusesANameThatIsTaken() throws IOException
	{
		Path file = Files.writeString(directory.resolve("taken"), "its content");

		assertThrows(FileAlreadyExistsException.class, () -> OwnersFile.createNew(file));

		assertEquals("its content", Files.readString(file));
	}

	@Test
	@DisplayName("replace puts an empty file for its owner in place of the one that was there")
	void replace_putsAnEmptyFileInPlaceOfTheOneThatWasThere() throws IOException
	{
		assumePosix();
		Path file = fileWith("replaced", "the previous content", "rw-rw-rw-");

		OwnersFile.replace(file);

		assertEquals(OWNER_ALONE, permissionsOf(file));
		assertEquals(0, Files.size(file));
	}

	@Test
	@DisplayName("replace creates the file when there is none")
	void replace_createsTheFileWhenThereIsNone() throws IOException
	{
		assumePosix();
		Path file = directory.resolve("new");

		OwnersFile.replace(file);

		assertEquals(OWNER_ALONE, permissionsOf(file));
	}

	@Test
	@DisplayName("replace takes the place of a link and leaves the file it named alone")
	void replace_takesThePlaceOfALinkAndLeavesTheFileItNamedAlone() throws IOException
	{
		assumePosix();
		Path named = fileWith("named", "not to be touched", "rw-r--r--");
		Path link = Files.createSymbolicLink(directory.resolve("link"), named);

		OwnersFile.replace(link);

		assertFalse(Files.isSymbolicLink(link));
		assertEquals("not to be touched", Files.readString(named));
		assertEquals("rw-r--r--", permissionsOf(named));
	}

	@Test
	@DisplayName("replace refuses a directory, an empty one too, and leaves it there")
	void replace_refusesADirectory() throws IOException
	{
		Path occupied = Files.createDirectory(directory.resolve("occupied"));

		FileAlreadyExistsException refused = assertThrows(FileAlreadyExistsException.class,
			() -> OwnersFile.replace(occupied));

		assertEquals("a directory has this name", refused.getReason());
		assertTrue(Files.isDirectory(occupied));
	}

	@Test
	@DisplayName("createNew refuses the name of a directory and leaves it there")
	void createNew_refusesTheNameOfADirectory() throws IOException
	{
		Path occupied = Files.createDirectory(directory.resolve("occupied"));

		FileAlreadyExistsException refused = assertThrows(FileAlreadyExistsException.class,
			() -> OwnersFile.createNew(occupied));

		assertEquals(occupied.toString(), refused.getFile());
		assertEquals("a directory has this name", refused.getReason());
		assertTrue(Files.isDirectory(occupied));
	}

	@Test
	@DisplayName("a missing directory is named in the refusal")
	void create_namesAMissingDirectory()
	{
		Path file = directory.resolve("missing").resolve("file");

		IOException refused = assertThrows(NoSuchFileException.class,
			() -> OwnersFile.createIfAbsent(file));

		assertTrue(refused.getMessage().contains("missing"), refused.getMessage());
	}

	@Test
	@DisplayName("a file takes over the permissions and the group of another")
	void takeOverPermissions_givesTheFileThePermissionsAndTheGroupOfTheOther() throws IOException
	{
		assumePosix();
		Path previous = fileWith("previous", "", "rw-r-----");
		Path file = directory.resolve("new");
		OwnersFile.createNew(file);

		OwnersFile.takeOverPermissions(previous, file);

		assertEquals("rw-r-----", permissionsOf(file));
		assertEquals(Files.getAttribute(previous, "posix:group"),
			Files.getAttribute(file, "posix:group"));
	}

	@Test
	@DisplayName("a file system without such permissions, as in a zip file, gets an ordinary file")
	void withoutPosixPermissions_theFileIsCreatedAllTheSame() throws IOException
	{
		URI archive = URI.create("jar:" + directory.resolve("archive.zip").toUri());
		try (FileSystem withoutPermissions = FileSystems.newFileSystem(archive,
			Map.of("create", "true")))
		{
			assertFalse(withoutPermissions.supportedFileAttributeViews().contains("posix"));
			Path created = withoutPermissions.getPath("/created");
			Path replaced = Files.writeString(withoutPermissions.getPath("/replaced"), "before");

			OwnersFile.createNew(created);
			OwnersFile.replace(replaced);
			OwnersFile.takeOverPermissions(created, replaced);

			assertTrue(Files.isRegularFile(created));
			assertEquals("", Files.readString(replaced));
		}
	}
}
