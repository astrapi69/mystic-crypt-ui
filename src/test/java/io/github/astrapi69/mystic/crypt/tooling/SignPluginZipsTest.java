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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * {@code make sign-plugin-zips} signs with the application's own command line (#1447):
 * {@code scripts/plugin-zip-signatures.py sign} starts this application for real, with a throwaway
 * key gpg makes here at run time, and {@code plugin-zip-signatures.py check}, which verifies with
 * gpg what the installer is about to pack, judges the signatures. How the script starts the
 * application is tested in {@code scripts/plugin_zip_signatures_test.py}. The release is built on
 * Linux, so this runs there only
 */
@EnabledOnOs(OS.LINUX)
class SignPluginZipsTest
{

	private static final String SCRIPT = new File("scripts/plugin-zip-signatures.py")
		.getAbsolutePath();

	private static final String USER_ID = "throwaway@example.invalid";

	private static final List<String> PLUGINS = List.of("a", "b", "c");

	/** How long one program may take */
	private static final long TIMEOUT_MINUTES = 2;

	@TempDir
	Path directory;

	/** The passphrase the throwaway key is protected with */
	private final String passphrase = TestPasswords.throwaway();

	private Path gnupgHome;

	private Path keyFile;

	private Path installXml;

	private final List<Path> zips = new ArrayList<>();

	private String primaryKey;

	/** The subkey the script is told to sign with, the older one */
	private String pluginSubkey;

	/** The newer signing subkey, the one gpg would take by itself */
	private String releaseSubkey;

	/**
	 * What a program printed and how it ended
	 *
	 * @param exit
	 *            the exit code
	 * @param output
	 *            standard output and standard error in the order they were written
	 */
	record Run(int exit, String output) {
	}

