/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.jar.JarFile;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.smoke.InstalledApplication.Run;
import io.github.astrapi69.mystic.crypt.smoke.agent.SmokePlan;
import io.github.astrapi69.mystic.crypt.smoke.agent.UpgradeData;

/**
 * The release smoke across an upgrade (#1004, the upgrade path of #998): the PREVIOUS release is
 * installed unattended into a throwaway home and, through its own windows, writes a database with a
 * master password, a folder with two entries and a KeePass file imported. Then the candidate is
 * installed over that installation, into the same directory and the same home, and opens what the
 * previous release wrote, in the profile the previous release left. The vaults are written in the
 * run and not taken from {@code compat/vaults}: those are written by a fixed old release through
 * the library, and the release a user upgrades from is the one before this.
 * <p>
 * The three starts run once, in the order of an upgrade; each test judges what it is about.
 */
class ReleaseSmokeUpgradeTest
{

	private static final String MASK = UpgradeData.MASK;

	@TempDir
	static Path home;

	private static final String MASTER = TestPasswords.throwaway();
	private static final String FIRST_PASSWORD = TestPasswords.throwaway();
	private static final String SECOND_PASSWORD = TestPasswords.throwaway();
	private static final String CHANGED_PASSWORD = TestPasswords.throwaway();

	private static String previousVersion;
	private static String candidateVersion;
	private static String installedBeforeTheUpgrade;
	private static String installedAfterTheUpgrade;
	private static Run written;
	private static Run opened;
	private static Run reopened;
	private static List<Path> olderPluginZip = List.of();

	@BeforeAll
	static void thePreviousReleaseWritesAndTheCandidateInstallsOverItAndOpens()
		throws IOException, InterruptedException
	{
		previousVersion = InstalledApplication
			.required("mystic.crypt.ui.release.smoke.previous.version");
		candidateVersion = InstalledApplication.required("mystic.crypt.ui.release.smoke.version");
		Properties plan = new Properties();
		plan.setProperty(SmokePlan.DATABASE, home.resolve("upgrade.mcrdb").toString());
		plan.setProperty(SmokePlan.MASTER_SECRET, MASTER);
		plan.setProperty(SmokePlan.KEEPASS_FILE,
			InstalledApplication.required("mystic.crypt.ui.release.smoke.keepass"));
		plan.setProperty(SmokePlan.KEEPASS_SECRET, TestPasswords.KEEPASSXC_FIXTURE);
		plan.setProperty(SmokePlan.entryPasswordKey(UpgradeData.FIRST), FIRST_PASSWORD);
		plan.setProperty(SmokePlan.entryPasswordKey(UpgradeData.SECOND), SECOND_PASSWORD);
		plan.setProperty(SmokePlan.entryPasswordKey(UpgradeData.SECOND_CHANGED), CHANGED_PASSWORD);

		InstalledApplication previous = InstalledApplication.install(
			Path.of(
				InstalledApplication.required("mystic.crypt.ui.release.smoke.previous.installer")),
			home, "previous");
		installedBeforeTheUpgrade = installedVersion();
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.UPGRADE_WRITE);
		written = previous.run("upgrade-write", plan, home);

