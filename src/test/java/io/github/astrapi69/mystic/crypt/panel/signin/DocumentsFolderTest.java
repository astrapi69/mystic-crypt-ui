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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The documents folder is found under the name the desktop gave it, and the home folder stands in
 * where there is none (#1613).
 */
class DocumentsFolderTest
{

	private static final String LINUX = "Linux";

	private static final Supplier<File> NOT_ASKED = () -> fail("only Windows is asked");

	@TempDir
	Path temporary;

	private File home;

	@BeforeEach
	void createTheHomeFolder() throws IOException
	{
		home = Files.createDirectories(temporary.resolve("home/.config")).getParent().toFile();
		Files.createDirectory(home.toPath().resolve("Documents"));
	}

	@ParameterizedTest(name = "{0} is {1}")
	@CsvSource(quoteCharacter = '\'', textBlock = """
		XDG_DOCUMENTS_DIR="$HOME/Dokumente",           Dokumente
		XDG_DOCUMENTS_DIR="$HOME/Dokumente/",          Dokumente
		XDG_DOCUMENTS_DIR="$HOME/Meine Dokumente",     Meine Dokumente
		XDG_DOCUMENTS_DIR="$HOME/Έγγραφα",            Έγγραφα
		XDG_DOCUMENTS_DIR="$HOME/work/papers",         work/papers
		XDG_DOCUMENTS_DIR="$HOME/a\\$b",               a$b
		'  XDG_DOCUMENTS_DIR = "$HOME/Dokumente"  ',   Dokumente
		""")
	@DisplayName("on Linux the folder has the name the desktop wrote down")
	void theNameTheDesktopWroteDown(final String line, final String folder) throws IOException
	{
		File documents = Files.createDirectories(home.toPath().resolve(folder)).toFile();
		userDirs(home.toPath().resolve(".config"), "# comment", "XDG_DESKTOP_DIR=\"$HOME/Desk\"",
			line);

		assertEquals(documents.getCanonicalFile(), onLinux(null).getCanonicalFile());
	}

	@Test
	@DisplayName("an absolute path may lie outside the home folder")
	void anAbsolutePath() throws IOException
	{
		Path elsewhere = Files.createDirectory(temporary.resolve("elsewhere"));
		String path = elsewhere.toFile().getAbsolutePath().replace('\\', '/');
		// on Windows an absolute path starts with a drive, which this file never holds
		assumeTrue(path.startsWith("/"));
		userDirs(home.toPath().resolve(".config"), "XDG_DOCUMENTS_DIR=\"" + path + "\"");

		assertEquals(elsewhere.toFile().getCanonicalFile(), onLinux(null).getCanonicalFile());
	}

	@Test
	@DisplayName("the last line that names the folder counts, and a comment does not")
	void theLastLineCounts() throws IOException
	{
		File last = Files.createDirectory(home.toPath().resolve("Last")).toFile();
		Files.createDirectory(home.toPath().resolve("First"));
		userDirs(home.toPath().resolve(".config"), "XDG_DOCUMENTS_DIR=\"$HOME/First\"",
			"XDG_DOCUMENTS_DIR=\"$HOME/Last\"", "#XDG_DOCUMENTS_DIR=\"$HOME/First\"");

		assertEquals(last, onLinux(null));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = {
			// how a user switches the folder off
			"XDG_DOCUMENTS_DIR=\"$HOME\"", "XDG_DOCUMENTS_DIR=\"$HOME/\"",
			// a folder that is not there
			"XDG_DOCUMENTS_DIR=\"$HOME/gone\"", "XDG_DOCUMENTS_DIR=\"/gone/for/good\"",
			// not in the form the file has
			"XDG_DOCUMENTS_DIR=\"Documents\"", "XDG_DOCUMENTS_DIR=\"$HOMEDocuments\"",
			"XDG_DOCUMENTS_DIR=\"$HOME/Documents", "XDG_DOCUMENTS_DIR=$HOME/Documents",
			"XDG_DOCUMENTS_DIR=\"\"", "XDG_DOCUMENTS_DIR", "XDG_MUSIC_DIR=\"$HOME/Documents\"",
			// never run, as a shell would
			"XDG_DOCUMENTS_DIR=\"$(echo $HOME/Documents)\"", "" })
	@DisplayName("a line that names no folder leaves the home folder")
	void aLineThatNamesNoFolder(final String line) throws IOException
	{
		userDirs(home.toPath().resolve(".config"), line);

		assertEquals(home.getCanonicalFile(), onLinux(null).getCanonicalFile());
	}

	@Test
	@DisplayName("a file named as the documents folder is no folder")
	void aFileIsNoFolder() throws IOException
	{
		Files.createFile(home.toPath().resolve("Papers"));
		userDirs(home.toPath().resolve(".config"), "XDG_DOCUMENTS_DIR=\"$HOME/Papers\"");

		assertEquals(home, onLinux(null));
	}

	@Test
	@DisplayName("without user-dirs.dirs it is the home folder, not a guessed Documents")
	void withoutTheFile()
	{
		assertEquals(home, onLinux(null));
	}

	@Test
	@DisplayName("bytes that are no text do not hide the line after them")
	void bytesThatAreNoText() throws IOException
	{
		File documents = Files.createDirectory(home.toPath().resolve("Dokumente")).toFile();
		Path file = home.toPath().resolve(".config/user-dirs.dirs");
		Files.write(file, new byte[] { (byte)0xff, (byte)0xfe, 0, '\n' });
		Files.writeString(file, "XDG_DOCUMENTS_DIR=\"$HOME/Dokumente\"\n", StandardCharsets.UTF_8,
			StandardOpenOption.APPEND);

		assertEquals(documents, onLinux(null));
	}

	@Test
	@DisplayName("a very long line does not hide the line after it")
	void aVeryLongLine() throws IOException
	{
		File documents = Files.createDirectory(home.toPath().resolve("Dokumente")).toFile();
		userDirs(home.toPath().resolve(".config"), "XDG_DOCUMENTS_DIR=\"" + "\\a b".repeat(100_000),
			"XDG_DOCUMENTS_DIR=\"$HOME/Dokumente\"");

		assertEquals(documents, onLinux(null));
	}

	@Test
	@DisplayName("XDG_CONFIG_HOME says where the file is, unless it is no absolute path")
	void theConfigHome() throws IOException
	{
		File inTheHome = Files.createDirectory(home.toPath().resolve("InTheHome")).toFile();
		File moved = Files.createDirectory(home.toPath().resolve("Moved")).toFile();
		Path configHome = Files.createDirectory(temporary.resolve("config"));
		userDirs(home.toPath().resolve(".config"), "XDG_DOCUMENTS_DIR=\"$HOME/InTheHome\"");
		userDirs(configHome, "XDG_DOCUMENTS_DIR=\"$HOME/Moved\"");

		assertEquals(moved, onLinux(configHome.toFile().getAbsolutePath()));
		assertEquals(inTheHome, onLinux("config"), "a relative path is ignored");
		assertEquals(inTheHome, onLinux(""), "an empty value is none");
	}

	@Test
	@DisplayName("macOS has Documents in the home folder in every language")
	void onMacOs()
	{
		assertEquals(new File(home, "Documents"),
			DocumentsFolder.find("Mac OS X", home, null, NOT_ASKED));
		assertTrue(new File(home, "Documents").delete());
		assertEquals(home, DocumentsFolder.find("Mac OS X", home, null, NOT_ASKED));
	}

	@Test
	@DisplayName("Windows is asked, and the home folder stands in for an answer of no use")
	void onWindows() throws IOException
	{
		File documents = Files.createDirectory(temporary.resolve("OneDrive-Documents")).toFile();

		assertEquals(documents, DocumentsFolder.find("Windows 11", home, null, () -> documents));
		assertEquals(home, DocumentsFolder.find("Windows 11", home, null, () -> null));
		assertEquals(home,
			DocumentsFolder.find("Windows 11", home, null, () -> new File(home, "gone")));
	}

	@Test
	@DisplayName("the folder of the user who runs the tests is there")
	void ofTheUser()
	{
		assertTrue(DocumentsFolder.ofTheUser().isDirectory());
	}

	private File onLinux(final String configHome)
	{
		return DocumentsFolder.find(LINUX, home, configHome, NOT_ASKED);
	}

	private static void userDirs(final Path folder, final String... lines) throws IOException
	{
		Files.writeString(folder.resolve("user-dirs.dirs"), String.join("\n", lines) + "\n");
	}
}
