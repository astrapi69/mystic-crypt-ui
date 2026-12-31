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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.FutureTask;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * An application that ends while its hardened child works (mystic-crypt-ui#1447): it starts a child
 * that takes long, waits until that child has the passphrase, and exits
 */
final class ApplicationThatEnds
{

	/** The file the child writes once it has the passphrase: its process id and its directory */
	static final String WORKING = "working.txt";

	private ApplicationThatEnds()
	{
	}

	/**
	 * Starts the child and exits in the middle of its task
	 *
	 * @param arguments
	 *            the directory {@link #WORKING} is written to
	 * @throws InterruptedException
	 *             if waiting was interrupted
	 */
	public static void main(final String[] arguments) throws InterruptedException
	{
		Path directory = Path.of(arguments[0]);
		ChildTask task = new ChildTask(List.of("sign-openpgp"), Duration.ofMinutes(2));
		Thread.ofPlatform().daemon().start(
			new FutureTask<>(() -> HardenedChild.run(task, List.of(TestPasswords.throwawayChars()),
				(given, workDirectory) -> startOf(LongWork.class, directory.toString(),
					workDirectory.toString()).start())));
		while (!Files.exists(directory.resolve(WORKING)))
		{
			Thread.sleep(Duration.ofMillis(50));
		}
		System.exit(0);
	}

	/**
	 * A JVM that runs a main class of the tests
	 *
	 * @param mainClass
	 *            the class
	 * @param arguments
	 *            its arguments
	 * @return the process builder, not started
	 */
	static ProcessBuilder startOf(final Class<?> mainClass, final String... arguments)
	{
		ProcessBuilder builder = new ProcessBuilder(
			Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp",
			System.getProperty("java.class.path"), mainClass.getName());
		builder.command().addAll(List.of(arguments));
		return HardenedChildCommand.withChildEnvironment(builder);
	}

	/** The child: it reports every protection, takes the passphrase and then works for long */
	static final class LongWork
	{

		private LongWork()
		{
		}

		/**
		 * Reports, reads the line with the passphrase, says so and sleeps
		 *
		 * @param arguments
		 *            the directory {@link ApplicationThatEnds#WORKING} is written to, and the work
		 *            directory of the child
		 * @throws IOException
		 *             if the file could not be written
		 * @throws InterruptedException
		 *             if sleeping was interrupted
		 */
		public static void main(final String[] arguments) throws IOException, InterruptedException
		{
			System.out.println(ScriptedChild.PROTECTED);
			new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)).readLine();
			Path working = Path.of(arguments[0], WORKING);
			Path partial = Files.writeString(Path.of(arguments[0], "working.partial"),
				ProcessHandle.current().pid() + "\n" + arguments[1], StandardCharsets.UTF_8);
			Files.move(partial, working, StandardCopyOption.ATOMIC_MOVE);
			Thread.sleep(Duration.ofMinutes(5));
		}
	}
}
