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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Which of the JVM's input arguments load an agent into it: an agent runs inside the process before
 * the passphrase is read, so it is refused like an attach (mystic-crypt-ui#1447)
 */
class ProcessHardeningTest
{

	/**
	 * A JVM's input arguments and the agent options among them
	 *
	 * @param name
	 *            what the case is
	 * @param inputArguments
	 *            the arguments
	 * @param agentOptions
	 *            the ones that load an agent
	 */
	record Arguments(String name, List<String> inputArguments, List<String> agentOptions) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<Arguments> arguments()
	{
		return Stream.of(new Arguments("none at all", List.of(), List.of()),
			new Arguments("the child's own switches",
				List.of("-XX:+DisableAttachMechanism", "-XX:-CreateCoredumpOnCrash", "-Xmx256m",
					"--enable-native-access=ALL-UNNAMED"),
				List.of()),
			new Arguments("a Java agent", List.of("-Xmx256m", "-javaagent:/tmp/agent.jar"),
				List.of("-javaagent:/tmp/agent.jar")),
			new Arguments("a native agent by name and by path",
				List.of("-agentlib:jdwp=transport=dt_socket", "-agentpath:/tmp/libagent.so"),
				List.of("-agentlib:jdwp=transport=dt_socket", "-agentpath:/tmp/libagent.so")),
			new Arguments("the old debugger switch", List.of("-Xrunjdwp:transport=dt_socket"),
				List.of("-Xrunjdwp:transport=dt_socket")),
			new Arguments("an agent named only inside a property value",
				List.of("-Dnote=-javaagent:/tmp/agent.jar"), List.of()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("arguments")
	void theAgentOptionsAreExactlyTheOnesThatLoadAnAgent(final Arguments arguments)
	{
		assertEquals(arguments.agentOptions(),
			ProcessHardening.agentOptions(arguments.inputArguments()));
	}
}
