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
package io.github.astrapi69.mystic.crypt.smoke;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.crypt.api.key.KeyFileFormat;
import io.github.astrapi69.crypt.api.key.KeyFormat;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.smoke.agent.LockData;
import io.github.astrapi69.mystic.crypt.smoke.agent.RoundTripData;
import io.github.astrapi69.mystic.crypt.smoke.agent.SmokePlan;

/**
 * The release smoke against an installed release (#1004): the installer of a published release is
 * installed unattended into a throwaway home, the application is started with the start line of the
 * desktop entry the installer wrote, and the smoke agent, given through {@code JAVA_TOOL_OPTIONS},
 * drives it from inside its JVM and writes what it saw. This test judges those lines and the exit
 * codes.
 * <p>
 * {@code -Duser.home} goes to both JVMs, the installer's and the application's: Java takes the home
 * from the password database, not from {@code $HOME}, and the throwaway home is the whole point.
 * The release is installed once and each test starts it from there, one process per start. The
 * application runs on the display of this test task, which it inherits, and so does
 * {@code xdotool}, which the agent runs to type the passwords.
 */
class ReleaseSmokeTest
{

	private static final String DESKTOP_ENTRY = ".local/share/applications/mystic-crypt-ui.desktop";
	private static final long INSTALL_MINUTES = 5;
	private static final long RUN_MINUTES = 8;
	private static final String END_LINE = "END File > Exit";

	/** The one refusal of a database with a password and a key file, whichever factor is wrong */
	private static final String REFUSAL_OF_A_WRONG_FACTOR = "The master password or the key file is wrong.";

	@TempDir
	static Path home;

	private static List<String> startLine;

	@BeforeAll
	static void installTheRelease() throws IOException, InterruptedException
	{
		install(Path.of(required("mystic.crypt.ui.release.smoke.installer")), home);
		startLine = DesktopEntry.startLine(home.resolve(DESKTOP_ENTRY));
	}

	@Test
	@DisplayName("TC-0150 and TC-0151: the release installs unattended, starts from its installed launcher with the "
		+ "sign-in dialog, Help > Info names its version, and File > Exit ends it")
	void theInstalledReleaseStartsNamesItsVersionAndEnds() throws IOException, InterruptedException
	{
		String version = required("mystic.crypt.ui.release.smoke.version");
		Properties plan = new Properties();
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.START);

		Run start = run("start", plan);

