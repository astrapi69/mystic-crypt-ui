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
package io.github.astrapi69.mystic.crypt.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the digest of an unpacked plugin directory notices (#1093, T3 of the threat model) */
class PluginDirectoryDigestTest
{

	@TempDir
	Path root;

	private Path directory;

	private Path unpackedDirectory() throws Exception
	{
		directory = Files.createDirectories(root.resolve("demo-plugin-1.0.0"));
		Files.createDirectories(directory.resolve("classes/pkg"));
		Files.writeString(directory.resolve("plugin.properties"), "plugin.id=demo\n");
		Files.writeString(directory.resolve("classes/pkg/A.class"), "class A");
		return directory;
	}

	@Test
	@DisplayName("the same content has the same digest, whatever the order the files were written in")
	void of_sameContent_sameDigest() throws Exception
	{
		String first = PluginDirectoryDigest.of(unpackedDirectory());
		Path other = Files.createDirectories(root.resolve("other/demo-plugin-1.0.0"));
		Files.createDirectories(other.resolve("classes/pkg"));
		Files.writeString(other.resolve("classes/pkg/A.class"), "class A");
		Files.writeString(other.resolve("plugin.properties"), "plugin.id=demo\n");

		assertEquals(first, PluginDirectoryDigest.of(other));
		assertEquals(64, first.length());
	}

	@Test
	@DisplayName("a changed byte changes the digest")
	void of_changedFile_otherDigest() throws Exception
	{
		String before = PluginDirectoryDigest.of(unpackedDirectory());

		Files.writeString(directory.resolve("classes/pkg/A.class"), "class B");

		assertNotEquals(before, PluginDirectoryDigest.of(directory));
	}

	@Test
	@DisplayName("a file added changes the digest")
	void of_addedFile_otherDigest() throws Exception
	{
		String before = PluginDirectoryDigest.of(unpackedDirectory());

		Files.writeString(directory.resolve("classes/pkg/Evil.class"), "x");

		assertNotEquals(before, PluginDirectoryDigest.of(directory));
	}

	@Test
	@DisplayName("a file removed changes the digest")
	void of_removedFile_otherDigest() throws Exception
	{
		String before = PluginDirectoryDigest.of(unpackedDirectory());

		Files.delete(directory.resolve("classes/pkg/A.class"));

		assertNotEquals(before, PluginDirectoryDigest.of(directory));
	}

	@Test
	@DisplayName("a file moved to another path changes the digest although its content is the same")
	void of_movedFile_otherDigest() throws Exception
	{
		String before = PluginDirectoryDigest.of(unpackedDirectory());

		Files.move(directory.resolve("classes/pkg/A.class"), directory.resolve("classes/A.class"));

		assertNotEquals(before, PluginDirectoryDigest.of(directory));
	}

	@Test
	@DisplayName("an empty directory added changes the digest")
	void of_addedEmptyDirectory_otherDigest() throws Exception
	{
		String before = PluginDirectoryDigest.of(unpackedDirectory());

		Files.createDirectories(directory.resolve("classes/empty"));

		assertNotEquals(before, PluginDirectoryDigest.of(directory));
	}

	@Test
	@DisplayName("a directory with nothing in it has a digest, and it is not that of a directory with a file")
	void of_emptyDirectory_hasADigest() throws Exception
	{
		Path empty = Files.createDirectories(root.resolve("empty"));

		assertEquals(64, PluginDirectoryDigest.of(empty).length());
		assertNotEquals(PluginDirectoryDigest.of(empty),
			PluginDirectoryDigest.of(unpackedDirectory()));
	}
}
