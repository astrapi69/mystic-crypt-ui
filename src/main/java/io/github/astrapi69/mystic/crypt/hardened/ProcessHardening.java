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

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Locale;

import com.sun.management.HotSpotDiagnosticMXBean;

/**
 * Hardens the running process before it holds a passphrase, and measures what it achieved
 * (mystic-crypt-ui#1447): the two JVM switches and the absence of an agent are read from the JVM,
 * and on Linux the process sets its core file size to zero and makes itself not dumpable, both read
 * back from the kernel, and tries to lock its memory
 */
public final class ProcessHardening
{

	/** The beginnings of the JVM options that load an agent */
	private static final List<String> AGENT_OPTIONS = List.of("-javaagent:", "-agentlib:",
		"-agentpath:", "-Xrun");

	private ProcessHardening()
	{
	}

	/**
	 * Applies every protection this process can apply to itself and measures all of them
	 *
	 * @return what was measured
	 */
	public static Hardening applyToThisProcess()
	{
		boolean attachMechanismDisabled = vmOptionIs("DisableAttachMechanism", "true");
		boolean noAgentLoaded = agentOptions(
			ManagementFactory.getRuntimeMXBean().getInputArguments()).isEmpty();
		boolean crashDumpDisabled = vmOptionIs("CreateCoredumpOnCrash", "false");
		if (!isLinux())
		{
			return new Hardening(attachMechanismDisabled, noAgentLoaded, crashDumpDisabled, false,
				false, false, false, 0);
		}
		LinuxProcessCalls calls = new LinuxProcessCalls();
		boolean coreLimitZero = calls.setCoreFileSizeToZero();
		boolean notDumpable = calls.makeNotDumpable();
		int memoryLockErrno = calls.lockAllMemory();
		return new Hardening(attachMechanismDisabled, noAgentLoaded, crashDumpDisabled, true,
			coreLimitZero, notDumpable, memoryLockErrno == 0, memoryLockErrno);
	}

	/**
	 * The arguments among the given ones that load an agent into the JVM
	 *
	 * @param inputArguments
	 *            the JVM's input arguments
	 * @return the agent options, in their order
	 */
	static List<String> agentOptions(final List<String> inputArguments)
	{
		return inputArguments.stream()
			.filter(argument -> AGENT_OPTIONS.stream().anyMatch(argument::startsWith)).toList();
	}

	/**
	 * Whether a HotSpot option has the given value; a JVM without the diagnostic bean reads as not
	 * having it, so a protection that cannot be read counts as missing
	 */
	private static boolean vmOptionIs(final String name, final String value)
	{
		HotSpotDiagnosticMXBean diagnostics = ManagementFactory
			.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
		return diagnostics != null && value.equals(diagnostics.getVMOption(name).getValue());
	}

	private static boolean isLinux()
	{
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("linux");
	}
}
