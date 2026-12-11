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

import java.lang.instrument.Instrumentation;
import java.nio.file.Path;

/**
 * The java agent of the release smoke (#1004). The test gives it to the installed application
 * through {@code JAVA_TOOL_OPTIONS}, so the start line of the desktop entry runs as installed, and
 * the agent runs the scenarios in a thread of its own inside the application's JVM.
 * <p>
 * {@code JAVA_TOOL_OPTIONS} reaches every JVM the launcher starts, and {@code find-java.sh} starts
 * one with {@code -version} for each Java it considers before the real start. The agent does
 * nothing there: it runs only in the JVM whose command is the installed application jar.
 */
public final class SmokeAgent
{

	/**
	 * The jar the installed launcher starts, the last part of the command of the application's JVM
	 */
	static final String APPLICATION_JAR = "mystic-crypt-ui.jar";

	private SmokeAgent()
	{
	}

	/**
	 * Starts the scenarios when this is the application's JVM
	 *
	 * @param resultsFile
	 *            the file the scenarios write their lines to, which the test reads
	 * @param instrumentation
	 *            not used: the agent instruments nothing
	 */
	public static void premain(final String resultsFile, final Instrumentation instrumentation)
	{
		if (!isTheApplicationJvm(System.getProperty("sun.java.command", "")))
		{
			return;
		}
		SmokeScenarios smoke = new SmokeScenarios(new SmokeReport(Path.of(resultsFile)),
			SmokePlan.fromSystemProperty());
		Thread scenarios = new Thread(smoke, "release-smoke");
		scenarios.setDaemon(true);
		scenarios.start();
	}

	/**
	 * Whether a JVM's command starts the installed application
	 *
	 * @param command
	 *            the JVM's {@code sun.java.command}: the main class or jar and its arguments, empty
	 *            for {@code java -version}
	 * @return true when the command names the application jar
	 */
	static boolean isTheApplicationJvm(final String command)
	{
		return command.contains(APPLICATION_JAR);
	}
}
