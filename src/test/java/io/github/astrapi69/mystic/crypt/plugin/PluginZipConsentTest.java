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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The consent record of plugin zips the user accepted (#1093): what it keeps, what it reads back,
 * and that a corrupt file never counts as consent
 */
class PluginZipConsentTest
{

	private static final String FIRST = "a".repeat(64);

	private static final String SECOND = "0123456789abcdef".repeat(4);

	@TempDir
	Path directory;

	@Test
	@DisplayName("without a file nothing is accepted")
	void isAccepted_noFile_isFalse() throws Exception
	{
		assertFalse(PluginZipConsent.in(directory).isAccepted(FIRST));
	}

	@Test
	@DisplayName("an accepted SHA-256 is read back by a record opened later, and another one is not accepted")
	void accept_isReadBackAndAnotherZipAsksAgain() throws Exception
	{
		PluginZipConsent.in(directory).accept(FIRST);

		PluginZipConsent later = PluginZipConsent.in(directory);
		assertTrue(later.isAccepted(FIRST));
		assertFalse(later.isAccepted(SECOND), "a changed zip has another SHA-256 and asks again");
	}

	@Test
	@DisplayName("the file is the documented one: the header, then each SHA-256 in lower case on a line of its own")
	void accept_writesTheDocumentedFormat() throws Exception
	{
		PluginZipConsent record = PluginZipConsent.in(directory);
		record.accept(FIRST);
		record.accept(SECOND.toUpperCase());
		record.accept(FIRST);

		assertEquals("mystic-crypt-ui plugin zip consent v1\n" + FIRST + "\n" + SECOND + "\n", Files
			.readString(directory.resolve(PluginZipConsent.FILE_NAME), StandardCharsets.US_ASCII));
		assertTrue(record.isAccepted(SECOND.toUpperCase()), "either case names the same zip");
	}

	@Test
	@DisplayName("the directory is created when it does not exist, and no temporary file stays")
	void accept_createsTheDirectoryAndLeavesNothingBehind() throws Exception
	{
		Path missing = directory.resolve("not").resolve("yet");

		PluginZipConsent.in(missing).accept(FIRST);

		try (Stream<Path> files = Files.list(missing))
		{
			assertEquals(List.of(PluginZipConsent.FILE_NAME),
				files.map(file -> file.getFileName().toString()).toList());
		}
	}

	@ParameterizedTest(name = "a file with {0} is corrupt: it accepts nothing, even the valid entry in it, and the warning names why")
	@MethodSource("corruptFiles")
	void isAccepted_corruptFile_isFalse(final String description, final byte[] content,
		final String expectedWhy) throws Exception
	{
		Files.write(directory.resolve(PluginZipConsent.FILE_NAME), content);
		List<LogRecord> warnings = new CopyOnWriteArrayList<>();
		Handler collector = new Handler()
		{
			@Override
			public void publish(final LogRecord logRecord)
			{
				warnings.add(logRecord);
			}

			@Override
			public void flush()
			{
			}

			@Override
			public void close()
			{
			}
		};
		Logger logger = Logger.getLogger(PluginZipConsent.class.getName());
		logger.addHandler(collector);
		try
		{
			assertFalse(PluginZipConsent.in(directory).isAccepted(FIRST), description);
		}
		finally
		{
			logger.removeHandler(collector);
		}

		assertEquals(1, warnings.size(), description);
		String why = String.valueOf(warnings.get(0).getParameters()[1]);
		assertTrue(why.contains(expectedWhy), why);
	}

	static Stream<Arguments> corruptFiles()
	{
		String header = PluginZipConsent.HEADER;
		String headerOrEnd = "its header or its last line end";
		return Stream.of(Arguments.of("no content", new byte[0], headerOrEnd),
			Arguments.of("another header", ascii("something else\n" + FIRST + "\n"), headerOrEnd),
			Arguments.of("no header", ascii(FIRST + "\n"), headerOrEnd),
			Arguments.of("a future version",
				ascii("mystic-crypt-ui plugin zip consent v2\n" + FIRST + "\n"), headerOrEnd),
			Arguments.of("a line that is no SHA-256",
				ascii(header + "\n" + FIRST + "\nnot-a-hash\n"), "line 3 is no SHA-256"),
			Arguments.of("a short SHA-256",
				ascii(header + "\n" + FIRST + "\n" + "b".repeat(63) + "\n"),
				"line 3 is no SHA-256"),
			Arguments.of("an upper case SHA-256",
				ascii(header + "\n" + FIRST + "\n" + "B".repeat(64) + "\n"),
				"line 3 is no SHA-256"),
			Arguments.of("no final line end", ascii(header + "\n" + FIRST), headerOrEnd),
			Arguments.of("a carriage return", ascii(header + "\r\n" + FIRST + "\r\n"), headerOrEnd),
			Arguments.of("a blank line", ascii(header + "\n" + FIRST + "\n\n"),
				"line 3 is no SHA-256"),
			Arguments.of("a byte outside US-ASCII",
				concat(ascii(header + "\n" + FIRST + "\n"), new byte[] { (byte)0xC3, (byte)0xA4 }),
				"not US-ASCII"),
			Arguments.of("more than the largest size",
				new byte[(int)PluginZipConsent.MAXIMUM_FILE_SIZE + 1], "larger than"),
			Arguments.of(
				"exactly the largest size, of zeros, which is read and then refused by its content",
				new byte[(int)PluginZipConsent.MAXIMUM_FILE_SIZE], headerOrEnd),
			Arguments.of("one entry more than the maximum",
				entries(PluginZipConsent.MAXIMUM_ENTRIES + 1), "more than 1000 entries"));
	}

	@Test
	@DisplayName("the largest number of entries is still read, and every one of them is accepted")
	void isAccepted_maximumEntries_isRead() throws Exception
	{
		Files.write(directory.resolve(PluginZipConsent.FILE_NAME),
			entries(PluginZipConsent.MAXIMUM_ENTRIES));

		PluginZipConsent record = PluginZipConsent.in(directory);
		assertTrue(record.isAccepted(hashNumber(0)));
		assertTrue(record.isAccepted(hashNumber(PluginZipConsent.MAXIMUM_ENTRIES - 1)));
		assertThrows(IOException.class, () -> record.accept(FIRST),
			"one more entry would make the file corrupt");
	}

	@Test
	@DisplayName("accepting over a corrupt file starts a new record with that one entry")
	void accept_overACorruptFile_startsAgain() throws Exception
	{
		Path file = directory.resolve(PluginZipConsent.FILE_NAME);
		Files.write(file, ascii(PluginZipConsent.HEADER + "\n" + FIRST + "\nnot-a-hash\n"));

		PluginZipConsent record = PluginZipConsent.in(directory);
		record.accept(SECOND);

		assertTrue(record.isAccepted(SECOND));
		assertFalse(record.isAccepted(FIRST), "what stood in the corrupt file never counted");
		assertEquals(PluginZipConsent.HEADER + "\n" + SECOND + "\n",
			Files.readString(file, StandardCharsets.US_ASCII));
	}

	@Test
	@DisplayName("a path that is a directory cannot be read and is an error, not consent")
	void isAccepted_unreadableFile_throws() throws Exception
	{
		Files.createDirectory(directory.resolve(PluginZipConsent.FILE_NAME));

		IOException refused = assertThrows(IOException.class,
			() -> PluginZipConsent.in(directory).isAccepted(FIRST));
		assertTrue(refused.getMessage().contains("is no regular file"), refused.getMessage());
	}

	@Test
	@EnabledOnOs({ OS.LINUX, OS.MAC })
	@DisplayName("a consent file that is a link to a device is an error and is not read, since a link to /dev/zero would be read without end")
	void isAccepted_linkToADevice_throws() throws Exception
	{
		Files.createSymbolicLink(directory.resolve(PluginZipConsent.FILE_NAME),
			Path.of("/dev/null"));

		IOException refused = assertThrows(IOException.class,
			() -> PluginZipConsent.in(directory).isAccepted(FIRST));
		assertTrue(refused.getMessage().contains("is no regular file"), refused.getMessage());
	}

	@Test
	@EnabledOnOs({ OS.LINUX, OS.MAC })
	@DisplayName("a regular consent file of several gigabytes is corrupt, and only one byte over the largest size of it is read")
	void isAccepted_hugeRegularFile_isCorruptWithoutBeingReadWhole() throws Exception
	{
		Path file = directory.resolve(PluginZipConsent.FILE_NAME);
		try (RandomAccessFile sparse = new RandomAccessFile(file.toFile(), "rw"))
		{
			// sparse on the file systems these platforms use: it takes no disk space, and a read
			// of all of it would need an array larger than Java allows
			sparse.setLength(3L * 1024L * 1024L * 1024L);
		}

		assertFalse(PluginZipConsent.in(directory).isAccepted(FIRST));
	}

	@ParameterizedTest(name = "\"{0}\" is no SHA-256")
	@NullSource
	@ValueSource(strings = { "", "abc",
			"gggggggggggggggggggggggggggggggggggggggggggggggggggggggggggggggg",
			"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
			"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" })
	void accept_noSha256_isRefused(final String notAHash)
	{
		PluginZipConsent record = PluginZipConsent.in(directory);

		assertThrows(IllegalArgumentException.class, () -> record.accept(notAHash));
		assertThrows(IllegalArgumentException.class, () -> record.isAccepted(notAHash));
		assertFalse(Files.exists(directory.resolve(PluginZipConsent.FILE_NAME)));
	}

	private static byte[] ascii(final String text)
	{
		return text.getBytes(StandardCharsets.US_ASCII);
	}

	private static byte[] concat(final byte[] first, final byte[] second)
	{
		byte[] both = new byte[first.length + second.length];
		System.arraycopy(first, 0, both, 0, first.length);
		System.arraycopy(second, 0, both, first.length, second.length);
		return both;
	}

	private static byte[] entries(final int count)
	{
		return ascii(PluginZipConsent.HEADER + "\n"
			+ IntStream.range(0, count).mapToObj(PluginZipConsentTest::hashNumber)
				.collect(Collectors.joining("\n", "", "\n")));
	}

	private static String hashNumber(final int number)
	{
		return String.format("%064x", number);
	}

	@Test
	@DisplayName("withdraw takes back one acceptance and leaves the others")
	void withdraw_removesOnlyThatEntry() throws Exception
	{
		PluginZipConsent consent = PluginZipConsent.in(directory);
		String kept = "a".repeat(64);
		String taken = "b".repeat(64);
		consent.accept(kept);
		consent.accept(taken);

		consent.withdraw(taken);

		assertTrue(consent.isAccepted(kept));
		assertFalse(consent.isAccepted(taken));
	}

	@Test
	@DisplayName("withdrawing what was never accepted changes nothing")
	void withdraw_unknownEntry_changesNothing() throws Exception
	{
		PluginZipConsent consent = PluginZipConsent.in(directory);
		String kept = "a".repeat(64);
		consent.accept(kept);

		consent.withdraw("c".repeat(64));

		assertTrue(consent.isAccepted(kept));
	}
}
