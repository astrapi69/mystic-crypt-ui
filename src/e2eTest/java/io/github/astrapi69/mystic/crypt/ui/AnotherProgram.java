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
package io.github.astrapi69.mystic.crypt.ui;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * A program next to the application that pastes: a JVM of its own on the same display, which asks
 * the X server for the clipboard as any other program does. The application's own JVM answers a
 * reader of the same JVM from memory, without the X server
 */
final class AnotherProgram
{

	/** What stands before the pasted text, so that an empty text differs from no answer */
	private static final String PASTED = "pasted:";

	private AnotherProgram()
	{
	}

	/**
	 * Pastes in the other program
	 *
	 * @param directory
	 *            where the program's output is written
	 * @return the text the other program gets, empty when it gets nothing
	 */
	static String pastes(final Path directory) throws Exception
	{
		Path standardOutput = Files.createTempFile(directory, "another-program", ".out");
		Path standardError = Files.createTempFile(directory, "another-program", ".err");
		Process process = new ProcessBuilder(
			Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp",
			System.getProperty("java.class.path"), AnotherProgram.class.getName())
				.redirectOutput(standardOutput.toFile()).redirectError(standardError.toFile())
				.start();
		if (!process.waitFor(60, TimeUnit.SECONDS))
		{
			process.destroyForcibly();
			throw new IllegalStateException(
				"the other program did not finish: " + Files.readString(standardError));
		}
		String answer = Files.readString(standardOutput);
		if (process.exitValue() != 0 || !answer.startsWith(PASTED))
		{
			throw new IllegalStateException("the other program ended with " + process.exitValue()
				+ ": " + Files.readString(standardError));
		}
		return answer.substring(PASTED.length());
	}

	/** The other program: writes the text on the clipboard to standard output */
	public static void main(final String[] arguments) throws Exception
	{
		Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
		String text = clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)
			? (String)clipboard.getData(DataFlavor.stringFlavor)
			: "";
		new PrintStream(System.out, true, StandardCharsets.UTF_8).print(PASTED + text);
		System.exit(0);
	}
}
