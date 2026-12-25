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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What the hardened child reports about itself, and which of it is required before a passphrase may
 * be sent (mystic-crypt-ui#1447, the maintainer's decision of 2026-12-25): the attach and core dump
 * protections are required, the memory lock is best effort, and outside Linux only the JVM switches
 * apply
 */
class HardeningTest
{

	/** Everything a Linux child can do, all of it done */
	private static final Hardening ALL_ON_LINUX = new Hardening(true, true, true, true, true, true,
		true, 0);

	/** A child on another platform with both JVM switches and no agent */
	private static final Hardening SWITCHES_ELSEWHERE = new Hardening(true, true, true, false,
		false, false, false, 0);

	@Test
	void theReportLineReadsBackAsTheSameHardening()
	{
		Hardening memoryNotLocked = new Hardening(true, true, true, true, true, true, false, 12);
		for (Hardening hardening : new Hardening[] { ALL_ON_LINUX, SWITCHES_ELSEWHERE,
				memoryNotLocked })
		{
			assertEquals(Optional.of(hardening), Hardening.parse(hardening.toReportLine()));
		}
	}

	@Test
	void theReportLineNamesEveryValue()
	{
		assertEquals(
			"hardening: attach-disabled=true no-agent=true crash-dump-disabled=true "
				+ "linux=true core-limit-zero=true not-dumpable=true memory-locked=false "
				+ "memory-lock-errno=12",
			new Hardening(true, true, true, true, true, true, false, 12).toReportLine());
	}

	@ParameterizedTest(name = "not a report: \"{0}\"")
	@ValueSource(strings = { "", "signed: notes.txt.asc by ABCD", "hardening:",
			"hardening: attach-disabled=true",
			"hardening: attach-disabled=true no-agent=true crash-dump-disabled=true linux=true "
				+ "core-limit-zero=true not-dumpable=true memory-locked=true memory-lock-errno=0 "
				+ "extra=true",
			"hardening: attach-disabled=yes no-agent=true crash-dump-disabled=true linux=true "
				+ "core-limit-zero=true not-dumpable=true memory-locked=true memory-lock-errno=0",
			"hardening: attach-disabled=true no-agent=true crash-dump-disabled=true linux=true "
				+ "core-limit-zero=true not-dumpable=true memory-locked=true memory-lock-errno=x",
			"hardening: attach-disabled=true attach-disabled=true no-agent=true "
				+ "crash-dump-disabled=true linux=true core-limit-zero=true not-dumpable=true "
				+ "memory-locked=true",
			" hardening: attach-disabled=true no-agent=true crash-dump-disabled=true linux=true "
				+ "core-limit-zero=true not-dumpable=true memory-locked=true memory-lock-errno=0" })
	void aLineThatIsNotExactlyAReportReadsAsNone(final String line)
	{
		assertEquals(Optional.empty(), Hardening.parse(line));
	}

	@Test
	void noLineReadsAsNone()
	{
		assertEquals(Optional.empty(), Hardening.parse(null));
	}

	/**
	 * A case of what the child measured and the requirement it misses
	 *
	 * @param name
	 *            what the case is
	 * @param hardening
	 *            what the child measured
	 * @param missingNames
	 *            a part of the reason for refusing
	 */
	record Missing(String name, Hardening hardening, String missingNames) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<Missing> missing()
	{
		return Stream.of(
			new Missing("the attach mechanism open",
				new Hardening(false, true, true, true, true, true, true, 0),
				"-XX:+DisableAttachMechanism"),
			new Missing("an agent loaded",
				new Hardening(true, false, true, true, true, true, true, 0), "agent"),
			new Missing("a core dump on a crash",
				new Hardening(true, true, false, true, true, true, true, 0),
				"-XX:-CreateCoredumpOnCrash"),
			new Missing("on Linux a core file size above zero",
				new Hardening(true, true, true, true, false, true, true, 0), "core file size"),
			new Missing("on Linux a dumpable process",
				new Hardening(true, true, true, true, true, false, true, 0), "dumpable"),
			new Missing("elsewhere the attach mechanism open",
				new Hardening(false, true, true, false, false, false, false, 0),
				"-XX:+DisableAttachMechanism"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("missing")
	void aMissingRequiredProtectionIsNamed(final Missing missing)
	{
		Optional<String> reason = missing.hardening().missingProtection();

		assertTrue(reason.orElse("").contains(missing.missingNames()),
			"the reason names " + missing.missingNames() + ": " + reason);
	}

	/**
	 * A case of what the child measured that holds every required protection
	 *
	 * @param name
	 *            what the case is
	 * @param hardening
	 *            what the child measured
	 */
	record Satisfied(String name, Hardening hardening) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<Satisfied> satisfied()
	{
		return Stream.of(new Satisfied("everything on Linux", ALL_ON_LINUX),
			new Satisfied("on Linux the memory lock may fail",
				new Hardening(true, true, true, true, true, true, false, 12)),
			new Satisfied("elsewhere the two switches and no agent are enough",
				SWITCHES_ELSEWHERE));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("satisfied")
	void nothingIsMissingWhenEveryRequiredProtectionHolds(final Satisfied satisfied)
	{
		assertEquals(Optional.empty(), satisfied.hardening().missingProtection());
	}

	@Test
	void aMemoryThatIsNotLockedIsAWarningWithItsErrorNumber()
	{
		Hardening notLocked = new Hardening(true, true, true, true, true, true, false, 12);

		assertEquals(1, notLocked.warnings().size());
		assertTrue(notLocked.warnings().get(0).contains("swapped out"),
			notLocked.warnings().toString());
		assertTrue(notLocked.warnings().get(0).contains("errno 12"),
			notLocked.warnings().toString());
	}

	@Test
	void anotherPlatformIsAWarningThatOnlyTheSwitchesApply()
	{
		assertEquals(1, SWITCHES_ELSEWHERE.warnings().size());
		assertTrue(SWITCHES_ELSEWHERE.warnings().get(0).contains("Linux only"),
			SWITCHES_ELSEWHERE.warnings().toString());
	}

	@Test
	void everythingOnLinuxWarnsOfNothing()
	{
		assertEquals(0, ALL_ON_LINUX.warnings().size(), ALL_ON_LINUX.warnings().toString());
	}
}
