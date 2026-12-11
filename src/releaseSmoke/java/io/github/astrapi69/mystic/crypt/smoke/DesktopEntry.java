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
package io.github.astrapi69.mystic.crypt.smoke;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The start line of an installed desktop entry, as the desktop runs it: the value of its
 * {@code Exec} key split into arguments by the quoting rules of the Desktop Entry Specification,
 * "The Exec key". An argument with a space is written in double quotes, and inside them a backslash
 * escapes the next character. The installer writes {@code Exec="<installation>/start.sh"}
 * ({@code src/main/resources/doc/mystic-crypt-ui.desktop}), one quoted argument. Field codes such
 * as {@code %f} would be replaced by the desktop and are refused here: the entry has none, and one
 * would mean it changed.
 */
final class DesktopEntry
{

	private static final String EXEC = "Exec=";

	private DesktopEntry()
	{
	}

	/**
	 * Reads the start line of a desktop entry
	 *
	 * @param entry
	 *            the installed desktop entry
	 * @return the program and its arguments, unquoted
	 * @throws IOException
	 *             if the entry cannot be read
	 */
	static List<String> startLine(final Path entry) throws IOException
	{
		return Files.readAllLines(entry, StandardCharsets.UTF_8).stream()
			.filter(line -> line.startsWith(EXEC)).findFirst()
			.map(line -> arguments(line.substring(EXEC.length())))
			.orElseThrow(() -> new IllegalStateException(entry + " has no " + EXEC + " line"));
	}

	/**
	 * Splits the value of an {@code Exec} key into its arguments
	 *
	 * @param value
	 *            the value after {@code Exec=}
	 * @return the arguments, unquoted
	 */
	static List<String> arguments(final String value)
	{
		List<String> arguments = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean quoted = false;
		boolean inArgument = false;
		for (int index = 0; index < value.length(); index++)
		{
			char character = value.charAt(index);
			if (quoted && character == '\\' && index + 1 < value.length())
			{
				current.append(value.charAt(++index));
			}
			else if (character == '"')
			{
				quoted = !quoted;
				inArgument = true;
			}
			else if (character == ' ' && !quoted)
			{
				addIfAny(arguments, current, inArgument);
				inArgument = false;
			}
			else
			{
				current.append(character);
				inArgument = true;
			}
		}
		if (quoted)
		{
			throw new IllegalArgumentException("an Exec value with an unclosed quote: " + value);
		}
		addIfAny(arguments, current, inArgument);
		return arguments;
	}

	private static void addIfAny(final List<String> arguments, final StringBuilder current,
		final boolean inArgument)
	{
		if (!inArgument)
		{
			return;
		}
		String argument = current.toString();
		if (argument.startsWith("%"))
		{
			throw new IllegalArgumentException(
				"a field code the desktop would replace: " + argument);
		}
		arguments.add(argument);
		current.setLength(0);
	}
}
