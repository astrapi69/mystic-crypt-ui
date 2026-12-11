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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.gson.JsonStringToObjectExtensions;
import io.github.astrapi69.mystic.crypt.app.file.JsonFileStore;
import io.github.astrapi69.mystic.crypt.app.file.KeyFilePathsNotRemovedException;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The remembered sign-in keeps, per database, the key file and the factors the last sign-in to it
 * used (#997), and it stays a file the release before it reads as before: the file is a persisted
 * format of this application.
 */
class TheRememberedSignInPerDatabaseTest
{

	/** A {@code memoizedSignin.json} as the release before this change writes it */
	private static final String TODAYS_FILE = """
		{
		  "selectedApplicationFilePath": "/home/user/vaults/second.mcrdb",
		  "applicationFilePaths": ["", "/home/user/vaults/first.mcrdb", "/home/user/vaults/second.mcrdb"],
		  "selectedKeyFilePath": "/home/user/keys/second-key.pem",
		  "keyFilePaths": ["", "/home/user/keys/first-key.pem", "/home/user/keys/second-key.pem"],
		  "withKeyFile": true,
		  "withMasterPw": true
		}
		""";

	@TempDir
	File directory;

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"a database with an entry offers its key file and both factors|true|true|false|true|true",
			"a database without an entry offers nothing|false|true|false|false|false",
			"a key file that is gone is not offered, the factors are|true|false|false|true|false",
			"the same database by a relative path finds its entry|true|true|true|true|true" })
	void choiceFor_offersWhatTheDatabaseWasOpenedWith(final String caseName, final boolean hasEntry,
		final boolean keyFileExists, final boolean lookedUpRelative, final boolean expectedEntry,
		final boolean expectedKeyFileKept) throws Exception
	{
		File database = new File(directory, "first.mcrdb");
		File keyFile = new File(directory, "first-key.pem");
		if (keyFileExists)
		{
			Files.writeString(keyFile.toPath(), "a key file");
		}
		Map<String, DatabaseSignInChoice> remembered = new HashMap<>();
		if (hasEntry)
		{
			remembered.put(database.getAbsolutePath(),
				DatabaseSignInChoice.builder().keyFilePath(keyFile.getAbsolutePath())
					.withKeyFile(true).withMasterPw(true).build());
		}
		Path workingDirectory = Path.of("").toAbsolutePath();
		Path databasePath = database.toPath().toAbsolutePath();
		// on Windows the temporary directory can lie on another drive than the working directory,
		// and no relative path leads from one drive to another
		assumeTrue(!lookedUpRelative || workingDirectory.getRoot().equals(databasePath.getRoot()),
			"a relative path needs the database on the drive of the working directory");
		String lookedUp = lookedUpRelative
			? workingDirectory.relativize(databasePath).toString()
			: database.getAbsolutePath();

		Optional<DatabaseSignInChoice> choice = RememberedKeyFileSupport.choiceFor(remembered,
			lookedUp);

		assertEquals(expectedEntry, choice.isPresent(), caseName);
		choice.ifPresent(found -> {
			assertEquals(expectedKeyFileKept ? keyFile.getAbsolutePath() : "",
				found.getKeyFilePath(), caseName);
			assertTrue(found.isWithKeyFile() && found.isWithMasterPw(), caseName);
		});
	}

	@Test
	@DisplayName("a null map and a blank path find nothing")
	void choiceFor_findsNothing_forNothing()
	{
		assertEquals(Optional.empty(), RememberedKeyFileSupport.choiceFor(null, "/a/b.mcrdb"));
		assertEquals(Optional.empty(), RememberedKeyFileSupport.choiceFor(new HashMap<>(), " "));
	}

	@Test
	@DisplayName("remember sets the entry of the database and keeps the entries of the others")
	void remember_replacesTheEntryOfOneDatabase_andKeepsTheOthers()
	{
		DatabaseSignInChoice firstChoice = DatabaseSignInChoice.builder()
			.keyFilePath("/keys/first.pem").withKeyFile(true).withMasterPw(true).build();
		DatabaseSignInChoice secondChoice = DatabaseSignInChoice.builder().keyFilePath("")
			.withKeyFile(false).withMasterPw(true).build();
		Map<String, DatabaseSignInChoice> before = new HashMap<>();
		before.put("/vaults/first.mcrdb", firstChoice);
		before.put("/vaults/./second.mcrdb", firstChoice);

		Map<String, DatabaseSignInChoice> after = RememberedKeyFileSupport.remember(before,
			"/vaults/second.mcrdb", secondChoice);

		assertEquals(2, after.size(), "the entry under the other spelling is replaced: " + after);
		assertEquals(firstChoice, after.get("/vaults/first.mcrdb"));
		assertEquals(secondChoice,
			after.get(Path.of("/vaults/second.mcrdb").toAbsolutePath().toString()),
			"the entry is kept under the absolute path, which on Windows starts with a drive: "
				+ after);
		assertEquals(2, before.size(), "the input is not changed");
	}

	@Test
	@DisplayName("today's memoizedSignin.json keeps the database, the key file and both checkboxes")
	void todaysFile_isReadUnchanged_withNoEntriesYet() throws Exception
	{
		File file = new File(directory, "memoizedSignin.json");
		Files.writeString(file.toPath(), TODAYS_FILE);

		MemoizedSigninModelBean read = JsonFileStore.read(file, MemoizedSigninModelBean.class)
			.orElseThrow();

		assertEquals("/home/user/vaults/second.mcrdb", read.getSelectedApplicationFilePath());
		assertEquals("/home/user/keys/second-key.pem", read.getSelectedKeyFilePath());
		assertTrue(read.isWithKeyFile());
		assertTrue(read.isWithMasterPw());
		assertEquals(3, read.getApplicationFilePaths().size());
		assertEquals(3, read.getKeyFilePaths().size());
		assertNotNull(read.getChoicesByDatabase(), "a file without entries reads as no entries");
		assertTrue(read.getChoicesByDatabase().isEmpty());

		MasterPwFileModelBean model = MasterPwFileModelBean.builder().build();
		model.merge(read);
		assertEquals("/home/user/keys/second-key.pem", model.getSelectedKeyFilePath());
		assertTrue(model.isWithKeyFile() && model.isWithMasterPw());
	}

	@Test
	@DisplayName("the file the new code writes keeps today's fields with today's meaning")
	void theWrittenFile_keepsTodaysFields_besideTheNewOne() throws Exception
	{
		File file = new File(directory, "memoizedSignin.json");
		Files.writeString(file.toPath(), TODAYS_FILE);
		MemoizedSigninModelBean read = JsonFileStore.read(file, MemoizedSigninModelBean.class)
			.orElseThrow();
		read.setChoicesByDatabase(
			RememberedKeyFileSupport.remember(null, "/home/user/vaults/second.mcrdb",
				DatabaseSignInChoice.builder().keyFilePath("/home/user/keys/second-key.pem")
					.withKeyFile(true).withMasterPw(true).build()));

		JsonFileStore.write(read, file, MemoizedSigninModelBean.class);

		Map<?, ?> written = JsonStringToObjectExtensions.toObject(Files.readString(file.toPath()),
			Map.class);
		Map<?, ?> before = JsonStringToObjectExtensions.toObject(TODAYS_FILE, Map.class);
		for (Object field : before.keySet())
		{
			assertEquals(before.get(field), written.get(field),
				"today's field " + field + " keeps its meaning");
		}
		assertTrue(written.containsKey("choicesByDatabase"));
		assertFalse(before.containsKey("choicesByDatabase"));
		assertEquals(before.size() + 1, written.size(), "nothing else is added: " + written);
	}

	@Test
	@DisplayName("with key files not remembered, the file read back holds no key file path and keeps the factors")
	void forgetKeyFiles_removesEveryKeyFilePath_andKeepsTheFactors() throws Exception
	{
		File file = new File(directory, "memoizedSignin.json");
		Files.writeString(file.toPath(), TODAYS_FILE);
		MemoizedSigninModelBean read = JsonFileStore.read(file, MemoizedSigninModelBean.class)
			.orElseThrow();
		read.setChoicesByDatabase(
			RememberedKeyFileSupport.remember(null, "/home/user/vaults/second.mcrdb",
				DatabaseSignInChoice.builder().keyFilePath("/home/user/keys/second-key.pem")
					.withKeyFile(true).withMasterPw(true).build()));
		JsonFileStore.write(read, file, MemoizedSigninModelBean.class);
		assertTrue(Files.readString(file.toPath()).contains("second-key.pem"), "the premise");

		assertTrue(RememberedKeyFileSupport.forgetKeyFiles(file));

		String text = Files.readString(file.toPath());
		assertFalse(text.contains("key.pem"), "no key file path anywhere in the file: " + text);
		MemoizedSigninModelBean back = JsonFileStore.read(file, MemoizedSigninModelBean.class)
			.orElseThrow();
		assertTrue(
			back.getSelectedKeyFilePath() == null || back.getSelectedKeyFilePath().isEmpty());
		assertEquals(java.util.List.of(""), back.getKeyFilePaths());
		DatabaseSignInChoice choice = back.getChoicesByDatabase()
			.get(Path.of("/home/user/vaults/second.mcrdb").toAbsolutePath().toString());
		assertEquals("", choice.getKeyFilePath());
		assertTrue(choice.isWithKeyFile() && choice.isWithMasterPw());
		assertEquals("/home/user/vaults/second.mcrdb", back.getSelectedApplicationFilePath(),
			"the database itself stays remembered");
		assertTrue(back.isWithKeyFile() && back.isWithMasterPw());
	}

	@Test
	@DisplayName("forgetting key files in a directory without a remembered sign-in writes nothing")
	void forgetKeyFiles_writesNothing_withoutAFile() throws Exception
	{
		File file = new File(directory, "memoizedSignin.json");

		assertFalse(RememberedKeyFileSupport.forgetKeyFiles(file));
		assertFalse(file.exists());
	}

	@Test
	@DisplayName("forgetting key files in a remembered sign-in that cannot be read says so and leaves the file")
	void forgetKeyFiles_reportsAFileThatCannotBeRead() throws Exception
	{
		File file = new File(directory, "memoizedSignin.json");
		String unreadable = "{\"selectedKeyFilePath\": \"/home/user/keys/a-key.pem\", ";
		Files.writeString(file.toPath(), unreadable);

		assertThrows(java.io.IOException.class,
			() -> RememberedKeyFileSupport.forgetKeyFiles(file));
		assertEquals(unreadable, Files.readString(file.toPath()), "nothing was written over it");
	}

	/** The six fields the release before this change reads its {@code memoizedSignin.json} into */
	@Data
	@NoArgsConstructor
	private static class SignInAsTheReleaseBeforeReadsIt implements java.io.Serializable
	{
		String selectedApplicationFilePath;

		java.util.List<String> applicationFilePaths;

		String selectedKeyFilePath;

		java.util.List<String> keyFilePaths;

		boolean withKeyFile;

		boolean withMasterPw;
	}

	@Test
	@DisplayName("the release before reads the file this one writes: no failure, its six fields kept")
	void aFileWrittenNow_isReadByTheReleaseBefore_throughItsOwnCall() throws Exception
	{
		File file = new File(directory, "memoizedSignin.json");
		MemoizedSigninModelBean written = JsonFileStore
			.read(writeTodaysFile(file), MemoizedSigninModelBean.class).orElseThrow();
		written.setChoicesByDatabase(
			RememberedKeyFileSupport.remember(null, "/home/user/vaults/second.mcrdb",
				DatabaseSignInChoice.builder().keyFilePath("/home/user/keys/second-key.pem")
					.withKeyFile(true).withMasterPw(true).build()));
		JsonFileStore.write(written, file, MemoizedSigninModelBean.class);
		assertTrue(Files.readString(file.toPath()).contains("choicesByDatabase"), "the premise");

		SignInAsTheReleaseBeforeReadsIt read = JsonStringToObjectExtensions
			.toObject(Files.readString(file.toPath()), SignInAsTheReleaseBeforeReadsIt.class);

		assertEquals("/home/user/vaults/second.mcrdb", read.getSelectedApplicationFilePath());
		assertEquals(java.util.List.of("", "/home/user/vaults/first.mcrdb",
			"/home/user/vaults/second.mcrdb"), read.getApplicationFilePaths());
		assertEquals("/home/user/keys/second-key.pem", read.getSelectedKeyFilePath());
		assertEquals(java.util.List.of("", "/home/user/keys/first-key.pem",
			"/home/user/keys/second-key.pem"), read.getKeyFilePaths());
		assertTrue(read.isWithKeyFile() && read.isWithMasterPw());
	}

	private static File writeTodaysFile(final File file) throws java.io.IOException
	{
		Files.writeString(file.toPath(), TODAYS_FILE);
		return file;
	}

	@Test
	@DisplayName("the copies kept aside as unreadable are found for both remembered files, nothing else is")
	void keptAsideCopies_listsTheUnreadableCopiesOfBothMemoFiles() throws Exception
	{
		File signinCopy = new File(directory, "memoizedSignin.json.unreadable-20261101T101010");
		File keePassCopy = new File(directory, "memoizedKeePass.json.unreadable-20261102T111111");
		Files.writeString(signinCopy.toPath(), "{");
		Files.writeString(keePassCopy.toPath(), "{");
		Files.writeString(new File(directory, "memoizedSignin.json").toPath(), "{}");
		Files.writeString(new File(directory, "settings.json.unreadable-20261103T121212").toPath(),
			"{");

		assertEquals(
			java.util.List.of(signinCopy, keePassCopy).stream()
				.sorted(java.util.Comparator.comparing(File::getPath)).toList(),
			RememberedKeyFileSupport.keptAsideCopies(directory));
		assertTrue(RememberedKeyFileSupport.keptAsideCopies(new File(directory, "none")).isEmpty());
	}

	@Test
	@DisplayName("forgetting key files in a remembered sign-in that cannot be written says so and leaves the file")
	void forgetKeyFiles_reportsAFileThatCannotBeWritten() throws Exception
	{
		File file = writeTodaysFile(new File(directory, "memoizedSignin.json"));
		org.junit.jupiter.api.Assumptions.assumeTrue(directory.setWritable(false),
			"the directory can be made read-only");
		try
		{
			org.junit.jupiter.api.Assumptions.assumeFalse(acceptsNewFiles(directory),
				"a read-only directory is enforced for this user");
			KeyFilePathsNotRemovedException reported = assertThrows(
				KeyFilePathsNotRemovedException.class,
				() -> RememberedKeyFileSupport.forgetKeyFiles(file));
			assertEquals(file, reported.getFile());
			assertEquals(KeyFilePathsNotRemovedException.Reason.NOT_WRITABLE, reported.getReason());
			assertEquals(TODAYS_FILE, Files.readString(file.toPath()), "the file is as it was");
		}
		finally
		{
			directory.setWritable(true);
		}
	}

	private static boolean acceptsNewFiles(final File directory)
	{
		try
		{
			File probe = new File(directory, "probe");
			boolean created = probe.createNewFile();
			probe.delete();
			return created;
		}
		catch (java.io.IOException refused)
		{
			return false;
		}
	}
}
