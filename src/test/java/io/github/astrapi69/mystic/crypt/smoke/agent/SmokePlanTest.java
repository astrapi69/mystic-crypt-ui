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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The plan the test hands to the agent in the application's JVM (#1004)
 */
class SmokePlanTest
{

	@Test
	void read_givesTheValuesOfTheFile_inUtf8(@TempDir final Path directory) throws IOException
	{
		Path file = directory.resolve("plan.properties");
		String title = "Bank entry 1";
		String master = TestPasswords.throwaway();
		String entry = TestPasswords.throwaway();
		Files.writeString(file,
			"scenario=verify\n" + SmokePlan.MASTER_SECRET + "=" + master + "\n"
				+ SmokePlan.entryPasswordKey(title).replace(" ", "\\ ") + "=" + entry + "\n"
				+ "database=/tmp/dä/round-trip.mcrdb\n",
			StandardCharsets.UTF_8);

		SmokePlan plan = SmokePlan.read(file);

		assertEquals(SmokePlan.VERIFY, plan.scenario());
		assertEquals(master, plan.masterPassword());
		assertEquals(entry, plan.entryPassword(title));
		assertEquals(Path.of("/tmp/dä/round-trip.mcrdb"), plan.database());
	}

	@Test
	void aMissingKey_saysWhichOne(@TempDir final Path directory) throws IOException
	{
		Path file = directory.resolve("plan.properties");
		Files.writeString(file, "scenario=build\n", StandardCharsets.UTF_8);
		SmokePlan plan = SmokePlan.read(file);

		IllegalStateException refused = assertThrows(IllegalStateException.class,
			plan::masterPassword);

		assertTrue(refused.getMessage().contains(SmokePlan.MASTER_SECRET), refused.getMessage());
	}

	@Test
	void aMissingFile_isAnErrorNamingTheFile(@TempDir final Path directory)
	{
		Path missing = directory.resolve("none.properties");

		Exception refused = assertThrows(java.io.UncheckedIOException.class,
			() -> SmokePlan.read(missing));

		assertTrue(refused.getMessage().contains("none.properties"), refused.getMessage());
	}

	@Test
	void foreignKey_givesThePathOfTheKeyFileUnderItsKey(@TempDir final Path directory)
		throws IOException
	{
		Path file = directory.resolve("plan.properties");
		Files.writeString(
			file, "scenario=" + SmokePlan.KEY_FILE + "\n" + SmokePlan.FOREIGN_PKCS1
				+ "=/tmp/one.pem\n" + SmokePlan.FOREIGN_PKCS8 + "=/tmp/two.pem\n",
			StandardCharsets.UTF_8);

		SmokePlan plan = SmokePlan.read(file);

		assertEquals(SmokePlan.KEY_FILE, plan.scenario());
		assertEquals(Path.of("/tmp/one.pem"), plan.foreignKey(SmokePlan.FOREIGN_PKCS1));
		assertEquals(Path.of("/tmp/two.pem"), plan.foreignKey(SmokePlan.FOREIGN_PKCS8));
	}

	@Test
	void theChoices_areThoseOfTheFile_andEmptyWhenItNamesNone(@TempDir final Path directory)
		throws IOException
	{
		Path choosing = directory.resolve("choosing.properties");
		Files.writeString(
			choosing, "scenario=" + SmokePlan.SETTINGS + "\n" + SmokePlan.VIEW_CHOICE
				+ "=DESKTOP_PANE\n" + SmokePlan.LOOK_CHOICE + "=FlatLaf Dark\n",
			StandardCharsets.UTF_8);
		Path reading = directory.resolve("reading.properties");
		Files.writeString(reading, "scenario=" + SmokePlan.SETTINGS + "\n", StandardCharsets.UTF_8);

		SmokePlan withChoices = SmokePlan.read(choosing);
		SmokePlan without = SmokePlan.read(reading);

		assertEquals("DESKTOP_PANE", withChoices.viewChoice());
		assertEquals("FlatLaf Dark", withChoices.lookChoice());
		assertEquals("", without.viewChoice());
		assertEquals("", without.lookChoice());
	}

	@Test
	void lockData_makesTheLineTheReaderReports()
	{
		String password = TestPasswords.throwaway();

		assertEquals(
			RoundTripData.entryLine("Lock folder", "Lock entry", "lock user", password,
				"https://lock.example.org/", "kept while the database is locked"),
			LockData.entryLine(password));
		assertEquals("node Lock folder", LockData.folderLine());
	}
}
