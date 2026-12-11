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

import java.nio.file.Path;
import java.util.List;

import org.assertj.swing.core.Robot;

/**
 * The database the lock scenarios start from (#1004): created with "New..." with a master password
 * and a key file, one folder with one entry, saved, and read back, so that what the lock scenarios
 * find after a lock, an unlock or a close and reopen can be compared with what was there.
 */
final class CombinedDatabase
{

	/**
	 * What the build of the database left behind
	 *
	 * @param keyFile
	 *            the key file "Create key file..." wrote
	 * @param lockEntryWhenOpen
	 *            what the lock entry of the File menu says while the database is open
	 * @param tree
	 *            the lines the reader reported for the tree
	 */
	record Built(Path keyFile, String lockEntryWhenOpen, List<String> tree) {
	}

	private CombinedDatabase()
	{
	}

	/**
	 * Creates, fills, saves and reads the database
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param report
	 *            where the facts go
	 * @param scenario
	 *            the scenario that builds it, for its lines
	 * @param plan
	 *            the plan, which names the database, the master password and the entry's password
	 * @return what was built
	 */
	static Built build(final Robot robot, final SmokeReport report, final String scenario,
		final SmokePlan plan)
	{
		SignInSteps signInSteps = new SignInSteps(robot);
		Path keyFile = signInSteps.createWithKeyFileAndSignIn(signInSteps.await(), plan.database(),
			plan.masterPassword(), LockData.keyFileName(scenario));
		report.seen(scenario, "key file " + keyFile);
		VaultSteps vault = new VaultSteps(robot);
		vault.addFolder(LockData.FOLDER);
		vault.selectFolder(LockData.FOLDER);
		vault.addEntry(LockData.ENTRY, LockData.USER_NAME, plan.entryPassword(LockData.ENTRY),
			LockData.URL, LockData.NOTES);
		SaveSteps.save(robot, plan.database());
		report.seen(scenario, "saved " + plan.database().getFileName());
		List<String> tree = new VaultReader(robot, vault).readEverything();
		return new Built(keyFile, new LockSteps(robot).lockEntryText(), tree);
	}
}
