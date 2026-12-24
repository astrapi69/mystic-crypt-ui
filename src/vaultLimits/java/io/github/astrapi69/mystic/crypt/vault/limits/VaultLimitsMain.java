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
package io.github.astrapi69.mystic.crypt.vault.limits;

import java.io.Console;

/**
 * The entry point of {@code make measure-vault-limits} (#1394): a thin shell around
 * {@link VaultLimitsCommand}. It is started with {@code java} directly, since a Gradle
 * {@code JavaExec} has no console. The password is read with {@link Console#readPassword}; when the
 * input or the output is not a terminal there is no console in the sense of this tool, and it
 * refuses instead of falling back to an argument, an environment variable or an input that echoes.
 */
public final class VaultLimitsMain
{

	/** The text asked for is handed over as an argument, never as the format. */
	private static final String ASK_FORMAT = "%s";

	private VaultLimitsMain()
	{
	}

	/**
	 * Starts the measurement and ends the JVM with its exit code.
	 *
	 * @param arguments
	 *            the vault file and, optionally, the key file
	 */
	public static void main(final String[] arguments)
	{
		System.exit(VaultLimitsCommand.execute(arguments, promptOf(System.console()), System.out,
			System.err));
	}

	/**
	 * The prompt on the console, or none when there is no console or its input or output is not a
	 * terminal: a piped input would be read as the password, and that is the fallback this tool
	 * refuses.
	 *
	 * @param console
	 *            {@link System#console()}, null when the JVM has none
	 * @return the prompt, or null when the password cannot be asked for
	 */
	static PasswordPrompt promptOf(final Console console)
	{
		if (console == null || !console.isTerminal())
		{
			return null;
		}
		return text -> console.readPassword(ASK_FORMAT, text);
	}
}
