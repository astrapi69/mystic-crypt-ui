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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.StartMysticCryptApplication;
import io.github.astrapi69.mystic.crypt.ui.cli.HardenedCli;

/**
 * The command the hardened child is started with (mystic-crypt-ui#1447): this JVM's own java with
 * the hardening switches, the application itself with {@code --cli sign-openpgp}, the passphrase on
 * standard input only, and none of the environment variables a JVM takes extra options from
 */
class HardenedChildCommandTest
{

	@TempDir
	Path directory;

	private SigningRequest request()
	{
		return new SigningRequest(directory.resolve("notes.txt"),
			KeySource.secretKeyFile(directory.resolve("key-secret.asc")),
			"0123456789ABCDEF0123456789ABCDEF01234567", directory.resolve("notes.txt.asc"));
	}

	@Test
	void theChildIsThisJavaWithTheHardeningSwitches()
	{
		List<String> command = HardenedChildCommand.forSigning(request(), directory).command();

		assertEquals(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
			command.get(0));
		assertTrue(command.contains("-XX:+DisableAttachMechanism"), command.toString());
		assertTrue(command.contains("-XX:-CreateCoredumpOnCrash"), command.toString());
		assertTrue(command.contains("-XX:ErrorFile=" + directory.resolve("hs_err_pid%p.log")),
			command.toString());
		assertTrue(command.contains("--enable-native-access=ALL-UNNAMED"), command.toString());
		assertTrue(command.contains("-D" + HardenedCli.HARDENED_PROPERTY + "=true"),
			command.toString());
	}

	@Test
	void theHeapOfTheChildIsNotLimited()
	{
		List<String> command = HardenedChildCommand.forSigning(request(), directory).command();

		assertTrue(command.stream().noneMatch(argument -> argument.startsWith("-Xmx")),
			"a key protected with Argon2 needs as much memory as its protection names: " + command);
	}

	@Test
	void theChildRunsTheApplicationsSignOpenPgpWithThePassphraseOnStandardInput()
	{
		List<String> command = HardenedChildCommand.forSigning(request(), directory).command();
		int main = command.indexOf(StartMysticCryptApplication.class.getName());

		assertTrue(main > 0, command.toString());
		assertEquals(
			List.of("--cli", "sign-openpgp", "--in", directory.resolve("notes.txt").toString(),
				"--secret-key", directory.resolve("key-secret.asc").toString(), "--key",
				"0123456789ABCDEF0123456789ABCDEF01234567", "--signature",
				directory.resolve("notes.txt.asc").toString(), "--passphrase-stdin"),
			command.subList(main + 1, command.size()));
	}

	/**
	 * What the child answers is shown in a window: on Windows picocli takes the environment for a
	 * terminal with colours although the output goes to a file, and the codes ended up in the text
	 */
	@Test
	void theChildAnswersWithoutColourCodes()
	{
		List<String> command = HardenedChildCommand.forSigning(request(), directory).command();
		int main = command.indexOf(StartMysticCryptApplication.class.getName());

		assertTrue(command.subList(0, main).contains("-Dpicocli.ansi=false"), command.toString());
	}

	/**
	 * The parent reads the answer as UTF-8, and a child whose output does not go to a terminal
	 * writes in the platform's encoding, Cp1252 on a Windows in German or English
	 */
	@Test
	void theChildAnswersInUtf8()
	{
		List<String> command = HardenedChildCommand.forSigning(request(), directory).command();
		int main = command.indexOf(StartMysticCryptApplication.class.getName());

		assertTrue(command.subList(0, main).containsAll(
			List.of("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")), command.toString());
	}

	@Test
	void aGnuPgHomeIsNamedWithItsOwnOption()
	{
		SigningRequest fromGnuPgHome = new SigningRequest(directory.resolve("notes.txt"),
			KeySource.gnupgHome(directory.resolve("gnupg")),
			"0123456789ABCDEF0123456789ABCDEF01234567", directory.resolve("notes.txt.asc"));

		List<String> command = HardenedChildCommand.forSigning(fromGnuPgHome, directory).command();
		int option = command.indexOf("--gnupg-home");

		assertTrue(option > 0, command.toString());
		assertEquals(directory.resolve("gnupg").toString(), command.get(option + 1));
		assertTrue(!command.contains("--secret-key"), command.toString());
	}

	@Test
	void theErrorOutputOfTheChildGoesIntoTheWorkDirectory()
	{
		ProcessBuilder builder = HardenedChildCommand.forSigning(request(), directory);

		assertEquals(directory.resolve(HardenedChildCommand.ERROR_OUTPUT).toFile(),
			builder.redirectError().file());
	}

	@Test
	void theChildGetsNoneOfTheVariablesAJvmTakesOptionsFrom()
	{
		Map<String, String> parent = Map.of("PATH", "/usr/bin", "LANG", "C.UTF-8",
			"JAVA_TOOL_OPTIONS", "-javaagent:/tmp/agent.jar", "_JAVA_OPTIONS", "-Xmx1g",
			"JDK_JAVA_OPTIONS", "-javaagent:/tmp/other.jar", "CLASSPATH", "/tmp/extra.jar");

		assertEquals(Map.of("PATH", "/usr/bin", "LANG", "C.UTF-8"),
			HardenedChildCommand.childEnvironment(parent));
	}

	/**
	 * Windows finds a variable whatever the case of its name, so a JVM there takes options from
	 * {@code Java_Tool_Options} too
	 */
	@Test
	void theVariablesAreRecognizedWhateverTheCaseOfTheirNames()
	{
		Map<String, String> parent = Map.of("Path", "C:\\Windows", "Java_Tool_Options",
			"-javaagent:agent.jar", "_java_options", "-Xmx1g", "jdk_java_options",
			"-javaagent:other.jar", "ClassPath", "extra.jar");

		assertEquals(Map.of("Path", "C:\\Windows"), HardenedChildCommand.childEnvironment(parent));
	}

	/**
	 * The dynamic linker loads the libraries these variables name into every process, the child
	 * included, where they could read the passphrase
	 */
	@Test
	void theChildGetsNoneOfTheVariablesTheDynamicLinkerLoadsLibrariesFrom()
	{
		Map<String, String> parent = Map.of("PATH", "/usr/bin", "LD_PRELOAD", "/tmp/first.so",
			"LD_AUDIT", "/tmp/second.so", "DYLD_INSERT_LIBRARIES", "/tmp/third.dylib");

		assertEquals(Map.of("PATH", "/usr/bin"), HardenedChildCommand.childEnvironment(parent));
	}

	@Test
	void aVariableAJvmTakesOptionsFromIsTakenOutOfTheProcessBuilder()
	{
		ProcessBuilder builder = new ProcessBuilder("java");
		builder.environment().put("JAVA_TOOL_OPTIONS", "-javaagent:agent.jar");
		builder.environment().put("KEPT", "as it was");

		Map<String, String> environment = HardenedChildCommand.withChildEnvironment(builder)
			.environment();

		assertFalse(environment.containsKey("JAVA_TOOL_OPTIONS"), environment.keySet().toString());
		assertEquals("as it was", environment.get("KEPT"));
	}

	@Test
	void theStartedChildsEnvironmentIsTheFilteredOne()
	{
		Map<String, String> environment = HardenedChildCommand.forSigning(request(), directory)
			.environment();

		assertEquals(HardenedChildCommand.childEnvironment(System.getenv()), environment);
	}
}
