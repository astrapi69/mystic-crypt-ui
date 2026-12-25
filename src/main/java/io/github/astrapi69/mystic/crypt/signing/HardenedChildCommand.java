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
package io.github.astrapi69.mystic.crypt.signing;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.StartMysticCryptApplication;
import io.github.astrapi69.mystic.crypt.ui.cli.HardenedCli;
import io.github.astrapi69.mystic.crypt.ui.cli.MysticCryptUiCli;

/**
 * The command the hardened child is started with (mystic-crypt-ui#1447): this JVM's own java,
 * without attach mechanism, crash core dump or a crash log outside the work directory, running the
 * application itself as {@code --cli sign-openpgp}, which reads the passphrase from standard input
 * and never from an argument
 */
final class HardenedChildCommand
{

	/** The file in the work directory the child's standard error goes to */
	static final String ERROR_OUTPUT = "child-errors.txt";

	/** The environment variables a JVM takes extra options or classes from */
	private static final Set<String> JVM_OPTION_VARIABLES = Set.of("JAVA_TOOL_OPTIONS",
		"_JAVA_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH");

	private HardenedChildCommand()
	{
	}

	/**
	 * The child that signs as the request says
	 *
	 * @param request
	 *            what to sign with which key
	 * @param workDirectory
	 *            the private directory of this signing, for the child's error output and a crash
	 *            log
	 * @return the process builder, not started
	 */
	static ProcessBuilder forSigning(final SigningRequest request, final Path workDirectory)
	{
		List<String> command = List.of(
			Path.of(System.getProperty("java.home"), "bin", "java").toString(),
			"-XX:+DisableAttachMechanism", "-XX:-CreateCoredumpOnCrash",
			"-XX:ErrorFile=" + workDirectory.resolve("hs_err_pid%p.log"),
			"--enable-native-access=ALL-UNNAMED", "-D" + HardenedCli.HARDENED_PROPERTY + "=true",
			"-cp", System.getProperty("java.class.path"),
			StartMysticCryptApplication.class.getName(), MysticCryptUiCli.CLI_ARGUMENT,
			"sign-openpgp", "--in", request.file().toString(), request.keySource().kind().option(),
			request.keySource().path().toString(), "--key", request.fingerprint(), "--signature",
			request.signature().toString(), "--passphrase-stdin");
		ProcessBuilder builder = new ProcessBuilder(command)
			.redirectError(workDirectory.resolve(ERROR_OUTPUT).toFile());
		Map<String, String> environment = builder.environment();
		Map<String, String> filtered = childEnvironment(environment);
		environment.clear();
		environment.putAll(filtered);
		return builder;
	}

	/**
	 * The environment of the child: the given one without the variables a JVM takes options or
	 * classes from, since an option there could load an agent into the child
	 *
	 * @param parent
	 *            the environment of this process
	 * @return the child's environment
	 */
	static Map<String, String> childEnvironment(final Map<String, String> parent)
	{
		return parent.entrySet().stream()
			.filter(variable -> !JVM_OPTION_VARIABLES.contains(variable.getKey()))
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
	}
}
