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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The release smoke agent runs its scenarios only in the installed application's JVM (#1004):
 * {@code JAVA_TOOL_OPTIONS} also reaches the {@code java -version} that {@code find-java.sh} starts
 * for each Java it considers, and the agent must stay out of that one
 */
class SmokeAgentTest
{

	static Stream<Arguments> commandsAndWhetherTheyAreTheApplication()
	{
		return Stream.of(Arguments.of("java -version, which has no command", "", false),
			Arguments.of("the installed jar, as start.sh starts it",
				"/home/user/app/mystic-crypt-ui/mystic-crypt-ui.jar", true),
			Arguments.of("the installed jar under a path with a space",
				"/home/a user/app/mystic-crypt-ui/mystic-crypt-ui.jar", true),
			Arguments.of("another program's main class", "org.example.Main", false),
			Arguments.of("another jar", "/opt/tools/other.jar", false));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("commandsAndWhetherTheyAreTheApplication")
	void isTheApplicationJvm_answersByTheCommand(final String name, final String command,
		final boolean expected)
	{
		assertEquals(expected, SmokeAgent.isTheApplicationJvm(command));
	}
}
