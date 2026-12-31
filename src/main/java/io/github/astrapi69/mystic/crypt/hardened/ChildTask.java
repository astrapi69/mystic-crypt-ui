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

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * What the hardened child is asked to do (mystic-crypt-ui#1447): one command of the mystic-crypt
 * library that reads its passphrase from standard input. The passphrase is no part of it, since the
 * arguments of a process can be read by every other one of the same user
 *
 * @param command
 *            the command with its arguments, among them the option that lets it read the passphrase
 *            from standard input
 * @param limit
 *            how long the child may take once it has the passphrase
 */
public record ChildTask(List<String> command, Duration limit) {

	/**
	 * Checks that both parts are given and keeps a copy of the command
	 *
	 * @param command
	 *            the command with its arguments
	 * @param limit
	 *            how long the child may take
	 */
	public ChildTask {
		command = List.copyOf(command);
		Objects.requireNonNull(limit, "limit");
	}

	/**
	 * The name of the command for a message, which is what stands before its first option
	 *
	 * @return the name, for example {@code release-key add-subkey}
	 */
	String name()
	{
		return command.stream().takeWhile(word -> !word.startsWith("-"))
			.collect(Collectors.joining(" "));
	}
}
