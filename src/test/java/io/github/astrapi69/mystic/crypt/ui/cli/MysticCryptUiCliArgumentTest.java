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
package io.github.astrapi69.mystic.crypt.ui.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import picocli.CommandLine;

/**
 * What {@code java -jar mystic-crypt-ui.jar --cli} answers when it cannot use an argument, through
 * {@link MysticCryptUiCli#execute(String...)}, the call {@code --cli} makes: picocli's parse
 * errors, their suggestions, and the arguments that start with {@code @}
 */
class MysticCryptUiCliArgumentTest
{

	/** Stands for the path of a readable file in the arguments of a case */
	private static final String FILE = "{file}";

	/**
	 * An argument with two escape sequences, an operating system command ended by a bell, and
	 * picocli markup
	 */
	private static final String PAYLOAD = "x" + (char)0x1B + "[1A" + (char)0x1B + "[2Ky "
		+ (char)0x1B + "]0;z" + (char)0x07 + "@|bold,red MARK|@";

	/** The same argument as an answer shows it */
	private static final String SHOWN = "x?[1A?[2Ky ?]0;z?@|bold,red MARK|@";

	@TempDir
	Path directory;

	/** What one call printed and returned */
	record Answer(int exitCode, String standardOutput, String standardError) {
	}

	static Stream<Arguments> argumentsTheCommandLineCannotUse()
	{
		return Stream.of(
			Arguments.of("an unknown option", new String[] { "checksum", "--" + PAYLOAD, FILE },
				"Unknown option: '--" + SHOWN + "'"),
			Arguments.of("an unknown short option",
				new String[] { "checksum", "-" + PAYLOAD, FILE }, SHOWN),
			Arguments.of("an argument no parameter takes",
				new String[] { "checksum", FILE, PAYLOAD },
				"Unmatched argument at index 2: '" + SHOWN + "'"),
			Arguments.of("a value an int option cannot take",
				new String[] { "keygen", "--size", PAYLOAD }, "'" + SHOWN + "'"),
			Arguments.of("a value an enum option cannot take",
				new String[] { "hash", "--algorithm", PAYLOAD, "--password-stdin" },
				"'" + SHOWN + "'"),
			Arguments.of("an unknown command near a real one, with its suggestions",
				new String[] { "checksun" + PAYLOAD, FILE }, "'checksun" + SHOWN + "'"),
			Arguments.of("an unknown option near a real one, with its suggestions",
				new String[] { "checksum", "--hmax" + PAYLOAD, FILE },
				"Unknown option: '--hmax" + SHOWN + "'"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("argumentsTheCommandLineCannotUse")
	@DisplayName("--cli shows an argument it cannot use as it is written, on exit code 2")
	void parseError_showsTheArgumentAsWritten(String description, String[] arguments,
		String expected) throws IOException
	{
		Answer answer = run(withTheFile(arguments));

		assertEquals(2, answer.exitCode(), "a parse error keeps exit code 2: " + answer);
		assertTrue(answer.standardError().contains(expected),
			"the argument as it is written: " + answer);
		assertNoControlCharacters(answer.standardError());
		assertNoControlCharacters(answer.standardOutput());
	}

	@Test
	@DisplayName("a plugin's command answers an argument it cannot use as the library's commands do")
	void parseError_ofAPluginsCommand_showsTheArgumentAsWritten()
	{
		StringWriter errBuffer = new StringWriter();
		CommandLine commandLine = MysticCryptUiCli
			.newCommandLine(List.of(new MysticCryptUiCliTest.WorkingContribution()));
		commandLine.setErr(new PrintWriter(errBuffer, true));

		int exitCode = commandLine.execute("test-command", "--" + PAYLOAD);

		assertEquals(2, exitCode, "a parse error keeps exit code 2: " + errBuffer);
		assertTrue(errBuffer.toString().contains("Unknown option: '--" + SHOWN + "'"),
			"the argument as it is written: " + errBuffer);
		assertNoControlCharacters(errBuffer.toString());
	}

	@Test
	@EnabledOnOs(value = OS.LINUX, disabledReason = "the directory name holds characters Windows refuses")
	@DisplayName("--cli takes an argument @NAME whose NAME is a directory as it is written")
	void argument_startingWithAt_isAnArgumentAsWritten_whenItNamesADirectory() throws IOException
	{
		Path unreadable = Files.createDirectory(directory.resolve(PAYLOAD));

		Answer answer = run(withTheFile(new String[] { "checksum", "@" + unreadable, FILE }));

		assertEquals(2, answer.exitCode(),
			"an argument the command cannot use is exit code 2: " + answer);
		assertFalse(answer.standardError().contains("Could not read argument file"),
			"no file was read: " + answer);
		assertFalse(answer.standardError().contains("\tat "),
			"no stack trace reaches the user: " + answer);
		assertNoControlCharacters(answer.standardError());
		assertNoControlCharacters(answer.standardOutput());
	}

	@Test
	@DisplayName("--cli takes an argument @NAME as it is written, not as the content of NAME")
	void argument_startingWithAt_doesNotBringInTheFilesContent() throws IOException
	{
		Path argumentFile = Files.writeString(directory.resolve("args"), "--algorithm=MD5\n",
			StandardCharsets.UTF_8);

		Answer answer = run(withTheFile(new String[] { "checksum", "@" + argumentFile, FILE }));

		assertEquals(2, answer.exitCode(), "two files where the command takes one: " + answer);
		assertTrue(answer.standardError().contains("Unmatched argument at index 2"),
			"the argument after @NAME is the one too many: " + answer);
		assertFalse(answer.standardOutput().contains("MD5 digest of"),
			"the file's content was not taken: " + answer);
	}

	/**
	 * Runs one call the way {@code --cli} runs it, with an empty standard input, the output of both
	 * streams captured, and a plugins directory that does not exist
	 */
	private Answer run(final String... args)
	{
		InputStream originalIn = System.in;
		PrintStream originalOut = System.out;
		PrintStream originalErr = System.err;
		String originalPlugins = System.getProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();
		try
		{
			System.setProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY,
				new File(directory.toFile(), "no-plugins").getPath());
			System.setIn(new ByteArrayInputStream(new byte[0]));
			System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
			System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
			int exitCode = MysticCryptUiCli.execute(MysticCryptUiCli.stripCliArgument(
				Stream.concat(Stream.of(MysticCryptUiCli.CLI_ARGUMENT), Arrays.stream(args))
					.toArray(String[]::new)));
			return new Answer(exitCode, out.toString(StandardCharsets.UTF_8),
				err.toString(StandardCharsets.UTF_8));
		}
		finally
		{
			System.setIn(originalIn);
			System.setOut(originalOut);
			System.setErr(originalErr);
			if (originalPlugins == null)
			{
				System.clearProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
			}
			else
			{
				System.setProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY, originalPlugins);
			}
		}
	}

	private String[] withTheFile(final String[] arguments) throws IOException
	{
		Path file = directory.resolve("ok.txt");
		if (!Files.exists(file))
		{
			Files.writeString(file, "content\n", StandardCharsets.UTF_8);
		}
		return Arrays.stream(arguments).map(argument -> argument.replace(FILE, file.toString()))
			.toArray(String[]::new);
	}

	private static void assertNoControlCharacters(final String text)
	{
		assertFalse(text.chars().anyMatch(c -> c == 0x1B || c == 0x07 || c == 0x9B),
			"no escape, bell or CSI character: " + text);
	}
}
