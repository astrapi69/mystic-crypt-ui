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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;

/**
 * What the window that extends the expiry of a subkey holds as a task, what the application is
 * handed for it, and what the window says about the answer
 */
class SubkeyExtendingTest
{

	private static final String NEXT = "The new expiry counts for nobody yet: import the file into "
		+ "your GnuPG home and publish the public key. The copies of the secret key, on the "
		+ "offline media for one, go on naming the old day: once the file is imported, copy the "
		+ "secret keys again.";

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);

	/** Noon of the day, so the start of that very day is before it */
	private static final Instant EXPIRES_NOW = Instant.parse("2028-10-09T12:00:00Z");

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static String subkey;

	@TempDir
	Path medium;

	private Path primaryKeyFile;

	private ExtendSubkeyPanelModel model;

	private final char[] passphrase = ("throwaway-" + UUID.randomUUID()).toCharArray();

	@BeforeAll
	static void writeTheHomeWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(release, "ed25519", "sign", "1y");
		subkey = home.listKeys().getLast().fingerprint();
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	private static SigningKey subkeyExpiring(final Instant expires)
	{
		return new SigningKey(subkey, false, "ed25519", expires, "Release Test");
	}

	@BeforeEach
	void fillTheWindow() throws IOException
	{
		primaryKeyFile = Files.writeString(medium.resolve("primary.asc"), "a throwaway file");
		model = new ExtendSubkeyPanelModel();
		model.setGnuPgHomePath(home.directory().toString());
		model.setPrimaryKey(new SigningKey(release, true, "ed25519", null, "Release Test"));
		model.setSubkey(subkeyExpiring(EXPIRES_NOW));
		model.setExpires("2030-10-09");
		model.setPrimaryKeyFile(primaryKeyFile.toString());
		model.setExtendedFile(medium.resolve("extended.asc").toString());
	}

	private ExtensionTask filled(final Path gnuPgHome)
	{
		return new ExtensionTask(gnuPgHome, release, subkeyExpiring(EXPIRES_NOW),
			LocalDate.of(2030, 10, 9), primaryKeyFile, medium.resolve("extended.asc"));
	}

	@Test
	@DisplayName("a filled window is the task it shows")
	void taskFor_isWhatTheWindowHolds()
	{
		assertEquals(filled(home.directory()), SubkeyExtending.taskFor(model, TODAY));
	}

	@Test
	@DisplayName("a subkey that has expired already is extended from tomorrow on")
	void taskFor_takesAnExpiredSubkey()
	{
		model.setSubkey(subkeyExpiring(Instant.parse("2026-12-01T00:00:00Z")));
		model.setExpires("2027-01-01");

		assertEquals(LocalDate.of(2027, 1, 1), SubkeyExtending.taskFor(model, TODAY).expires());
	}

	static Stream<Arguments> whatIsMissing()
	{
		return Stream.of(
			refusal("no release key", (model, medium) -> model.setPrimaryKey(null),
				"choose the release key the subkey belongs to"),
			refusal("no subkey", (model, medium) -> model.setSubkey(null),
				"choose the subkey that gets a later expiry"),
			refusal("no file of the primary key", (model, medium) -> model.setPrimaryKeyFile(" "),
				"choose the file with the secret part of the primary key"),
			refusal("a file of the primary key that is not there",
				(model, medium) -> model.setPrimaryKeyFile(medium.resolve("gone.asc").toString()),
				"%s/gone.asc is not a file"),
			refusal("no day", (model, medium) -> model.setExpires("in two years"),
				"type the day the subkey expires as year-month-day, for example 2028-12-31"),
			refusal("today", (model, medium) -> model.setExpires("2026-12-31"),
				"the subkey has to expire after today, not on 2026-12-31"),
			refusal("the day it expires already", (model, medium) -> model.setExpires("2028-10-09"),
				"the subkey expires on 2028-10-09 already: type a later day"),
			refusal("no new file", (model, medium) -> model.setExtendedFile(""),
				"choose the new file for the public key with the new expiry"),
			refusal("a new file that is there",
				(model, medium) -> model.setExtendedFile(medium.resolve("primary.asc").toString()),
				"%s/primary.asc is there already, and a key is never overwritten: choose another "
					+ "name"),
			refusal("a new file in a folder that is not there",
				(model, medium) -> model
					.setExtendedFile(medium.resolve("none").resolve("extended.asc").toString()),
				"there is no folder %s/none"));
	}

	private static Arguments refusal(final String description,
		final BiConsumer<ExtendSubkeyPanelModel, Path> change, final String expected)
	{
		return Arguments.of(description, change, expected);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatIsMissing")
	@DisplayName("what is missing or cannot be is refused with the reason")
	void taskFor_refuses(final String description,
		final BiConsumer<ExtendSubkeyPanelModel, Path> change, final String expected)
	{
		change.accept(model, medium);

		assertEquals(expected.replace("%s", medium.toString()),
			assertThrows(IllegalArgumentException.class,
				() -> SubkeyExtending.taskFor(model, TODAY)).getMessage());
	}

	@Test
	@DisplayName("a subkey that expires at the start of a day is not extended to that very day, and "
		+ "is to the day after")
	void taskFor_needsALaterDay()
	{
		model.setSubkey(subkeyExpiring(Instant.parse("2028-10-09T00:00:00Z")));
		model.setExpires("2028-10-09");

		assertEquals("the subkey expires on 2028-10-09 already: type a later day",
			assertThrows(IllegalArgumentException.class,
				() -> SubkeyExtending.taskFor(model, TODAY)).getMessage());

		model.setExpires("2028-10-10");
		assertEquals(LocalDate.of(2028, 10, 10), SubkeyExtending.taskFor(model, TODAY).expires());
	}

	@ParameterizedTest(name = "[{0}]")
	@CsvSource({ "/medium/primary.asc,/medium/release-key-extended-public.asc", "'',''" })
	@DisplayName("the new file is proposed beside the file of the primary key, by a name the view of "
		+ "an offline medium reads as a public copy")
	void proposedFileFor_isBesideThePrimaryKey(final String typed, final String proposed)
	{
		assertEquals(proposed, SubkeyExtending.proposedFileFor(typed));
	}

	@Test
	@DisplayName("the application is handed the public key of the home in a file that is gone "
		+ "afterwards, and the passphrase is overwritten")
	void extend_handsOverThePublicKeyOfTheHome() throws IOException
	{
		AtomicReference<Path> certificateFile = new AtomicReference<>();
		AtomicReference<byte[]> certificate = new AtomicReference<>();

		KeyReport report = SubkeyExtending.extend(filled(home.directory()), passphrase,
			(request, given) -> {
				certificateFile.set(request.certificateFile());
				certificate.set(Files.readAllBytes(request.certificateFile()));
				assertEquals(primaryKeyFile, request.primaryKeyFile());
				assertEquals(subkey, request.subkeyFingerprint());
				assertEquals(LocalDate.of(2030, 10, 9), request.expires());
				assertEquals(medium.resolve("extended.asc"), request.extendedFile());
				assertSame(passphrase, given);
				return new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, "extended: the file",
					List.of("memory is not locked"));
			});

		assertTrue(report.done());
		assertEquals("The public key with the new expiry is in " + medium.resolve("extended.asc"),
			report.message());
		assertEquals("extended: the file\nNote: memory is not locked\n" + NEXT, report.details());
		assertFalse(Files.exists(certificateFile.get().getParent()), "the folder is gone");
		assertArrayEquals(new char[passphrase.length], passphrase);
		try (ThrowawayGnuPgHome second = ThrowawayGnuPgHome.create(homes.resolve("second")))
		{
			second.importKeys(certificate.get());
			assertEquals(fingerprintsIn(home), fingerprintsIn(second), "gpg reads the same keys");
		}
	}

	private static List<String> fingerprintsIn(final ThrowawayGnuPgHome listed) throws IOException
	{
		return listed.listKeys().stream().map(ThrowawayGnuPgHome.ListedKey::fingerprint).toList();
	}

	@Test
	@DisplayName("a refusal is reported with the reason, without what to do next")
	void extend_reportsWhyNothingWasExtended() throws IOException
	{
		KeyReport report = SubkeyExtending.extend(filled(home.directory()), passphrase,
			(request, given) -> new OpenPgpKeyMaintenanceAnswer(Outcome.REFUSED,
				"error: the passphrase is wrong", List.of()));

		assertFalse(report.done());
		assertEquals("No expiry was extended", report.message());
		assertEquals("the passphrase is wrong", report.details());
	}

	@Test
	@DisplayName("a key the home does not hold any more extends nothing, and the passphrase is "
		+ "overwritten")
	void extend_refusesAKeyThatIsGone() throws IOException
	{
		Path empty = Files.createDirectory(medium.resolve("empty"));

		assertEquals("the key " + KeyRows.grouped(release) + " is not in " + empty + " any more",
			assertThrows(IOException.class,
				() -> SubkeyExtending.extend(filled(empty), passphrase, (request, given) -> {
					throw new AssertionError("nothing is extended here");
				})).getMessage());
		assertArrayEquals(new char[passphrase.length], passphrase);
	}
}
