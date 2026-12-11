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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.assertj.swing.core.Robot;
import org.assertj.swing.fixture.DialogFixture;

/**
 * S4 of the release smoke, TC-0042 and TC-0043 (#1004): a database opened with a master password
 * and a key file is locked. Its key file is moved away, so the unlock names the missing file,
 * refuses and creates nothing at its path; the file is put back and the database unlocks. Then
 * foreign keys, a PEM PKCS#1 and a PEM PKCS#8 file the test made, are offered in place of the key
 * file, and the unlock refuses both with the one message that does not say which factor was wrong.
 */
final class KeyFileScenario
{

	private static final String SCENARIO = "S4";
	private static final String PULLED_OUT = "pulled-out-key-file.pem";

	private final Robot robot;
	private final SmokeReport report;
	private final SmokePlan plan;
	private final LockSteps lock;

	KeyFileScenario(final Robot robot, final SmokeReport report, final SmokePlan plan)
	{
		this.robot = robot;
		this.report = report;
		this.plan = plan;
		this.lock = new LockSteps(robot);
	}

	void run()
	{
		CombinedDatabase.Built built = CombinedDatabase.build(robot, report, SCENARIO, plan);
		String whenOpen = built.lockEntryWhenOpen();
		report.seen(SCENARIO, "lock entry open " + whenOpen);
		built.tree().forEach(line -> report.seen(SCENARIO, "before " + line));
		keyFileMovedAway(built.keyFile(), whenOpen);
		foreignKeys(built.keyFile(), whenOpen);
	}

	/** TC-0042: lock, move the key file away, unlock is refused naming it, put it back, unlock */
	private void keyFileMovedAway(final Path keyFile, final String whenOpen)
	{
		DialogFixture prompt = lock.lock();
		report.seen(SCENARIO, "lock entry locked " + lock.lockEntryText());
		report.seen(SCENARIO,
			"prompt asks for password " + lock.promptHas(prompt, LockSteps.PASSWORD_FIELD)
				+ ", key file " + lock.promptHas(prompt, LockSteps.KEY_FILE_FIELD));
		report.seen(SCENARIO, "prompt key file " + lock.keyFileOf(prompt));
		Path pulledOut = Path.of(System.getProperty("user.home")).resolve(PULLED_OUT);
		move(keyFile, pulledOut);
		report.seen(SCENARIO, "key file moved away, it exists " + Files.exists(keyFile));
		lock.typePassword(prompt, plan.masterPassword());
		report.seen(SCENARIO, "refusal " + lock.pressOkExpectingRefusal(prompt));
		report.seen(SCENARIO, "key file exists after the refusal " + Files.exists(keyFile));
		report.seen(SCENARIO, "lock entry after the refusal " + lock.lockEntryText());
		move(pulledOut, keyFile);
		report.seen(SCENARIO, "key file put back, it exists " + Files.exists(keyFile));
		prompt = lock.awaitPrompt();
		lock.typePassword(prompt, plan.masterPassword());
		lock.pressOkToUnlock(prompt, whenOpen);
		report.seen(SCENARIO, "unlocked, lock entry " + lock.lockEntryText());
		readTheTree("after the first unlock");
	}

	/** TC-0043: lock, offer each foreign key with the right password, refused alike, unlock */
	private void foreignKeys(final Path keyFile, final String whenOpen)
	{
		DialogFixture prompt = lock.lock();
		for (Map.Entry<String, String> foreign : List.of(
			Map.entry("PEM PKCS#1", SmokePlan.FOREIGN_PKCS1),
			Map.entry("PEM PKCS#8", SmokePlan.FOREIGN_PKCS8)))
		{
			lock.setKeyFile(prompt, plan.foreignKey(foreign.getValue()));
			lock.typePassword(prompt, plan.masterPassword());
			String refusal = lock.pressOkExpectingRefusal(prompt);
			report.seen(SCENARIO, "foreign " + foreign.getKey() + " refusal " + refusal);
			report.seen(SCENARIO,
				"foreign " + foreign.getKey() + " lock entry " + lock.lockEntryText());
			prompt = lock.awaitPrompt();
		}
		report.seen(SCENARIO, "prompt key file again " + lock.keyFileOf(prompt));
		lock.typePassword(prompt, plan.masterPassword());
		lock.pressOkToUnlock(prompt, whenOpen);
		report.seen(SCENARIO, "unlocked with its own key file " + keyFile.getFileName());
		readTheTree("after the second unlock");
	}

	private void readTheTree(final String when)
	{
		new VaultReader(robot, new VaultSteps(robot)).readEverything()
			.forEach(line -> report.seen(SCENARIO, when + " " + line));
	}

	private static void move(final Path from, final Path to)
	{
		try
		{
			Files.move(from, to);
		}
		catch (IOException failed)
		{
			throw new UncheckedIOException(
				"the key file could not be moved from " + from + " to " + to, failed);
		}
	}
}
