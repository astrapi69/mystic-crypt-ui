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
package io.github.astrapi69.mystic.crypt.hardened;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.ui.cli.HardenedCli;

/**
 * The child refuses on its own, before it reads a passphrase, when a required protection is missing
 * (mystic-crypt-ui#1447): it is started here without {@code -XX:+DisableAttachMechanism} and
 * nothing is ever written to its standard input
 */
class UnprotectedChildTest
{

	@TempDir
	Path directory;

	@Test
	void withoutTheAttachSwitchTheChildEndsWithoutWaitingForAPassphrase()
		throws IOException, InterruptedException
	{
		ChildTask task = new ChildTask(
			List.of("sign-openpgp", "--in", directory.resolve("notes.txt").toString(),
				"--secret-key", directory.resolve("key-secret.asc").toString(), "--key",
				"0123456789ABCDEF0123456789ABCDEF01234567", "--signature",
				directory.resolve("notes.txt.asc").toString(), "--passphrase-stdin"),
			Duration.ofMinutes(2));
		ProcessBuilder hardened = HardenedChildCommand.forTask(task, directory);
		List<String> withoutTheSwitch = new ArrayList<>(hardened.command());
		assertTrue(withoutTheSwitch.remove("-XX:+DisableAttachMechanism"), "the switch was there");
		Process child = hardened.command(withoutTheSwitch).start();
		try
		{
			assertTrue(child.waitFor(2, TimeUnit.MINUTES),
				"the child ended on its own, with its standard input still open and empty");
			String report = new BufferedReader(
				new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8)).readLine();
			String errors = Files.readString(directory.resolve(HardenedChildCommand.ERROR_OUTPUT));

			assertEquals(HardenedCli.NOT_HARDENED_EXIT_CODE, child.exitValue(), errors);
			assertFalse(Hardening.parse(report).orElseThrow().attachMechanismDisabled(), report);
			assertTrue(errors.contains("-XX:+DisableAttachMechanism"), errors);
		}
		finally
		{
			child.destroyForcibly();
		}
	}
}
