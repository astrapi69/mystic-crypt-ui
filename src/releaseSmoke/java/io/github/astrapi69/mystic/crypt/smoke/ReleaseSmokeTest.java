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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import io.github.astrapi69.mystic.crypt.smoke.InstalledApplication.Run;
import io.github.astrapi69.mystic.crypt.smoke.agent.LockData;
import io.github.astrapi69.mystic.crypt.smoke.agent.LookData;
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

	private static final String END_LINE = InstalledApplication.END_LINE;
	private static final String PROFILE = ".config/mystic-crypt-ui";

	/** The one refusal of a database with a password and a key file, whichever factor is wrong */
	private static final String REFUSAL_OF_A_WRONG_FACTOR = "The master password or the key file is wrong.";

	/** How S9 says whether the desktop view is on */
	private static final String IN_A_WINDOW = "the database stands in a window of the desktop view ";

	/** How S8 names the windows it finds, and the titles of the two that belong there */
	private static final String AT_THE_SIGN_IN = "windows at the sign-in ";
	private static final String AFTER_THE_SIGN_IN = "windows after the sign-in ";
	private static final String SIGN_IN_TITLE = "Enter your credentials";
	private static final String MAIN_TITLE = "mystic-crypt-ui";

	/** What {@code PaintedLook} of the agent writes about a window */
	private static final Pattern PAINTED = Pattern
		.compile("painted (?<most>\\p{XDigit}{6}) on (?<share>\\d+) percent, the look's background "
			+ "(?<background>\\p{XDigit}{6}), dark (?<dark>\\d+) percent, "
			+ "components of another look (?<others>.*) of (?<looked>\\d+)$");

	@TempDir
	static Path home;

	private static InstalledApplication application;

	@BeforeAll
	static void installTheRelease() throws IOException, InterruptedException
	{
		application = InstalledApplication
			.install(Path.of(required("mystic.crypt.ui.release.smoke.installer")), home, "latest");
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
			() -> assertNoStackTrace(build), () -> assertNoStackTrace(verify),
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

	@Test
	@DisplayName("TC-0180: a first start in a profile that does not exist comes up with the sign-in dialog in the "
		+ "default look (FlatLaf Light), no error window and no stack trace in the output; a database made "
		+ "through New... signs in, the main window opens in the same look, and the plugins are there")
	void aFirstStartInAProfileThatDoesNotExistComesUpInTheDefaultLook()
		throws IOException, InterruptedException
	{
		Path user = Files.createDirectory(home.resolve("first-start-user"));
		Path profile = user.resolve(PROFILE);
		boolean profileBefore = Files.exists(profile);

		Run run = run("first-start",
			lookPlan(user.resolve("first-start.mcrdb"), TestPasswords.throwaway(), ""), user);

		run.assertEnded();
		List<String> seen = run.seen("S8");
		assertAll(() -> assertFalse(profileBefore, "the profile did not exist before the start"),
			() -> assertTrue(Files.isDirectory(profile), "the start made its profile"),
			() -> assertEquals(
				InstalledApplication.pluginsShippedIn(home,
					required("mystic.crypt.ui.release.smoke.version")),
				InstalledApplication.pluginsUnpackedFor(user),
				"every plugin of the installation is unpacked for the new user\n" + run.evidence()),
			() -> assertEquals(6, seen.size(),
				"the sign-in dialog, the main window, each as painted, with the windows showing\n"
					+ run.evidence()),
			() -> assertTheLook(seen.get(0), "sign-in dialog ", LookData.DEFAULT, run),
			() -> assertPainted(seen.get(1), "sign-in dialog ", LookData.DEFAULT, run),
			() -> assertTheOnlyWindow(SIGN_IN_TITLE, seen.get(2), AT_THE_SIGN_IN, run),
			() -> assertTheLook(seen.get(3), "main window ", LookData.DEFAULT, run),
			() -> assertPainted(seen.get(4), "main window ", LookData.DEFAULT, run),
			() -> assertTheOnlyWindow(MAIN_TITLE, seen.get(5), AFTER_THE_SIGN_IN, run),
			() -> assertNoStackTrace(run));
	}

	@Test
	@DisplayName("TC-0181 and TC-0182: a look chosen in View > Look and Feel is the look the next start comes up in, "
		+ "the sign-in dialog and the main window alike and with no mixed look: FlatLaf Dark, FlatLaf Light, "
		+ "Nimbus and Metal, each saved by one start and applied by the next")
	void aLookChosenInTheViewMenuIsTheLookOfTheNextStart() throws IOException, InterruptedException
	{
		Path user = Files.createDirectory(home.resolve("looks-user"));
		Path database = user.resolve("looks.mcrdb");
		String masterSecret = TestPasswords.throwaway();
		List<LookData> chosen = LookData.CHOICES;
		for (int start = 0; start <= chosen.size(); start++)
		{
			LookData saved = start == 0 ? LookData.DEFAULT : chosen.get(start - 1);
			LookData next = start < chosen.size() ? chosen.get(start) : null;
			String name = "look-" + start;

			Run run = run(name,
				lookPlan(database, masterSecret, next == null ? "" : next.menuText()), user);

			run.assertEnded();
			List<String> seen = run.seen("S8");
			assertAll(name + ", saved " + saved.menuText(),
				() -> assertEquals(next == null ? 6 : 7, seen.size(), run.evidence()),
				() -> assertTheLook(seen.get(0), "sign-in dialog ", saved, run),
				() -> assertPainted(seen.get(1), "sign-in dialog ", saved, run),
				() -> assertTheOnlyWindow(SIGN_IN_TITLE, seen.get(2), AT_THE_SIGN_IN, run),
				() -> assertTheLook(seen.get(3), "main window ", saved, run),
				() -> assertPainted(seen.get(4), "main window ", saved, run),
				() -> assertTheOnlyWindow(MAIN_TITLE, seen.get(5), AFTER_THE_SIGN_IN, run),
				() -> assertNoStackTrace(run), () -> {
					if (next != null)
					{
						assertTheLook(seen.get(6), "chose " + next.menuText() + " ", next, run);
					}
				});
		}
	}

	@Test
	@DisplayName("TC-0111, TC-0112 and TC-0120: the view and the look chosen in the settings dialog are the ones the "
		+ "next start comes up in, there and back, and at a restart the caret is in the master password field, "
		+ "where the typed password and Enter sign in")
	void aViewAndALookChosenInTheSettingsAreThoseOfTheNextStart()
		throws IOException, InterruptedException
	{
		Path user = Files.createDirectory(home.resolve("settings-user"));
		Path database = user.resolve("settings.mcrdb");
		String masterSecret = TestPasswords.throwaway();
		LookData dark = LookData.CHOICES.get(0);

		Run first = run("settings-1",
			settingsPlan(database, masterSecret, "DESKTOP_PANE", dark.menuText()), user);
		first.assertEnded();
		List<String> seenFirst = first.seen("S9");
		assertAll("the first start",
			() -> assertEquals(5, seenFirst.size(),
				"the sign-in dialog, the main window and what was chosen\n" + first.evidence()),
			() -> assertTheLook(seenFirst.get(0), "sign-in dialog ", LookData.DEFAULT, first),
			() -> assertTheLook(seenFirst.get(1), "main window ", LookData.DEFAULT, first),
			() -> assertEquals("main window " + IN_A_WINDOW + false, seenFirst.get(2)),
			() -> assertTheLook(seenFirst.get(3),
				"chose DESKTOP_PANE and " + dark.menuText() + ", ", dark, first),
			() -> assertEquals(
				"chose DESKTOP_PANE and " + dark.menuText() + ", " + IN_A_WINDOW + true,
				seenFirst.get(4)));

		Run second = run("settings-2",
			settingsPlan(database, masterSecret, "APPLICATION_PANEL", LookData.DEFAULT.menuText()),
			user);
		second.assertEnded();
		assertARestartIn(second, dark, true, 2);

		Run third = run("settings-3", settingsPlan(database, masterSecret, "", ""), user);
		third.assertEnded();
		assertARestartIn(third, LookData.DEFAULT, false, 0);
	}

	/**
	 * A restart of S9 comes up in the look and the view saved before it and signs in with the
	 * keyboard alone
	 */
	private static void assertARestartIn(final Run run, final LookData look,
		final boolean inAWindow, final int linesOfTheNextChoice)
	{
		List<String> seen = run.seen("S9");
		assertAll("the restart in " + look.menuText(),
			() -> assertEquals(5 + linesOfTheNextChoice, seen.size(), run.evidence()),
			() -> assertTheLook(seen.get(0), "sign-in dialog ", look, run),
			() -> assertEquals("the caret is in the master password field", seen.get(1),
				run.evidence()),
			() -> assertEquals("Enter signed in", seen.get(2), run.evidence()),
			() -> assertTheLook(seen.get(3), "main window ", look, run),
			() -> assertEquals("main window " + IN_A_WINDOW + inAWindow, seen.get(4),
				run.evidence()),
			() -> assertNoStackTrace(run));
	}

	/** The plan of S9: the look and the view to choose, none for empty texts */
	private static Properties settingsPlan(final Path database, final String masterSecret,
		final String viewChoice, final String lookChoice)
	{
		Properties plan = lookPlan(database, masterSecret, lookChoice);
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.SETTINGS);
		plan.setProperty(SmokePlan.VIEW_CHOICE, viewChoice);
		return plan;
	}

	/**
	 * The plan of S8: the database in the profile of the start, which the first start creates, and
	 * the look to choose, none for an empty text
	 */
	private static Properties lookPlan(final Path database, final String masterSecret,
		final String lookChoice)
	{
		Properties plan = new Properties();
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.LOOK);
		plan.setProperty(SmokePlan.DATABASE, database.toString());
		plan.setProperty(SmokePlan.MASTER_SECRET, masterSecret);
		if (!lookChoice.isEmpty())
		{
			plan.setProperty(SmokePlan.LOOK_CHOICE, lookChoice);
		}
		return plan;
	}

	/**
	 * A line of S8 names the look and feel class of the look and every UI class it reports comes
	 * from the package of that look: a window in a mixed look has components from another package
	 */
	private static void assertTheLook(final String line, final String prefix, final LookData look,
		final Run run)
	{
		String expectedStart = prefix + "look " + look.lookClass() + " | name ";
		assertTrue(line.startsWith(expectedStart), "expected a line that starts '" + expectedStart
			+ "', the agent wrote '" + line + "'\n" + run.evidence());
		List<String> uiClasses = java.util.Arrays.stream(line.split(" \\| "))
			.filter(part -> part.contains(" UI "))
			.map(part -> part.substring(part.indexOf(" UI ") + 4)).toList();
		assertFalse(uiClasses.isEmpty(), "the line reports no UI class: " + line);
		uiClasses.forEach(uiClass -> assertTrue(uiClass.startsWith(look.componentPackage()),
			uiClass + " is not drawn by the look " + look.lookClass() + ", the line is '" + line
				+ "'\n" + run.evidence()));
	}

	/**
	 * A window as painted on the screen is in the look: the background of the look's panels is its
	 * most frequent colour and covers more than half of it, it is dark in a dark look and light in
	 * a light one, and no component in it, nor an entry of its menus, is drawn by another look
	 */
	private static void assertPainted(final String line, final String prefix, final LookData look,
		final Run run)
	{
		Matcher painted = PAINTED.matcher(line);
		assertTrue(line.startsWith(prefix) && painted.find(),
			"no line of what " + prefix + "looks like: '" + line + "'\n" + run.evidence());
		assertAll(line,
			() -> assertEquals(painted.group("background"), painted.group("most"),
				"the most frequent colour is the background of " + look.menuText()),
			() -> assertTrue(Integer.parseInt(painted.group("share")) > 50,
				"the background covers more than half of the window"),
			() -> assertEquals(look.dark(), Integer.parseInt(painted.group("dark")) > 50,
				look.menuText() + " is " + (look.dark() ? "dark" : "light")),
			() -> assertEquals("none", painted.group("others")),
			() -> assertTrue(Integer.parseInt(painted.group("looked")) > 10,
				"the components of the window were looked at"));
	}

	/**
	 * One window is showing and no other: whatever the application has to say about its start, a
	 * plugin that did not load or a file it could not read, it says in a window of its own
	 */
	private static void assertTheOnlyWindow(final String title, final String line,
		final String prefix, final Run run)
	{
		assertTrue(
			line.startsWith(prefix) && !line.contains(" | ") && line.endsWith(" '" + title + "'"),
			"'" + title + "' is the only window: " + line + "\n" + run.evidence());
	}

	private static void assertNoStackTrace(final Run run)
	{
		assertTrue(run.log.lines().noneMatch(line -> line.contains("Exception")),
			"the application printed a stack trace\n" + run.evidence());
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

	private static Run run(final String name, final Properties plan)
		throws IOException, InterruptedException
	{
		return application.run(name, plan, home);
	}

	private static Run run(final String name, final Properties plan, final Path user)
		throws IOException, InterruptedException
	{
		return application.run(name, plan, user);
	}

	private static String required(final String property)
	{
		return InstalledApplication.required(property);
	}
}
