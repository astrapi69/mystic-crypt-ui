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
package io.github.astrapi69.mystic.crypt.write;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A save needs several times the memory of what is in the vault. When a large attachment makes that
 * too much, the save fails with an {@link OutOfMemoryError}, which is no exception: it passed the
 * code that tells the user, and the click on "Save" ended without a word
 */
class ASaveWithoutEnoughMemoryTest
{

	private static final String TOLD = " | there is not enough memory to write the database. Remove "
		+ "a large attachment and save again, or start the application with more memory, for "
		+ "example with the Java option -Xmx4g";

	@TempDir
	private File directory;

	@Test
	@DisplayName("the user is told, and the changes stay open and unsaved")
	void aSave_isToldAndLeavesTheVaultOpen() throws Exception
	{
		File vault = new File(directory, "vault.mcrdb");

		List<String> said = saveWith("-Xmx100m", vault);

		assertEquals(List.of("the first save: true", "the first file: " + vault.length(),
			"the user is told: vault.mcrdb" + TOLD, "the second save: false",
			"unsaved changes: true", "the file of the vault: vault.mcrdb"), said);
		assertArrayEquals(new String[] { "vault.mcrdb" }, directory.list(),
			"nothing half written stays behind");
	}

	@Test
	@DisplayName("a \"Save As\" is told as well, and the vault keeps the file it had")
	void aSaveAs_isToldAndLeavesTheFileOfTheVault() throws Exception
	{
		File vault = new File(directory, "vault.mcrdb");

		List<String> said = saveWith("-Xmx100m", vault, new File(directory, "another.mcrdb"));

		assertEquals(List.of("the first save: true", "the first file: " + vault.length(),
			"the user is told: another.mcrdb" + TOLD, "the second save: false",
			"unsaved changes: true", "the file of the vault: vault.mcrdb"), said);
		assertArrayEquals(new String[] { "vault.mcrdb" }, directory.list(),
			"no empty database stays behind");
	}

	@Test
	@DisplayName("with enough memory the same vault is saved")
	void withEnoughMemory_theVaultIsSaved() throws Exception
	{
		File vault = new File(directory, "vault.mcrdb");

		List<String> said = saveWith("-Xmx1g", vault);

		assertEquals(List.of("the second save: true", "unsaved changes: false",
			"the file of the vault: vault.mcrdb"), said.subList(2, said.size()));
	}

	/** Saves in a program with the given heap and returns what it printed */
	private static List<String> saveWith(final String heap, final File... files)
		throws IOException, InterruptedException
	{
		List<String> command = new ArrayList<>(
			List.of(ProcessHandle.current().info().command().orElse("java"), heap, "-cp",
				System.getProperty("java.class.path"), SaveOfALargeAttachment.class.getName()));
		for (File file : files)
		{
			command.add(file.getAbsolutePath());
		}
		Process program = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD)
			.start();
		program.getOutputStream().close();
		List<String> said = new String(program.getInputStream().readAllBytes(),
			StandardCharsets.UTF_8).lines().toList();
		assertTrue(program.waitFor(1, TimeUnit.MINUTES), said::toString);
		return said;
	}
}
