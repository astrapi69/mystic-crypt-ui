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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * What a process that is about to hold a passphrase measured about its own protection, and which of
 * it is required (mystic-crypt-ui#1447, the maintainer's decision of 2026-12-25): without the
 * attach and core dump protections no passphrase is sent, the memory lock is best effort, and
 * outside Linux only the JVM switches apply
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

	/** The first word of the report line */
	private static final String PREFIX = "hardening:";

	/** The names of the values in the report line, in the order of the components */
	private static final List<String> KEYS = List.of("attach-disabled", "no-agent",
		"crash-dump-disabled", "linux", "core-limit-zero", "not-dumpable", "memory-locked",
		"memory-lock-errno");

	/** A report line and nothing else: every key once, in order, each with a value of its kind */
	private static final Pattern REPORT = Pattern.compile(Pattern.quote(PREFIX)
		+ KEYS.subList(0, KEYS.size() - 1).stream().map(key -> " " + key + "=(true|false)")
			.collect(Collectors.joining())
		+ " " + KEYS.getLast() + "=(0|[1-9][0-9]{0,8})");

	/**
	 * Reads a report line back
	 *
	 * @param line
	 *            the line, may be null
	 * @return the hardening it reports, empty when the line is not exactly a report
	 */
	public static Optional<Hardening> parse(final String line)
	{
		if (line == null)
		{
			return Optional.empty();
		}
		Matcher report = REPORT.matcher(line);
		if (!report.matches())
		{
			return Optional.empty();
		}
		return Optional.of(new Hardening(Boolean.parseBoolean(report.group(1)),
			Boolean.parseBoolean(report.group(2)), Boolean.parseBoolean(report.group(3)),
			Boolean.parseBoolean(report.group(4)), Boolean.parseBoolean(report.group(5)),
			Boolean.parseBoolean(report.group(6)), Boolean.parseBoolean(report.group(7)),
			Integer.parseInt(report.group(8))));
	}

	/**
	 * The line the process writes about itself, which {@link #parse(String)} reads back
	 *
	 * @return the report line
	 */
	public String toReportLine()
	{
		List<Object> values = List.of(attachMechanismDisabled, noAgentLoaded, crashDumpDisabled,
			linux, coreLimitZero, notDumpable, memoryLocked, memoryLockErrno);
		return PREFIX + IntStream.range(0, KEYS.size())
			.mapToObj(index -> " " + KEYS.get(index) + "=" + values.get(index))
			.collect(Collectors.joining());
	}

	/**
	 * The first required protection that is missing: the two JVM switches and no agent everywhere,
	 * on Linux also a core file size of zero and a process that is not dumpable
	 *
	 * @return the reason to refuse, empty when every required protection holds
	 */
	public Optional<String> missingProtection()
	{
		if (!attachMechanismDisabled)
		{
			return Optional.of("the JVM runs without -XX:+DisableAttachMechanism, so another "
				+ "process of the same user could attach to it and read its memory");
		}
		if (!noAgentLoaded)
		{
			return Optional
				.of("an agent is loaded into the JVM, and it could read the " + "passphrase");
		}
		if (!crashDumpDisabled)
		{
			return Optional.of("the JVM runs without -XX:-CreateCoredumpOnCrash, so a crash "
				+ "could write its memory into a core file");
		}
		if (linux && !coreLimitZero)
		{
			return Optional.of("the core file size limit could not be set to zero, so a crash "
				+ "could write the memory into a core file");
		}
		if (linux && !notDumpable)
		{
			return Optional.of("the process could not be made not dumpable, so another process "
				+ "of the same user could read its memory");
		}
		return Optional.empty();
	}

	/**
	 * What is not protected without being required: a memory that may be swapped out, or a platform
	 * where only the JVM switches apply
	 *
	 * @return the warnings, empty when there is nothing to warn of
	 */
	public List<String> warnings()
	{
		if (!linux)
		{
			return List.of("the core file limit, the dumpable flag and the memory lock apply on "
				+ "Linux only; here only the JVM switches protect the passphrase");
		}
		if (!memoryLocked)
		{
			return List.of("the memory could not be locked (errno " + memoryLockErrno
				+ "), so the passphrase may be swapped out to disk");
		}
		return List.of();
	}
}
