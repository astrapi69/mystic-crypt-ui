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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The start line the release smoke reads from the installed desktop entry (#1004), split by the
 * quoting rules of the Desktop Entry Specification
 */
class DesktopEntryTest
{

	static Stream<Arguments> valuesAndTheirArguments()
	{
		return Stream.of(
			Arguments.of("the installed shape, one quoted path",
				"\"/home/user/app/mystic-crypt-ui/start.sh\"",
				List.of("/home/user/app/mystic-crypt-ui/start.sh")),
			Arguments.of("a quoted path with a space", "\"/home/a user/app/start.sh\"",
				List.of("/home/a user/app/start.sh")),
			Arguments.of("a program and its arguments without quotes", "java -jar app.jar",
				List.of("java", "-jar", "app.jar")),
			Arguments.of("spaces between arguments collapse", "java   -version",
				List.of("java", "-version")),
			Arguments.of("an escaped quote and backslash inside quotes", "\"a \\\"b\\\" c\\\\d\"",
				List.of("a \"b\" c\\d")),
			Arguments.of("an empty quoted argument stays an argument", "run \"\"",
				List.of("run", "")),
			Arguments.of("an empty value has no argument", "", List.of()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("valuesAndTheirArguments")
	void arguments_splitsByTheQuotingRules(final String name, final String value,
		final List<String> expected)
	{
		assertEquals(expected, DesktopEntry.arguments(value));
	}

	@ParameterizedTest(name = "refused: {0}")
	@ValueSource(strings = { "\"/home/user/start.sh", "start.sh %f", "start.sh %U" })
	void arguments_refuses_whenAQuoteIsOpenOrAFieldCodeIsThere(final String value)
	{
		assertThrows(IllegalArgumentException.class, () -> DesktopEntry.arguments(value));
	}

	@Test
	void startLine_readsTheExecKeyOfTheEntry(@TempDir final Path directory) throws IOException
	{
		Path entry = directory.resolve("mystic-crypt-ui.desktop");
		Files.writeString(entry,
			String.join("\n", "[Desktop Entry]", "Type=Application", "Name=Mystic Crypt",
				"Exec=\"/home/user/app/mystic-crypt-ui/start.sh\"",
				"Icon=/home/user/app/img/icon.png"),
			StandardCharsets.UTF_8);

		assertEquals(List.of("/home/user/app/mystic-crypt-ui/start.sh"),
			DesktopEntry.startLine(entry));
	}

	@Test
	void startLine_refuses_whenTheEntryHasNoExecKey(@TempDir final Path directory)
		throws IOException
	{
		Path entry = directory.resolve("mystic-crypt-ui.desktop");
		Files.writeString(entry, "[Desktop Entry]\nType=Application\n", StandardCharsets.UTF_8);

		assertThrows(IllegalStateException.class, () -> DesktopEntry.startLine(entry));
	}
}
