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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.CopyTrial.ProbeSigner;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.CopyTrial.TrialResult;

/**
 * The trial of a copy: with the gpg of this computer and a copy gpg wrote, and with small programs
 * in its place for what gpg does not do on demand
 */
class CopyTrialTest
{

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static Path copy;

	private static List<SecretKeyInFile> keys;

	@TempDir
	Path directory;

	/** The fingerprints a probe was signed with */
	private final List<String> signed = new ArrayList<>();

	@BeforeAll
	static void writeACopyWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		String release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert",
			"0");
		home.addSubkey(release, "ed25519", "sign", "1y");
		home.addSubkey(release, "cv25519", "encr", "1y");
		copy = home.writeMedium(release, homes.resolve("medium"))
			.resolve(release.substring(release.length() - 16) + "-secret.asc");
		keys = SecretKeysInFile.in(copy.toString(), homes.resolve("no-home")).keys();
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	/** Answers as told and overwrites the passphrase, as the application does */
	private ProbeSigner answering(final Outcome outcome, final String detail)
	{
		return (file, fingerprint, passphrase) -> {
			assertEquals(copy, file);
			assertArrayEquals(home.passphrase(), passphrase);
			Arrays.fill(passphrase, '\0');
			signed.add(fingerprint);
			return new OpenPgpKeyMaintenanceAnswer(outcome, detail, List.of());
		};
	}

	private ProbeSigner signing()
	{
		return answering(Outcome.DONE, "signed");
	}

	private Path program(final String name, final String script) throws IOException
	{
		Path program = Files.writeString(directory.resolve(name), "#!/bin/sh\n" + script);
		return Files.setPosixFilePermissions(program, PosixFilePermissions.fromString("rwx------"));
	}

	private static String nameOf(final SecretKeyInFile key)
	{
		return KeyRows.grouped(key.fingerprint());
	}

	@Test
	@DisplayName("every key that signs signs a probe, gpg takes the copy with every secret part, "
		+ "and the passphrase is still there afterwards")
	void aGoodCopy_passes()
	{
		char[] passphrase = home.passphrase();

		TrialResult result = new CopyTrial(signing(), new GnuPgProgram()).of(copy, keys,
			passphrase);

		assertEquals(List.of("SC", "S", "E"), keys.stream().map(SecretKeyInFile::usage).toList());
		assertEquals(
			List.of(nameOf(keys.get(0)) + " signed a probe with the passphrase of the copy",
				nameOf(keys.get(1)) + " signed a probe with the passphrase of the copy",
				"gpg took the copy into an empty keyring, with the secret part of 3 key(s)"),
			result.lines());
		assertTrue(result.passed());
		assertEquals(keys.subList(0, 2).stream().map(SecretKeyInFile::fingerprint).toList(),
			signed);
		assertArrayEquals(home.passphrase(), passphrase);
	}

	@Test
	@DisplayName("a key that signs no probe fails the copy, with the reason, and gpg is asked "
		+ "nevertheless")
	void aKeyThatDoesNotSign_fails()
	{
		TrialResult result = new CopyTrial(answering(Outcome.REFUSED, "wrong passphrase"),
			new GnuPgProgram()).of(copy, keys, home.passphrase());

		assertFalse(result.passed());
		assertEquals(nameOf(keys.get(0)) + " did not sign a probe: wrong passphrase",
			result.lines().getFirst());
		assertEquals("gpg took the copy into an empty keyring, with the secret part of 3 key(s)",
			result.lines().getLast());
	}

	@Test
	@DisplayName("a process that cannot be started fails the copy")
	void aProcessThatDoesNotStart_fails()
	{
		TrialResult result = new CopyTrial((file, fingerprint, passphrase) -> {
			throw new IOException("the process could not be started");
		}, new GnuPgProgram()).of(copy, keys, home.passphrase());

		assertFalse(result.passed());
		assertEquals(
			nameOf(keys.get(0)) + " did not sign a probe: the process could not be started",
			result.lines().getFirst());
	}

	@Test
	@DisplayName("a copy with another set of keys than was asked for fails, and says which arrived")
	void otherKeys_fail()
	{
		TrialResult result = new CopyTrial(signing(), new GnuPgProgram()).of(copy,
			keys.subList(0, 1), home.passphrase());

		assertFalse(result.passed());
		assertEquals(
			"The import into an empty keyring by gpg failed: the secret parts of "
				+ String
					.join(", ",
						keys.stream().map(SecretKeyInFile::fingerprint).sorted()
							.map(KeyRows::grouped).toList())
				+ " arrived",
			result.lines().getLast());
	}

	@Test
	@DisplayName("gpg gets an own home, the file and no question to ask, its refusal is shown, and "
		+ "the home is gone afterwards")
	void aRefusalOfGpg_fails() throws IOException
	{
		Path arguments = directory.resolve("arguments.txt");
		Path gpg = program("gpg", "printf '%s\\n' \"$@\" \"home:$GNUPGHOME\" > '" + arguments
			+ "'\n" + "touch \"$2/a-key\"\necho 'no valid data'\nexit 2\n");
		Path gpgconf = program("gpgconf", "exit 0\n");

		TrialResult result = new CopyTrial(signing(),
			new GnuPgProgram(gpg.toString(), gpgconf.toString())).of(copy, keys, home.passphrase());

		assertFalse(result.passed());
		assertEquals("The import into an empty keyring by gpg failed: no valid data",
			result.lines().getLast());
		List<String> given = Files.readAllLines(arguments);
		assertEquals(List.of("--homedir", given.get(1), "--batch", "--no-tty", "--import",
			copy.toString(), "home:"), given);
		assertTrue(Files.notExists(Path.of(given.get(1))), "the home with the copied keys is gone");
	}

	@Test
	@DisplayName("a program that says yes and imports nothing fails the copy")
	void anEmptyKeyring_fails() throws IOException
	{
		Path yes = program("yes", "exit 0\n");

		TrialResult result = new CopyTrial(signing(),
			new GnuPgProgram(yes.toString(), yes.toString())).of(copy, keys, home.passphrase());

		assertFalse(result.passed());
		assertEquals("The import into an empty keyring by gpg failed: the secret parts of no key "
			+ "arrived", result.lines().getLast());
	}

	@Test
	@DisplayName("without gpg on the computer the probe alone decides, and the window says that "
		+ "gpg was not asked")
	void withoutGpg_theProbeDecides()
	{
		String nowhere = directory.resolve("no-program").toString();

		TrialResult result = new CopyTrial(signing(), new GnuPgProgram(nowhere, nowhere)).of(copy,
			keys, home.passphrase());

		assertTrue(result.passed());
		assertEquals("gpg is not on this computer, so whether it takes the copy was not tried",
			result.lines().getLast());
	}
}