	@BeforeEach
	void makeAKeyOfTheReleaseKeysShapeAndThreeZips() throws IOException, InterruptedException
	{
		gnupgHome = Files.createDirectory(directory.resolve("gnupg"),
			PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
		makeKey();
		keyFile = Files.writeString(directory.resolve("key.asc"),
			gpg("--armor", "--export", primaryKey), StandardCharsets.US_ASCII);
		StringBuilder entries = new StringBuilder();
		for (String plugin : PLUGINS)
		{
			Path zip = directory.resolve(plugin + "-plugin-1.0.0.zip");
			zips.add(Files.writeString(zip, "the zip of " + plugin, StandardCharsets.UTF_8));
			entries.append("<singlefile src=\"").append(zip).append("\" target=\"x\" />\n");
		}
		installXml = Files.writeString(directory.resolve("install.xml"),
			"<installation>\n" + entries + "</installation>\n", StandardCharsets.UTF_8);
	}

	/** A primary key that only certifies, a plugin signing subkey and a newer release subkey */
	private void makeKey() throws IOException, InterruptedException
	{
		Instant now = Instant.now();
		gpg("--faked-system-time", daysBefore(now, 20), "--quick-gen-key", USER_ID, "ed25519",
			"cert", "never");
		primaryKey = fingerprints().getFirst();
		gpg("--faked-system-time", daysBefore(now, 10), "--quick-add-key", primaryKey, "ed25519",
			"sign", "never");
		gpg("--faked-system-time", daysBefore(now, 1), "--quick-add-key", primaryKey, "ed25519",
			"sign", "never");
		List<String> fingerprints = fingerprints();
		pluginSubkey = fingerprints.get(1);
		releaseSubkey = fingerprints.get(2);
	}

	private static String daysBefore(final Instant now, final int days)
	{
		return Long.toString(now.minus(days, ChronoUnit.DAYS).getEpochSecond());
	}

	private List<String> fingerprints() throws IOException, InterruptedException
	{
		return gpg("--with-colons", "--with-subkey-fingerprint", "--list-keys", USER_ID).lines()
			.filter(line -> line.startsWith("fpr:")).map(line -> line.split(":")[9]).toList();
	}

	@AfterEach
	void stopTheAgentGpgStarted() throws IOException, InterruptedException
	{
		run("", "gpgconf", "--homedir", gnupgHome.toString(), "--kill", "all");
	}

	@Test
	@DisplayName("after one passphrase every zip has a good signature by exactly the plugin subkey")
	void signsEveryZipWithThePluginSubkey() throws IOException, InterruptedException
	{
		Path stale = Files.writeString(signatureOf(zips.getFirst()), "an older signature",
			StandardCharsets.UTF_8);

		Run signed = sign(passphrase);

		assertEquals(0, signed.exit(), signed.output());
		assertTrue(
			signed.output()
				.contains("3 plugin zips signed with the plugin signing subkey " + pluginSubkey),
			signed.output());
		assertNotEquals("an older signature", Files.readString(stale),
			"a signature that was there is replaced");
		Run byThePluginSubkey = check(pluginSubkey);
		assertEquals(0, byThePluginSubkey.exit(), byThePluginSubkey.output());
		Run byTheReleaseSubkey = check(releaseSubkey);
		assertEquals(1, byTheReleaseSubkey.exit(), byTheReleaseSubkey.output());
		assertTrue(byTheReleaseSubkey.output().contains("3 of 3 plugin zips"),
			byTheReleaseSubkey.output());
	}

	@Test
	@DisplayName("a wrong passphrase signs no zip and says so")
	void signsNothingWithAWrongPassphrase() throws IOException, InterruptedException
	{
		Run refused = sign(TestPasswords.throwaway());

		assertEquals(1, refused.exit(), refused.output());
		assertTrue(refused.output().contains("the passphrase does not open the secret key"),
			refused.output());
		assertTrue(refused.output().contains("exit code 1"), refused.output());
		for (Path zip : zips)
		{
			assertFalse(Files.exists(signatureOf(zip)), zip + " was not signed");
		}
	}

	private static Path signatureOf(final Path zip)
	{
		return Path.of(zip + ".asc");
	}

	private Run sign(final String typed) throws IOException, InterruptedException
	{
		return script(typed + "\n", pluginSubkey, "sign", "--java",
			Path.of(System.getProperty("java.home"), "bin", "java").toString(), "--application",
			System.getProperty("java.class.path"));
	}

	private Run check(final String subkey) throws IOException, InterruptedException
	{
		return script("", subkey, "check", "--key-file", keyFile.toString());
	}

	private Run script(final String input, final String subkey, final String... command)
		throws IOException, InterruptedException
	{
		Path pins = Files.writeString(directory.resolve("pins.sh"),
			"release_key=\"" + primaryKey + "\"\nplugin_subkey=\"" + subkey + "\"\n",
			StandardCharsets.US_ASCII);
		List<String> arguments = new ArrayList<>(List.of("python3", "-I", SCRIPT));
		arguments.addAll(List.of(command));
		arguments
			.addAll(List.of("--pins", pins.toString(), "--install-xml", installXml.toString()));
		zips.forEach(zip -> arguments.add(zip.toString()));
		return run(input, arguments.toArray(String[]::new));
	}

	private String gpg(final String... arguments) throws IOException, InterruptedException
	{
		List<String> command = new ArrayList<>(
			List.of("gpg", "--homedir", gnupgHome.toString(), "--batch", "--no-tty", "--quiet",
				"--pinentry-mode", "loopback", "--passphrase-fd", "0"));
		command.addAll(List.of(arguments));
		Run run = run(passphrase + "\n", command.toArray(String[]::new));
		assertEquals(0, run.exit(), run.output());
		return run.output();
	}

	private Run run(final String input, final String... command)
		throws IOException, InterruptedException
	{
		Path output = Files.createTempFile(directory, "output", ".txt");
		ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true)
			.redirectOutput(output.toFile());
		builder.environment().put("GNUPGHOME", gnupgHome.toString());
		builder.environment().put("LC_ALL", "C.UTF-8");
		Process process = builder.start();
		try (OutputStream standardInput = process.getOutputStream())
		{
			standardInput.write(input.getBytes(StandardCharsets.UTF_8));
		}
		assertTrue(process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES),
			() -> String.join(" ", command) + " did not end");
		return new Run(process.exitValue(), Files.readString(output, StandardCharsets.UTF_8));
	}
}
