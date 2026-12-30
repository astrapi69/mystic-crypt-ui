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
package io.github.astrapi69.mystic.crypt.ui.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import io.github.astrapi69.mystic.crypt.ForkedJvm;
import io.github.astrapi69.mystic.crypt.StartMysticCryptApplication;
import io.github.astrapi69.mystic.crypt.plugin.ShippedPlugins;

/**
 * Runs the application's command line the way a user does: the application's main class with
 * {@code --cli} in a JVM of its own
 */
final class CommandLineProcess
{

	/** The launcher variables that make every JVM announce itself on standard error */
	private static final List<String> JVM_ANNOUNCING_VARIABLES = List.of("JAVA_TOOL_OPTIONS",
		"_JAVA_OPTIONS", "JDK_JAVA_OPTIONS");

	private CommandLineProcess()
	{
	}

	/** What a run ended with and wrote */
	record Run(int exitCode, String out, String err) {
	}

	/**
	 * Starts the application with {@code --cli} in a JVM of its own, as {@code java -jar} does: the
	 * application's main class on this test's class path, its own home, the input on standard input
	 *
	 * @param home
	 *            the user's home of the run, where the plugins are looked for
	 * @param directory
	 *            the directory the run starts in
	 * @param verbose
	 *            whether the verbose switch is on
	 * @param standardInput
	 *            what the run reads from standard input
	 * @param arguments
	 *            the command and its arguments, without {@code --cli}
	 * @return the exit code and both streams
	 */
	static Run run(final Path home, final Path directory, final boolean verbose,
		final String standardInput, final List<String> arguments) throws Exception
	{
		return run(home, Optional.empty(), directory, verbose, standardInput, arguments);
	}

	/**
	 * As {@link #run(Path, Path, boolean, String, List)}, with the plugins an installation ships
	 *
	 * @param home
	 *            the user's home of the run
	 * @param shippedPlugins
	 *            the folder of the shipped plugin zips, empty for an installation without them
	 * @param directory
	 *            the directory the run starts in
	 * @param verbose
	 *            whether the verbose switch is on
	 * @param standardInput
	 *            what the run reads from standard input
	 * @param arguments
	 *            the command and its arguments, without {@code --cli}
	 * @return the exit code and both streams
	 */
	static Run run(final Path home, final Optional<Path> shippedPlugins, final Path directory,
		final boolean verbose, final String standardInput, final List<String> arguments)
		throws Exception
	{
		List<String> processArguments = new ArrayList<>();
		processArguments.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
		processArguments.add("-Duser.home=" + home);
		processArguments.addAll(ForkedJvm.localeOptions());
		shippedPlugins.ifPresent(folder -> processArguments
			.add("-D" + ShippedPlugins.DIRECTORY_PROPERTY + "=" + folder));
		if (verbose)
		{
			processArguments.add("-D" + MysticCryptUiCli.VERBOSE_PROPERTY + "=true");
		}
		processArguments.add("-cp");
		processArguments.add(System.getProperty("java.class.path"));
		processArguments.add(StartMysticCryptApplication.class.getName());
		processArguments.add(MysticCryptUiCli.CLI_ARGUMENT);
		processArguments.addAll(arguments);
		ProcessBuilder builder = new ProcessBuilder(processArguments).directory(directory.toFile());
		Map<String, String> environment = builder.environment();
		JVM_ANNOUNCING_VARIABLES.forEach(environment::remove);
		Process process = builder.start();
		process.getOutputStream().write(standardInput.getBytes(StandardCharsets.UTF_8));
		process.getOutputStream().close();
		ByteArrayOutputStream standardOutput = new ByteArrayOutputStream();
		Thread outReader = Thread.ofVirtual()
			.start(() -> copy(process.getInputStream(), standardOutput));
		String standardError = new String(process.getErrorStream().readAllBytes(),
			StandardCharsets.UTF_8);
		if (!process.waitFor(90, TimeUnit.SECONDS))
		{
			process.destroyForcibly();
			throw new IllegalStateException(arguments + " did not finish: " + standardError);
		}
		outReader.join();
		return new Run(process.exitValue(), standardOutput.toString(StandardCharsets.UTF_8),
			standardError);
	}

	private static void copy(final InputStream from, final ByteArrayOutputStream to)
	{
		try
		{
			from.transferTo(to);
		}
		catch (IOException exception)
		{
			throw new IllegalStateException("standard output could not be read", exception);
		}
	}
}
