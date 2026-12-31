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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A disk that has room for a part of the new database takes that part, and only the next write says
 * that it is full. A save that asks once whether something was written therefore took half a
 * database for a whole one and moved it onto the previous one.
 * <p>
 * The limit on the size of a file, which the shell sets for the program it starts, behaves the same
 * way: what fits is written, the rest is refused. So the save runs in a program of its own under
 * that limit, with the real files of the system
 */
@EnabledOnOs(value = OS.LINUX, disabledReason = "the unit of the limit is the one of bash on Linux")
class ASaveTheDiskCannotTakeInFullTest
{

	/** How many kilobytes a file may have, in the unit of {@code ulimit -f} */
	private static final int KILOBYTES = 1024;

	private static final int BYTES_THAT_FIT = KILOBYTES * 1024;

	/**
	 * The variables that make every JVM announce itself on standard error, before it says a word
	 */
	private static final List<String> JVM_ANNOUNCING_VARIABLES = List.of("JAVA_TOOL_OPTIONS",
		"_JAVA_OPTIONS", "JDK_JAVA_OPTIONS");

	private static final byte[] PREVIOUS = "the database that must survive"
		.getBytes(StandardCharsets.UTF_8);

	@ParameterizedTest(name = "{0} bytes more than fit")
	@ValueSource(ints = { 1, BYTES_THAT_FIT, 3 * BYTES_THAT_FIT })
	void aSaveThatDoesNotFit_isRefusedAndLeavesThePreviousDatabase(final int tooMany,
		@TempDir final File directory) throws Exception
	{
		File vault = aVaultIn(directory);

		String said = save(vault, BYTES_THAT_FIT + tooMany);

		assertNotEquals(SaveOfAGivenSize.WRITTEN, said, "a save that is cut short is no save, "
			+ "the database now has " + vault.length() + " bytes");
		assertTrue(said.startsWith(IOException.class.getName()), said);
		assertArrayEquals(PREVIOUS, Files.readAllBytes(vault.toPath()));
		assertArrayEquals(new String[] { vault.getName() }, directory.list(),
			"nothing half written stays behind");
	}

	@ParameterizedTest(name = "{0} bytes less than fit")
	@ValueSource(ints = { 0, 1, BYTES_THAT_FIT / 2 })
	void aSaveThatFits_isWrittenInFull(final int fewer, @TempDir final File directory)
		throws Exception
	{
		File vault = aVaultIn(directory);
		byte[] expected = new byte[BYTES_THAT_FIT - fewer];
		Arrays.fill(expected, SaveOfAGivenSize.CONTENT);

		String said = save(vault, expected.length);

		assertEquals(SaveOfAGivenSize.WRITTEN, said);
		assertArrayEquals(expected, Files.readAllBytes(vault.toPath()));
	}

	private static File aVaultIn(final File directory) throws IOException
	{
		return Files.write(new File(directory, "nearly-full.mcrdb").toPath(), PREVIOUS).toFile();
	}

	/** Saves so many bytes in a program that may write no larger file, and returns what it said */
	private static String save(final File vault, final int size)
		throws IOException, InterruptedException
	{
		ProcessBuilder builder = new ProcessBuilder("bash", "-c",
			"ulimit -f " + KILOBYTES + " && exec \"$@\"", "bash",
			ProcessHandle.current().info().command().orElse("java"), "-cp",
			System.getProperty("java.class.path"), SaveOfAGivenSize.class.getName(),
			vault.getAbsolutePath(), Integer.toString(size)).redirectErrorStream(true);
		JVM_ANNOUNCING_VARIABLES.forEach(builder.environment()::remove);
		Process program = builder.start();
		program.getOutputStream().close();
		String said = new String(program.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertTrue(program.waitFor(1, TimeUnit.MINUTES), said);
		assertEquals(0, program.exitValue(), said);
		return said.strip();
	}
}
