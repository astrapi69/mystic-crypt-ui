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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@code scripts/installer-build-path.py}, which takes the directory of the build out of the
 * records IzPack writes into an installer (#920). IzPack keeps them as serialized Java objects, so
 * every installer here holds real ones, written by an {@link ObjectOutputStream} and read back by
 * an {@link ObjectInputStream}: a length that no longer fits its string would not survive that
 */
class InstallerBuildPathTest
{

	private static final File SCRIPT = new File("scripts/installer-build-path.py")
		.getAbsoluteFile();

	private static final String INFO = "resources/info";

	private static final String VARIABLES = "resources/vars";

	private static final String PACKS = "resources/packs.info";

	private static final String PACK = "resources/packs/pack-executables";

	private static final String BUILD_DIRECTORY = "/home/builder/mystic-crypt-ui";

	@TempDir
	Path directory;

	static Stream<Arguments> buildDirectories()
	{
		return Stream.of(Arguments.of("a usual directory", BUILD_DIRECTORY, "/"),
			Arguments.of("a directory of Windows", "C:\\Users\\builder\\mystic-crypt-ui", "\\"),
			Arguments.of("a name that is not ASCII", "/home/müller/mystic-crypt-ui", "/"),
			Arguments.of("a path longer than one byte can count",
				"/home/builder" + "/a-directory-of-26-letters".repeat(12), "/"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("buildDirectories")
	@DisplayName("every path under the build directory becomes relative to it, and nothing else changes")
	void remove_makesThePathsRelative(final String name, final String buildDirectory,
		final String separator) throws Exception
	{
		String below = buildDirectory + separator;
		Path installer = installer(records(below));
		Map<String, byte[]> before = entries(installer);

		Run run = run("remove", installer.toString(), buildDirectory);

		assertEquals(0, run.exit(), run.output());
		assertTrue(run.output().contains("4 paths"), run.output());
		Map<String, byte[]> after = entries(installer);
		Map<String, Object> expected = records("");
		for (Map.Entry<String, Object> record : expected.entrySet())
		{
			assertEquals(record.getValue(), deserialized(after.get(record.getKey())),
				record.getKey());
		}
		assertEquals(List.copyOf(before.keySet()), List.copyOf(after.keySet()),
			"the same entries in the same order");
		assertArrayEquals(before.get(PACK), after.get(PACK), "the packed files are not touched");
		assertEquals(0, run("check", installer.toString()).exit());
	}

	@Test
	@DisplayName("the build directory itself becomes the current directory")
	void remove_makesTheDirectoryItselfRelative() throws Exception
	{
		Map<String, Object> records = records(BUILD_DIRECTORY + "/");
		records.put(INFO, list(BUILD_DIRECTORY));
		Path installer = installer(records);

		Run run = run("remove", installer.toString(), BUILD_DIRECTORY);

		assertEquals(0, run.exit(), run.output());
		assertEquals(list("."), deserialized(entries(installer).get(INFO)));
	}

	static Stream<Arguments> installersThatAreRefused()
	{
		return Stream.of(
			Arguments.of("no path under the build directory", INFO, list("build/x-installer"),
				"/home/another/directory", "names no path under /home/another/directory"),
			Arguments.of("a path beside the build directory", INFO,
				list(BUILD_DIRECTORY + "-worktrees/x"), BUILD_DIRECTORY, INFO),
			Arguments.of("an absolute path somewhere else", VARIABLES, list("/opt/tools/x"),
				BUILD_DIRECTORY, "/opt/tools/x"),
			Arguments.of("an absolute path of Windows somewhere else", VARIABLES,
				list("D:\\tools\\x"), BUILD_DIRECTORY, "D:\\tools\\x"),
			Arguments.of("a path inside another text", INFO, list("file:" + BUILD_DIRECTORY + "/x"),
				BUILD_DIRECTORY, INFO));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("installersThatAreRefused")
	@DisplayName("an installer that would still name a directory is refused and left as it was")
	void remove_refuses_andLeavesTheInstallerAsItWas(final String name, final String record,
		final Object content, final String buildDirectory, final String named) throws Exception
	{
		Map<String, Object> records = records(BUILD_DIRECTORY + "/");
		records.put(record, content);
		Path installer = installer(records);
		byte[] before = Files.readAllBytes(installer);

		Run run = run("remove", installer.toString(), buildDirectory);

		assertNotEquals(0, run.exit(), run.output());
		assertTrue(run.output().contains(named), run.output());
		assertArrayEquals(before, Files.readAllBytes(installer));
		try (Stream<Path> files = Files.list(directory))
		{
			assertEquals(List.of(installer), files.toList(), "no file is left beside it");
		}
	}

	@ParameterizedTest(name = "without {0}")
	@ValueSource(strings = { INFO, VARIABLES, PACKS })
	@DisplayName("an installer without one of IzPack's records cannot be checked, which is a failure")
	void check_fails_whenARecordIsMissing(final String missing) throws Exception
	{
		Map<String, Object> records = records("");
		records.remove(missing);

		Run run = run("check", installer(records).toString());

		assertNotEquals(0, run.exit(), run.output());
		assertTrue(run.output().contains("holds no " + missing), run.output());
	}

	@Test
	@DisplayName("the check names the record that holds an absolute path")
	void check_namesTheRecord_whenItHoldsAnAbsolutePath() throws Exception
	{
		Map<String, Object> records = records("");
		records.put(PACKS, list("build/a", BUILD_DIRECTORY + "/build/b"));

		Run run = run("check", installer(records).toString());

		assertNotEquals(0, run.exit(), run.output());
		assertTrue(run.output().contains(PACKS), run.output());
		assertTrue(run.output().contains(BUILD_DIRECTORY + "/build/b"), run.output());
	}

	/** What IzPack writes, with every path that it takes from the build beginning as given */
	private static Map<String, Object> records(final String below)
	{
		Map<String, Object> records = new LinkedHashMap<>();
		records.put(INFO, list("app/mystic-crypt-ui", below + "build/distributions/installer"));
		Properties variables = new Properties();
		variables.setProperty("basedir", below + "build");
		variables.setProperty("appTitle", "mystic-crypt-ui");
		records.put(VARIABLES, variables);
		records.put(PACKS, list(below + "build/../LICENSE", 1072L, "$INSTALL_PATH/LICENSE",
			below + "build/signed/application.jar", 4711L));
		return records;
	}

	private static ArrayList<Object> list(final Object... values)
	{
		return new ArrayList<>(List.of(values));
	}

	private Path installer(final Map<String, Object> records) throws IOException
	{
		Path installer = directory.resolve("mystic-crypt-ui-9.9-installer.jar");
		try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(installer)))
		{
			zip.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
			zip.write("Manifest-Version: 1.0\r\n\r\n".getBytes(StandardCharsets.UTF_8));
			zip.putNextEntry(new ZipEntry("com/izforge/izpack/"));
			for (Map.Entry<String, Object> record : records.entrySet())
			{
				zip.putNextEntry(new ZipEntry(record.getKey()));
				zip.write(serialized(record.getValue()));
			}
			zip.putNextEntry(new ZipEntry(PACK));
			zip.write(new byte[] { 0x74, 0, 2, '/', 'x', 0, 1, 2, 3 });
		}
		return installer;
	}

	private static byte[] serialized(final Object value) throws IOException
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ObjectOutputStream objects = new ObjectOutputStream(bytes))
		{
			objects.writeObject(value);
		}
		return bytes.toByteArray();
	}

	private static Object deserialized(final byte[] bytes)
		throws IOException, ClassNotFoundException
	{
		try (ObjectInputStream objects = new ObjectInputStream(new ByteArrayInputStream(bytes)))
		{
			Object value = objects.readObject();
			assertEquals(-1, objects.read(), "nothing follows the object");
			return value;
		}
	}

	private static Map<String, byte[]> entries(final Path installer) throws IOException
	{
		Map<String, byte[]> entries = new LinkedHashMap<>();
		try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(installer)))
		{
			for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry())
			{
				entries.put(entry.getName(), zip.readAllBytes());
			}
		}
		return entries;
	}

	private static Run run(final String... arguments) throws Exception
	{
		List<String> command = new ArrayList<>(List.of("python3", "-I", SCRIPT.getPath()));
		command.addAll(List.of(arguments));
		Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
		assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the command ended: " + command);
		return new Run(process.exitValue(),
			new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
	}

	private record Run(int exit, String output) {
	}
}