		assertAll(() -> start.assertEnded(),
			() -> assertEquals(List.of("SEEN S0 the dialog \"Enter your credentials\"",
				"SEEN S1 Version " + version, END_LINE), start.lines, start.evidence()));
	}

	@Test
	@DisplayName("TC-0011 to TC-0015: a database built by hand, with folders, entries, custom fields and attachments, "
		+ "is saved, the application ends, and a new process signs in and finds everything, shows an attachment "
		+ "and writes it out byte for byte")
	void aDatabaseBuiltByHandComesBackAfterARealRestart() throws IOException, InterruptedException
	{
		Path database = home.resolve("round-trip.mcrdb");
		Path attachments = Files.createDirectories(home.resolve("round-trip-attachments"));
		Path written = Files.createDirectories(home.resolve("round-trip-written"));
		byte[] text = RoundTripData.TEXT.getBytes(StandardCharsets.UTF_8);
		byte[] binary = RoundTripData.binaryContent();
		Files.write(attachments.resolve(RoundTripData.TEXT_NAME), text);
		Files.write(attachments.resolve(RoundTripData.BINARY_NAME), binary);
		Properties plan = new Properties();
		plan.setProperty(SmokePlan.DATABASE, database.toString());
		plan.setProperty(SmokePlan.ATTACHMENTS, attachments.toString());
		plan.setProperty(SmokePlan.WRITTEN, written.toString());
		plan.setProperty(SmokePlan.MASTER_SECRET, TestPasswords.throwaway());
		List<String> expectedData = new ArrayList<>();
		for (String folder : RoundTripData.FOLDERS)
		{
			for (int number = 1; number <= RoundTripData.ENTRIES_PER_FOLDER; number++)
			{
				String title = RoundTripData.title(folder, number);
				String password = TestPasswords.throwaway();
				plan.setProperty(SmokePlan.entryPasswordKey(title), password);
				expectedData.add(RoundTripData.entryLine(folder, title,
					RoundTripData.userName(folder, number), password,
					RoundTripData.url(folder, number), RoundTripData.notes(folder, number)));
				if (title.equals(RoundTripData.ENTRY_WITH_EXTRAS))
				{
					expectedData.addAll(extrasOf(folder, title));
				}
			}
		}

		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.BUILD);
		Run build = run("build", plan);
		long databaseBytes = Files.exists(database) ? Files.size(database) : -1;
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.VERIFY);
		Run verify = run("verify", plan);

		List<String> built = build.seen("S2");
		List<String> found = verify.seen("S3");
		List<String> foldersExpected = RoundTripData.FOLDERS.stream().map(RoundTripData::nodeLine)
			.toList();
		assertAll(() -> build.assertEnded(), () -> verify.assertEnded(),
			() -> assertTrue(databaseBytes > 0,
				"the first process wrote the database file, " + databaseBytes + " bytes\n"
					+ build.evidence()),
			() -> assertEquals(expectedData, dataOf(built),
				"S2, before the save: entries, custom fields and attachments are what was typed\n"
					+ build.evidence()),
			() -> assertTrue(built.containsAll(foldersExpected),
				"S2: the tree holds the three folders, " + built + "\n" + build.evidence()),
			() -> assertEquals(List.of("saved " + database.getFileName()),
				built.stream().filter(line -> line.startsWith("saved ")).toList(),
				build.evidence()),
			() -> assertEquals(expectedData, dataOf(found),
				"S3, after the restart: entries, custom fields and attachments are what was typed\n"
					+ verify.evidence()),
			() -> assertEquals(nodesOf(built), nodesOf(found),
				"S3: the tree has the folders it had when it was saved\n" + verify.evidence()),
			() -> assertEquals(attachmentLooks(),
				found.stream()
					.filter(line -> line.startsWith("shown ") || line.startsWith("content ")
						|| line.startsWith("proposed "))
					.toList(),
				"TC-0015: what the double click showed and what Save to proposed\n"
					+ verify.evidence()),
			() -> assertArrayEquals(text,
				Files.readAllBytes(written.resolve(RoundTripData.TEXT_NAME)),
				"Save to wrote the text attachment as it was attached"),
			() -> assertArrayEquals(binary,
				Files.readAllBytes(written.resolve(RoundTripData.BINARY_NAME)),
				"Save to wrote the binary attachment as it was attached"));
	}

	@Test
	@DisplayName("TC-0042 and TC-0043: a database with a master password and a key file, locked, stays locked "
		+ "while its key file is moved away (named, nothing created) and unlocks when it is back, and refuses "
		+ "foreign keys as PEM PKCS#1 and PEM PKCS#8 with the one message of a wrong factor")
	void aLockedDatabaseNamesAMovedKeyFileAndRefusesForeignKeys() throws Exception
	{
		Path foreignPkcs1 = home.resolve("foreign-pkcs1.pem");
		Path foreignPkcs8 = home.resolve("foreign-pkcs8.pem");
		writeForeignKeys(foreignPkcs1, foreignPkcs8);
		String entryPassword = TestPasswords.throwaway();
		Properties plan = lockPlan(SmokePlan.KEY_FILE, home.resolve("key-file.mcrdb"),
			entryPassword);
		plan.setProperty(SmokePlan.FOREIGN_PKCS1, foreignPkcs1.toString());
		plan.setProperty(SmokePlan.FOREIGN_PKCS8, foreignPkcs8.toString());

		Run run = run("key-file", plan);

		run.assertEnded();
		List<String> seen = run.seen("S4");
		String keyFile = valueOf(seen, "key file ");
		String whenOpen = valueOf(seen, "lock entry open ");
		String locked = valueOf(seen, "lock entry locked ");
		List<String> tree = LockData.tree(entryPassword);
		List<String> expected = new ArrayList<>();
		expected.add("key file " + keyFile);
		expected.add("saved key-file.mcrdb");
		expected.add("lock entry open " + whenOpen);
		tree.forEach(line -> expected.add("before " + line));
		expected.addAll(List.of("lock entry locked " + locked,
			"prompt asks for password true, key file true", "prompt key file " + keyFile,
			"key file moved away, it exists false", "refusal " + missingKeyFileMessage(keyFile),
			"key file exists after the refusal false", "lock entry after the refusal " + locked,
			"key file put back, it exists true", "unlocked, lock entry " + whenOpen));
		tree.forEach(line -> expected.add("after the first unlock " + line));
		for (String format : List.of("PEM PKCS#1", "PEM PKCS#8"))
		{
			expected.add("foreign " + format + " refusal " + REFUSAL_OF_A_WRONG_FACTOR);
			expected.add("foreign " + format + " lock entry " + locked);
		}
		expected.addAll(List.of("prompt key file again " + keyFile,
			"unlocked with its own key file " + LockData.keyFileName("S4")));
		tree.forEach(line -> expected.add("after the second unlock " + line));
		assertAll(() -> assertEquals(expected, seen, "the lines of S4\n" + run.evidence()),
			() -> assertEquals(home.resolve(".config/mystic-crypt-ui"),
				Path.of(keyFile).getParent(), "Create key file... wrote it into the profile"),
			() -> assertEquals(LockData.keyFileName("S4"),
				Path.of(keyFile).getFileName().toString()),
			() -> assertEquals("Lock workspace", whenOpen),
			() -> assertNotEquals(whenOpen, locked,
				"the lock entry says another thing while the database is locked"),
			() -> assertTrue(Files.exists(Path.of(keyFile)), "the key file is where it was"));
	}

	@Test
	@DisplayName("TC-0046: with 'Close a locked database after minutes' set to 1 in the settings dialog, a locked "
		+ "database is still open after 30 seconds, closed after the minute, and opening it asks for the master "
		+ "password and the key file, refuses either alone and opens with both")
	void aLockedDatabaseIsClosedAfterTheMinutesOfTheSettingAndOpensWithBothFactors()
		throws Exception
	{
		String entryPassword = TestPasswords.throwaway();
		Path database = home.resolve("locked.mcrdb");
		Properties plan = lockPlan(SmokePlan.LOCKED, database, entryPassword);

		Run run = run("locked", plan);

		run.assertEnded();
		List<String> seen = run.seen("S5");
		String keyFile = valueOf(seen, "key file ");
		String whenOpen = valueOf(seen, "lock entry open ");
		String locked = valueOf(seen, "lock entry locked ");
		String closed = valueOf(seen, "closed after ");
		int seconds = Integer.parseInt(closed.substring(0, closed.indexOf(' ')));
		System.out.println("MEASURED #1004 TC-0046 closed after " + closed);
		List<String> tree = LockData.tree(entryPassword);
		List<String> expectedBefore = new ArrayList<>();
		expectedBefore.addAll(
			List.of("key file " + keyFile, "saved locked.mcrdb", "lock entry open " + whenOpen));
		tree.forEach(line -> expectedBefore.add("before " + line));
		expectedBefore.addAll(List.of("setting Close a locked database after minutes 1",
			"lock entry locked " + locked, "after 30 seconds the database is still open, true"));
		List<String> afterTheClose = seen.subList(expectedBefore.size() + 1, seen.size());
		List<String> reopened = afterTheClose.stream()
			.filter(line -> !line.startsWith("sign-in offers the database ")
				&& !line.equals("the database was chosen with Browse..."))
			.toList();
		List<String> expectedReopened = new ArrayList<>();
		expectedReopened
			.add("sign-in offers the master password true, the key file true, " + keyFile);
		expectedReopened.addAll(List.of("the master password alone is refused: *",
			"the sign-in dialog is still open true", "the key file alone is refused: *",
			"the sign-in dialog is still open true",
			"signed in with both factors, lock entry " + whenOpen));
		tree.forEach(line -> expectedReopened.add("after reopen " + line));
		assertAll(
			() -> assertEquals(expectedBefore, seen.subList(0, expectedBefore.size()),
				"S5 up to the lock\n" + run.evidence()),
			() -> assertEquals(LockData.keyFileName("S5"),
				Path.of(keyFile).getFileName().toString()),
			() -> assertNotEquals(whenOpen, locked,
				"the lock entry says another thing while the database is locked"),
			() -> assertTrue(seconds >= 60 && seconds <= 150,
				"closed after " + seconds + " seconds: past the minute, and not much later\n"
					+ run.evidence()),
			() -> assertTrue(closed.matches("\\d+ seconds, lock entry .*, enabled false"), closed),
			() -> assertEquals(expectedReopened, withTheRefusalsWithoutTheirWords(reopened),
				"S5 after the close\n" + run.evidence()),
			() -> assertTrue(
				reopened.stream().filter(line -> line.contains(" is refused: "))
					.allMatch(line -> !line.endsWith(": ") && !line.endsWith(": null")),
				"each refusal says why: " + reopened),
			() -> assertEquals(1,
				afterTheClose.stream()
					.filter(line -> line.startsWith("sign-in offers the database ")).count(),
				run.evidence()),
			() -> assertTrue(
				settingsFile().replace(" ", "").contains("\"closeLockedAfterMinutes\":1"),
				"the settings file holds the minute the dialog set: " + settingsFile()));
	}

	/**
	 * A refusal line without what the application said, which the test does not know the words of
	 */
	private static List<String> withTheRefusalsWithoutTheirWords(final List<String> lines)
	{
		return lines.stream().map(line -> {
			int refusal = line.indexOf(" is refused: ");
			return refusal < 0 ? line : line.substring(0, refusal + " is refused: ".length()) + "*";
		}).toList();
	}

	private static String settingsFile()
	{
		try
		{
			return Files.readString(home.resolve(".config/mystic-crypt-ui/settings.json"),
				StandardCharsets.UTF_8);
		}
		catch (IOException failed)
		{
			return "(not readable: " + failed + ")";
		}
	}

	/**
	 * The plan of the two lock scenarios: a database in the throwaway home and the made-up secrets
	 */
	private static Properties lockPlan(final String scenario, final Path database,
		final String entryPassword)
	{
		Properties plan = new Properties();
		plan.setProperty(SmokePlan.SCENARIO, scenario);
		plan.setProperty(SmokePlan.DATABASE, database.toString());
		plan.setProperty(SmokePlan.MASTER_SECRET, TestPasswords.throwaway());
		plan.setProperty(SmokePlan.entryPasswordKey(LockData.ENTRY), entryPassword);
		return plan;
	}

	/**
	 * Two keys that open no database of this run: one as PEM PKCS#1, the format "Create key
	 * file..." writes, and one as PEM PKCS#8
	 */
	private static void writeForeignKeys(final Path pkcs1, final Path pkcs8) throws Exception
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
		PrivateKeyWriter.writeInPemFormat(KeyPairFactory.newKeyPair("RSA").getPrivate(),
			pkcs1.toFile());
		try (OutputStream out = Files.newOutputStream(pkcs8))
		{
			PrivateKeyWriter.write(KeyPairFactory.newKeyPair("RSA").getPrivate(), out,
				KeyFileFormat.PEM, KeyFormat.PKCS_8);
		}
	}

	/** What the application says when the key file of an unlock is not there */
	private static String missingKeyFileMessage(final String keyFile)
	{
		return "The key file " + keyFile + " is not there. It was moved or deleted, or it is on a "
			+ "drive that is not connected. Put it back at this path and try again.";
	}

	/** The rest of the first line that starts with the prefix */
	private static String valueOf(final List<String> lines, final String prefix)
	{
		return lines.stream().filter(line -> line.startsWith(prefix)).findFirst()
			.map(line -> line.substring(prefix.length())).orElseThrow(
				() -> new AssertionError("no line starts with '" + prefix + "': " + lines));
	}

	/** The custom fields and the attachments the entry gets, as the reader reports them, sorted */
	private static List<String> extrasOf(final String folder, final String title)
	{
		List<String> extras = new ArrayList<>();
		RoundTripData.PROPERTIES.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
			.forEach(property -> extras.add(
				RoundTripData.propertyLine(folder, title, property.getKey(), property.getValue())));
		List.of(RoundTripData.BINARY_NAME, RoundTripData.TEXT_NAME).stream().sorted()
			.forEach(name -> extras.add(RoundTripData.attachmentLine(folder, title, name)));
		return extras;
	}

	/** The lines of TC-0015, in the order the agent looks at the attachments */
	private static List<String> attachmentLooks()
	{
		return List.of("shown " + RoundTripData.TEXT_NAME,
			"content " + RoundTripData.TEXT_NAME + " " + RoundTripData.oneLine(RoundTripData.TEXT),
			"proposed " + RoundTripData.TEXT_NAME + " " + RoundTripData.TEXT_NAME,
			"shown " + RoundTripData.BINARY_NAME,
			"proposed " + RoundTripData.BINARY_NAME + " " + RoundTripData.BINARY_NAME);
	}

	private static List<String> dataOf(final List<String> lines)
	{
		return lines.stream().filter(line -> line.startsWith("entry ")
			|| line.startsWith("property ") || line.startsWith("attachment ")).toList();
	}

	private static List<String> nodesOf(final List<String> lines)
	{
		return lines.stream().filter(line -> line.startsWith("node ")).toList();
	}

	/** One start of the installed application: what it wrote, how it ended, what it printed */
	private static final class Run
	{
		private final boolean ended;
		private final int exitCode;
		private final List<String> lines;
		private final String log;

		private Run(final boolean ended, final int exitCode, final List<String> lines,
			final String log)
		{
			this.ended = ended;
			this.exitCode = exitCode;
			this.lines = lines;
			this.log = log;
		}

		/** The lines of one scenario, without their {@code SEEN <scenario> } */
		List<String> seen(final String scenario)
		{
			String prefix = "SEEN " + scenario + " ";
			return lines.stream().filter(line -> line.startsWith(prefix))
				.map(line -> line.substring(prefix.length())).toList();
		}

		void assertEnded()
		{
			assertAll(
				() -> assertTrue(ended,
					"the application did not end within " + RUN_MINUTES + " minutes\n"
						+ evidence()),
				() -> assertEquals(0, ended ? exitCode : -1, "exit code\n" + evidence()),
				() -> assertEquals(END_LINE,
					lines.isEmpty() ? "(no line)" : lines.get(lines.size() - 1),
					"the last line the agent wrote\n" + evidence()),
				() -> assertTrue(lines.stream().noneMatch(line -> line.startsWith("FAIL ")),
					"a scenario failed\n" + evidence()));
		}

		String evidence()
		{
			return "agent lines " + lines + "\napplication output:\n" + log;
		}
	}

	private static Run run(final String name, final Properties plan)
		throws IOException, InterruptedException
	{
		Path planFile = home.resolve("release-smoke-plan-" + name + ".properties");
		try (Writer writer = Files.newBufferedWriter(planFile, StandardCharsets.UTF_8))
		{
			plan.store(writer, null);
		}
		Path results = home.resolve("release-smoke-results-" + name + ".txt");
		Path log = home.resolve("application-" + name + ".log");
		Process application = start(planFile, results, log);
		boolean ended = application.waitFor(RUN_MINUTES, TimeUnit.MINUTES);
		if (!ended)
		{
			application.destroyForcibly().waitFor();
		}
		List<String> lines = Files.exists(results)
			? Files.readAllLines(results, StandardCharsets.UTF_8)
			: List.of();
		return new Run(ended, ended ? application.exitValue() : -1, lines, contentOf(log));
	}

	private static void install(final Path installer, final Path home)
		throws IOException, InterruptedException
	{
		Path options = home.resolve("install.options");
		Files.writeString(options, "INSTALL_PATH=" + home.resolve("app/mystic-crypt-ui") + "\n",
			StandardCharsets.UTF_8);
		Process install = new ProcessBuilder(javaOfThisJvm(), "-Duser.home=" + home, "-jar",
			installer.toString(), "-options", options.toString()).redirectErrorStream(true)
				.redirectOutput(home.resolve("install.log").toFile()).start();
		boolean ended = install.waitFor(INSTALL_MINUTES, TimeUnit.MINUTES);
		if (!ended)
		{
			install.destroyForcibly().waitFor();
		}
		String log = contentOf(home.resolve("install.log"));
		assertTrue(ended,
			"the installer did not end within " + INSTALL_MINUTES + " minutes\n" + log);
		assertEquals(0, install.exitValue(), "the installer's exit code\n" + log);
	}

	private static Process start(final Path planFile, final Path results, final Path log)
		throws IOException
	{
		Path agent = Path.of(required("mystic.crypt.ui.release.smoke.agent"));
		List<String> toolOptions = List.of("-Duser.home=" + home,
			"-D" + SmokePlan.PROPERTY + "=" + planFile, "-javaagent:" + agent + "=" + results);
		toolOptions.forEach(option -> assertTrue(!option.contains(" ") && !option.contains("\""),
			"JAVA_TOOL_OPTIONS splits at a space and takes no quotes: " + option));
		ProcessBuilder builder = new ProcessBuilder(startLine).redirectErrorStream(true)
			.redirectOutput(log.toFile());
		builder.environment().put("JAVA_TOOL_OPTIONS", String.join(" ", toolOptions));
		return builder.start();
	}

	private static String javaOfThisJvm()
	{
		return ProcessHandle.current().info().command().orElseThrow(() -> new IllegalStateException(
			"the command of this JVM is not known, so no java to install with"));
	}

	private static String required(final String property)
	{
		String value = System.getProperty(property, "");
		assertTrue(!value.isBlank(),
			"the build gives " + property + "; run the task releaseSmokeTest");
		return value;
	}

	private static String contentOf(final Path log) throws IOException
	{
		return Files.exists(log)
			? Files.readString(log, StandardCharsets.UTF_8)
			: "(no " + log.getFileName() + ")";
	}
}