		if (InstalledApplication.shipsItsPlugins(candidateVersion))
		{
			olderPluginZip = InstalledApplication.leaveAnOlderPluginZipIn(home);
		}
		InstalledApplication candidate = InstalledApplication.install(
			Path.of(InstalledApplication.required("mystic.crypt.ui.release.smoke.installer")), home,
			"candidate");
		installedAfterTheUpgrade = installedVersion();
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.UPGRADE_OPEN);
		opened = candidate.run("upgrade-open", plan, home);
		plan.setProperty(SmokePlan.SCENARIO, SmokePlan.UPGRADE_REOPEN);
		reopened = candidate.run("upgrade-reopen", plan, home);
	}

	@Test
	@DisplayName("S6: the previous release is installed, writes a database by hand with a KeePass import, and the "
		+ "installer of the candidate, run over the same directory, replaces it")
	void thePreviousReleaseWritesTheDatabaseAndTheCandidateReplacesIt()
	{
		List<String> dump = dumpOf(written.seen("S6"), "");
		assertAll(
			() -> assertEquals(previousVersion, installedBeforeTheUpgrade,
				"the installation holds the previous release before the upgrade"),
			() -> assertEquals(candidateVersion, installedAfterTheUpgrade,
				"the installation holds the candidate after its installer ran over it"),
			() -> written.assertEnded(),
			() -> assertTrue(written.seen("S6").contains("imported keepassxc-2.7.10-kdbx4.kdbx"),
				written.evidence()),
			() -> assertTrue(written.seen("S6").contains("saved upgrade.mcrdb"),
				written.evidence()),
			() -> assertTrue(
				dump.contains(
					UpgradeData.entryLine(UpgradeData.FIRST, UpgradeData.FIRST, FIRST_PASSWORD)),
				"the first entry the previous release wrote\n" + written.evidence()),
			() -> assertTrue(
				dump.contains(
					UpgradeData.entryLine(UpgradeData.SECOND, UpgradeData.SECOND, SECOND_PASSWORD)),
				"the second entry the previous release wrote\n" + written.evidence()));
	}

	@Test
	@DisplayName("the candidate has the plugins of its own installation, whatever the previous release left in the "
		+ "profile")
	void theCandidateHasThePluginsOfItsInstallation() throws IOException
	{
		opened.assertEnded();
		assertEquals(InstalledApplication.pluginsShippedIn(home, candidateVersion),
			InstalledApplication.pluginsUnpackedFor(home), opened.evidence());
	}

	@Test
	@DisplayName("the installer of the candidate removes the plugin zip of an older version and its signature")
	void theCandidateRemovesThePluginZipOfAnOlderVersion()
	{
		assumeTrue(InstalledApplication.shipsItsPlugins(candidateVersion),
			"release " + candidateVersion + " has no plugins in its installation");
		assertEquals(List.of(), olderPluginZip.stream().filter(Files::exists).toList());
	}

	@Test
	@DisplayName("TC-0152: the database the previous release wrote opens in the candidate, installed over it, "
		+ "and shows what the previous release showed")
	void aDatabaseOfThePreviousReleaseOpensInTheCandidate()
	{
		opened.assertEnded();
		assertEquals(dumpOf(written.seen("S6"), ""), dumpOf(opened.seen("S7"), "before "),
			"every folder, entry, custom field and attachment, as read in both releases\n"
				+ opened.evidence());
	}

	@Test
	@DisplayName("TC-0050: the protected custom field of the imported KeePass entry shows the mask in the "
		+ "Properties table of the candidate, and the plain one its value")
	void aProtectedValueIsMaskedInTheCandidate()
	{
		List<String> before = dumpOf(opened.seen("S7"), "before ");
		assertAll(
			() -> assertTrue(
				before.stream().anyMatch(line -> line.startsWith("property ") && line.endsWith(" | "
					+ UpgradeData.KEEPASS_TITLE + " | " + UpgradeData.PROTECTED_NAME + "=" + MASK)),
				"the protected field shows the mask\n" + opened.evidence()),
			() -> assertTrue(
				before.stream()
					.anyMatch(line -> line.startsWith("property ")
						&& line.endsWith(" | " + UpgradeData.KEEPASS_TITLE + " | "
							+ UpgradeData.PLAIN_NAME + "=" + UpgradeData.PLAIN_VALUE)),
				"the plain field shows its value\n" + opened.evidence()),
			() -> assertTrue(
				opened.seen("S7").contains("row " + UpgradeData.PROTECTED_NAME + " shows " + MASK),
				opened.evidence()));
	}

	@Test
	@DisplayName("TC-0051: Ctrl+C on the masked row, pressed through the X server, puts the mask on the "
		+ "clipboard and not the value")
	void copyingTheMaskedRowCopiesTheMask()
	{
		String copied = "copied "
			+ UpgradeData.copiedRow(UpgradeData.PROTECTED_NAME, MASK).replace("\t", "\\t");
		assertTrue(opened.seen("S7").contains(copied),
			"expected the line '" + copied + "'\n" + opened.evidence());
	}

	@Test
	@DisplayName("TC-0170: on the database of the previous release, one entry changed, saved, locked, unlocked, "
		+ "and the application ended and started again: the change is there and nothing else moved")
	void aChangeSurvivesSaveLockUnlockAndAReopen()
	{
		List<String> before = dumpOf(opened.seen("S7"), "before ");
		String original = UpgradeData.entryLine(UpgradeData.SECOND, UpgradeData.SECOND,
			SECOND_PASSWORD);
		List<String> expected = new ArrayList<>(before);
		int index = expected.indexOf(original);
		assertTrue(index >= 0, "the entry to change is in the dump\n" + opened.evidence());
		expected.set(index, UpgradeData.changedLine(CHANGED_PASSWORD));
		List<String> seen = opened.seen("S7");
		String locked = valueAfter(seen, "locked, lock entry ");
		String unlocked = valueAfter(seen, "unlocked, lock entry ");
		assertAll(() -> reopened.assertEnded(),
			() -> assertEquals(expected, dumpOf(seen, "after the unlock "),
				"after save, lock and unlock\n" + opened.evidence()),
			() -> assertEquals(expected, dumpOf(reopened.seen("S7"), "after the reopen "),
				"after the application ended and started again\n" + reopened.evidence()),
			() -> assertTrue(seen.contains("saved upgrade.mcrdb"), opened.evidence()),
			() -> assertNotEquals(locked, unlocked, "the lock entry changes with the lock"));
	}

	/** The lines the reader reported under a prefix, without it and without the other lines */
	private static List<String> dumpOf(final List<String> lines, final String prefix)
	{
		return lines.stream().filter(line -> line.startsWith(prefix))
			.map(line -> line.substring(prefix.length()))
			.filter(line -> line.startsWith("node ") || line.startsWith("entry ")
				|| line.startsWith("property ") || line.startsWith("attachment "))
			.toList();
	}

	private static String valueAfter(final List<String> lines, final String prefix)
	{
		return lines.stream().filter(line -> line.startsWith(prefix)).findFirst()
			.map(line -> line.substring(prefix.length())).orElseThrow(
				() -> new AssertionError("no line starts with '" + prefix + "': " + lines));
	}

	/** The version the installed application jar names in its manifest */
	private static String installedVersion() throws IOException
	{
		Path jar = home.resolve("app/mystic-crypt-ui/mystic-crypt-ui.jar");
		assertTrue(Files.exists(jar), "the installation has its application jar: " + jar);
		try (JarFile file = new JarFile(jar.toFile()))
		{
			return file.getManifest().getMainAttributes().getValue("Implementation-Version");
		}
	}
}
