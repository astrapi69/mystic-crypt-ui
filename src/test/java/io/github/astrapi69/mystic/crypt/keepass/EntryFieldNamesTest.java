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
package io.github.astrapi69.mystic.crypt.keepass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Which names a custom property may carry (astrapi69/mystic-crypt-ui#865). The comparison is exact,
 * as the library's is: {@code EntryClasses.getStringProperty} compares with {@code String.equals}
 */
class EntryFieldNamesTest
{

	private static final List<String> IN_USE = List.of("pin", "recovery code");

	static Stream<Arguments> names()
	{
		return Stream.of(Arguments.of("empty", "", Optional.of(EntryFieldNames.Problem.EMPTY)),
			Arguments.of("blank", "  ", Optional.of(EntryFieldNames.Problem.EMPTY)),
			Arguments.of("null", null, Optional.of(EntryFieldNames.Problem.EMPTY)),
			Arguments.of("Title", "Title", Optional.of(EntryFieldNames.Problem.STANDARD)),
			Arguments.of("UserName", "UserName", Optional.of(EntryFieldNames.Problem.STANDARD)),
			Arguments.of("Password", "Password", Optional.of(EntryFieldNames.Problem.STANDARD)),
			Arguments.of("URL", "URL", Optional.of(EntryFieldNames.Problem.STANDARD)),
			Arguments.of("Notes", "Notes", Optional.of(EntryFieldNames.Problem.STANDARD)),
			Arguments.of("a taken name", "pin", Optional.of(EntryFieldNames.Problem.DUPLICATE)),
			Arguments.of("a taken name with a space", "recovery code",
				Optional.of(EntryFieldNames.Problem.DUPLICATE)),
			Arguments.of("a standard name in lower case", "password", Optional.empty()),
			Arguments.of("a taken name in upper case", "PIN", Optional.empty()),
			Arguments.of("a fine name", "totp seed", Optional.empty()),
			Arguments.of("a name with a space and umlauts", "Gründe ", Optional.empty()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("names")
	@DisplayName("problemOf tells what is wrong with a name, and nothing for a fine one")
	void problemOf_tellsWhatIsWrong(final String caseName, final String name,
		final Optional<EntryFieldNames.Problem> expected)
	{
		assertEquals(expected, EntryFieldNames.problemOf(name, IN_USE));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("names")
	@DisplayName("every problem has a message that holds the name")
	void everyProblem_hasAMessageWithTheName(final String caseName, final String name,
		final Optional<EntryFieldNames.Problem> expected)
	{
		expected.ifPresent(problem -> {
			String message = problem.messageFor(name);
			if (problem != EntryFieldNames.Problem.EMPTY)
			{
				assertTrue(message.contains("\"" + name + "\""), message);
			}
			assertFalse(message.isBlank());
		});
	}
}
