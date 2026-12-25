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

import java.util.List;
import java.util.Optional;

/**
 * What a process that is about to hold a passphrase measured about its own protection, and which of
 * it is required (mystic-crypt-ui#1447, the maintainer's decision of 2026-12-25)
 *
 * @param attachMechanismDisabled
 *            the JVM runs with {@code -XX:+DisableAttachMechanism}
 * @param noAgentLoaded
 *            none of the JVM's input arguments loads an agent
 * @param crashDumpDisabled
 *            the JVM runs with {@code -XX:-CreateCoredumpOnCrash}
 * @param linux
 *            the process runs on Linux, where the three protections below apply
 * @param coreLimitZero
 *            the soft and the hard core file size limit are zero
 * @param notDumpable
 *            the process is not dumpable
 * @param memoryLocked
 *            the memory of the process is locked, so it cannot be swapped out
 * @param memoryLockErrno
 *            the error number of the failed memory lock, 0 when it did not fail or was not tried
 */
public record Hardening(boolean attachMechanismDisabled, boolean noAgentLoaded,
	boolean crashDumpDisabled, boolean linux, boolean coreLimitZero, boolean notDumpable,
	boolean memoryLocked, int memoryLockErrno) {

	/**
	 * Reads a report line back
	 *
	 * @param line
	 *            the line, may be null
	 * @return the hardening it reports, empty when the line is not exactly a report
	 */
	public static Optional<Hardening> parse(final String line)
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}

	/**
	 * The line the process writes about itself
	 *
	 * @return the report line
	 */
	public String toReportLine()
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}

	/**
	 * The first required protection that is missing
	 *
	 * @return the reason to refuse, empty when every required protection holds
	 */
	public Optional<String> missingProtection()
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}

	/**
	 * What is not protected without being required
	 *
	 * @return the warnings
	 */
	public List<String> warnings()
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}
}
