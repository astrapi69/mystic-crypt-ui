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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import com.sun.tools.attach.AttachNotSupportedException;
import com.sun.tools.attach.VirtualMachine;

/**
 * The hardened child measured from outside on Linux, while it waits for the passphrase on its
 * standard input: what {@code /proc} says about its core file size, its locked memory, whether it
 * can be dumped and what its arguments are, and whether another JVM can attach to it
 * (mystic-crypt-ui#1447). The measured values are printed, so the run's test report holds them
 */
@EnabledOnOs(OS.LINUX)
class HardenedChildOnLinuxTest
{

	@TempDir
	Path directory;

	private ProcessBuilder builder;

	private Process child;

	private Hardening reported;

	@BeforeEach
	void startAChildThatWaitsForItsPassphrase() throws IOException
	{
		ChildTask task = new ChildTask(
			List.of("sign-openpgp", "--in", directory.resolve("notes.txt").toString(),
				"--secret-key", directory.resolve("key-secret.asc").toString(), "--key",
				"0123456789ABCDEF0123456789ABCDEF01234567", "--signature",
				directory.resolve("notes.txt.asc").toString(), "--passphrase-stdin"),
			Duration.ofMinutes(2));
		builder = HardenedChildCommand.forTask(task, directory);
		child = builder.start();
		String report = new BufferedReader(
			new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8)).readLine();
		reported = Hardening.parse(report).orElseThrow(() -> new AssertionError(
			"the first line of the child is its hardening report: " + report));
		System.out.println("reported by the child: " + report);
	}

	@AfterEach
	void endTheChildWithoutAPassphrase() throws IOException, InterruptedException
	{
		child.getOutputStream().close();
		if (!child.waitFor(1, TimeUnit.MINUTES))
		{
			child.destroyForcibly();
		}
	}

	private Path proc(final String entry)
	{
		return Path.of("/proc", Long.toString(child.pid()), entry);
	}

	@Test
	void itsCoreFileSizeIsZeroSoftAndHard() throws IOException
	{
		String coreLine = Files.readAllLines(proc("limits")).stream()
			.filter(line -> line.startsWith("Max core file size")).findFirst().orElseThrow();
		System.out.println("measured on the waiting child: " + coreLine);

		assertTrue(child.isAlive(), "the child waits for its passphrase");
		assertEquals(List.of("Max", "core", "file", "size", "0", "0", "bytes"),
			Arrays.asList(coreLine.trim().split("\\s+")), coreLine);
	}

	@Test
	void itsLockedMemoryIsWhatItReported() throws IOException
	{
		String lockedLine = Files.readAllLines(proc("status")).stream()
			.filter(line -> line.startsWith("VmLck:")).findFirst().orElseThrow();
		long lockedKilobytes = Long.parseLong(lockedLine.replaceAll("[^0-9]", ""));
		System.out.println("measured on the waiting child: " + lockedLine.replaceAll("\\s+", " ")
			+ "; memory locked as reported: " + reported.memoryLocked() + ", errno "
			+ reported.memoryLockErrno());

		assertTrue(reported.linux(), reported.toReportLine());
		assertEquals(reported.memoryLocked(), lockedKilobytes > 0, lockedLine);
	}

	/**
	 * The kernel hands the files of a process that is not dumpable to root, while the directory
	 * {@code /proc/<pid>} itself keeps its owner, so a file is what is measured
	 */
	@Test
	void itCannotBeDumpedSoItsProcFilesBelongToRoot() throws IOException
	{
		String testUser = Files.getOwner(Path.of("/proc/self/status")).getName();
		assumeFalse("root".equals(testUser),
			"as root every /proc file belongs to root, so the owner says nothing about the "
				+ "dumpable flag");
		String owner = Files.getOwner(proc("status")).getName();
		System.out.println("measured on the waiting child: /proc/<pid>/status owned by " + owner
			+ ", the test runs as " + testUser);

		assertEquals("root", owner);
	}

	@Test
	void itsArgumentsAreExactlyTheBuiltCommand() throws IOException
	{
		String[] arguments = new String(Files.readAllBytes(proc("cmdline")), StandardCharsets.UTF_8)
			.split("\0");

		assertEquals(builder.command(), List.of(arguments));
		assertTrue(builder.command().contains("--passphrase-stdin"), builder.command().toString());
	}

	@Test
	void anotherJvmCannotAttachToIt()
	{
		Exception refused = assertThrows(Exception.class,
			() -> VirtualMachine.attach(Long.toString(child.pid())).detach());
		System.out.println("measured on the waiting child: attach refused with " + refused);

		assertTrue(refused instanceof AttachNotSupportedException || refused instanceof IOException,
			refused.toString());
	}
}
