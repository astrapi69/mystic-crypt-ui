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
import java.util.List;
import java.util.Set;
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
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest.Reason;

/**
 * What the window that revokes a subkey holds as a task, what the application is handed for it, and
 * what the window says about the answer
 */
class SubkeyRevokingTest
{

	private static final String NEXT = "The revocation counts for nobody yet: import the file "
		+ "into your GnuPG home and publish the public key.";

	private static final String NEXT_AT_ONCE = "The revocation counts for nobody yet, and until it "
		+ "does, what somebody else signs with the subkey counts: import the file into your GnuPG "
		+ "home and publish the public key now.";

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static String subkey;

	@TempDir
	Path medium;

	private Path primaryKeyFile;

	private RevokeSubkeyPanelModel model;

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

	@BeforeEach
	void fillTheWindow() throws IOException
	{
		primaryKeyFile = Files.writeString(medium.resolve("primary.asc"), "a throwaway file");
		SigningKey signingSubkey = new SigningKey(subkey, false, "ed25519", null, "Release Test");
		model = new RevokeSubkeyPanelModel();
		model.setGnuPgHomePath(home.directory().toString());
		model.setPrimaryKey(new SigningKey(release, true, "ed25519", null, "Release Test"));
		model.setSubkeys(new SigningSubkeys(List.of(signingSubkey), Set.of(subkey), ""));
		model.setSubkey(signingSubkey);
		model.setPrimaryKeyFile(primaryKeyFile.toString());
		model.setRevokedFile(medium.resolve("revoked.asc").toString());
	}

	private RevocationTask filled(final boolean leavesNoneThatSigns)
	{
		return filled(RevocationReason.REPLACED, leavesNoneThatSigns);
	}

	private RevocationTask filled(final RevocationReason reason, final boolean leavesNoneThatSigns)
	{
		return new RevocationTask(home.directory(), release, subkey, reason, primaryKeyFile,
			medium.resolve("revoked.asc"), leavesNoneThatSigns);
	}

	@Test
	@DisplayName("a filled window is the task it shows, and the task knows when no other subkey can "
		+ "sign")
	void taskFor_isWhatTheWindowHolds()
	{
		assertEquals(filled(true), SubkeyRevoking.taskFor(model));

		model.setSubkeys(new SigningSubkeys(List.of(model.getSubkey()),
			Set.of(subkey, "0123456789ABCDEF0123456789ABCDEF01234567"), ""));
		assertEquals(filled(false), SubkeyRevoking.taskFor(model));

		model.setReason(RevocationReason.IN_OTHER_HANDS);
		assertEquals(filled(RevocationReason.IN_OTHER_HANDS, false), SubkeyRevoking.taskFor(model));
	}

	static Stream<Arguments> whatIsMissing()
	{
		return Stream.of(
			refusal("no release key", (model, medium) -> model.setPrimaryKey(null),
				"choose the release key the subkey belongs to"),
			refusal("no subkey", (model, medium) -> model.setSubkey(null),
				"choose the subkey to revoke"),
			refusal("no file of the primary key", (model, medium) -> model.setPrimaryKeyFile(" "),
				"choose the file with the secret part of the primary key"),
			refusal("a file of the primary key that is not there",
				(model, medium) -> model.setPrimaryKeyFile(medium.resolve("gone.asc").toString()),
				"%s/gone.asc is not a file"),
			refusal("no new file", (model, medium) -> model.setRevokedFile(""),
				"choose the new file for the public key with the revocation"),
			refusal("a new file that is there",
				(model, medium) -> model.setRevokedFile(medium.resolve("primary.asc").toString()),
				"%s/primary.asc is there already, and a key is never overwritten: choose another "
					+ "name"),
			refusal("a new file in a folder that is not there",
				(model, medium) -> model
					.setRevokedFile(medium.resolve("none").resolve("revoked.asc").toString()),
				"there is no folder %s/none"));
	}

	private static Arguments refusal(final String description,
		final BiConsumer<RevokeSubkeyPanelModel, Path> change, final String expected)
	{
		return Arguments.of(description, change, expected);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatIsMissing")
	@DisplayName("what is missing or cannot be is refused with the reason")
	void taskFor_refuses(final String description,
		final BiConsumer<RevokeSubkeyPanelModel, Path> change, final String expected)
	{
		change.accept(model, medium);

		assertEquals(expected.replace("%s", medium.toString()),
			assertThrows(IllegalArgumentException.class, () -> SubkeyRevoking.taskFor(model))
				.getMessage());
	}

	@ParameterizedTest(name = "[{0}]")
	@CsvSource({ "/medium/primary.asc,/medium/release-key-revoked-public.asc", "'',''" })
	@DisplayName("the new file is proposed beside the file of the primary key, by a name the view of "
		+ "an offline medium reads as a public copy")
	void proposedFileFor_isBesideThePrimaryKey(final String typed, final String proposed)
	{
		assertEquals(proposed, SubkeyRevoking.proposedFileFor(typed));
	}

	@Test
	@DisplayName("the application is handed the public key as the home holds it now, in a file that "
		+ "is gone afterwards, and the passphrase is overwritten")
	void revoke_handsOverThePublicKeyOfTheHome() throws IOException
	{
		AtomicReference<Path> certificateFile = new AtomicReference<>();
		AtomicReference<byte[]> certificate = new AtomicReference<>();

		KeyReport report = SubkeyRevoking.revoke(filled(false), passphrase, (request, given) -> {
			certificateFile.set(request.certificateFile());
			certificate.set(Files.readAllBytes(request.certificateFile()));
			assertEquals(primaryKeyFile, request.primaryKeyFile());
			assertEquals(subkey, request.subkeyFingerprint());
			assertEquals(Reason.SUPERSEDED, request.reason());
			assertEquals(medium.resolve("revoked.asc"), request.revokedFile());
			assertSame(passphrase, given);
			return new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, "revoked: the file",
				List.of("memory is not locked"));
		});

		assertTrue(report.done());
		assertEquals("The public key with the revocation is in " + medium.resolve("revoked.asc"),
			report.message());
		assertEquals("revoked: the file\nNote: memory is not locked\n" + NEXT, report.details());
		assertFalse(Files.exists(certificateFile.get().getParent()), "the folder is gone");
		assertArrayEquals(new char[passphrase.length], passphrase);
		try (ThrowawayGnuPgHome second = ThrowawayGnuPgHome.create(homes.resolve("second")))
		{
			second.importKeys(certificate.get());
			assertEquals(fingerprintsIn(home), fingerprintsIn(second), "gpg reads the same keys");
		}
	}

	@Test
	@DisplayName("a subkey somebody else may have is revoked for that, and the report says that it "
		+ "is urgent")
	void revoke_saysThatItIsUrgent_whenSomebodyElseMayHaveTheSubkey() throws IOException
	{
		KeyReport report = SubkeyRevoking.revoke(filled(RevocationReason.IN_OTHER_HANDS, false),
			passphrase, (request, given) -> {
				assertEquals(Reason.COMPROMISED, request.reason());
				return new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, "revoked: the file",
					List.of());
			});

		assertTrue(report.done());
		assertEquals("revoked: the file\n" + NEXT_AT_ONCE, report.details());
	}

	private static List<String> fingerprintsIn(final ThrowawayGnuPgHome listed) throws IOException
	{
		return listed.listKeys().stream().map(ThrowawayGnuPgHome.ListedKey::fingerprint).toList();
	}

	@Test
	@DisplayName("a refusal is reported with the reason, without what to do next")
	void revoke_reportsWhyNothingWasRevoked() throws IOException
	{
		KeyReport report = SubkeyRevoking.revoke(filled(false), passphrase,
			(request, given) -> new OpenPgpKeyMaintenanceAnswer(Outcome.REFUSED,
				"error: the passphrase is wrong", List.of()));

		assertFalse(report.done());
		assertEquals("No subkey was revoked", report.message());
		assertEquals("the passphrase is wrong", report.details());
	}

	@Test
	@DisplayName("a process that could not be started leaves no file behind and no passphrase")
	void revoke_cleansUpAfterAFailure()
	{
		AtomicReference<Path> certificateFile = new AtomicReference<>();
		IOException notStarted = new IOException("no java there");

		assertSame(notStarted, assertThrows(IOException.class,
			() -> SubkeyRevoking.revoke(filled(false), passphrase, (request, given) -> {
				certificateFile.set(request.certificateFile());
				throw notStarted;
			})));

		assertFalse(Files.exists(certificateFile.get().getParent()), "the folder is gone");
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("a key the home does not hold any more revokes nothing, and the passphrase is "
		+ "overwritten")
	void revoke_refusesAKeyThatIsGone() throws IOException
	{
		Path empty = Files.createDirectory(medium.resolve("empty"));
		RevocationTask task = new RevocationTask(empty, release, subkey, RevocationReason.REPLACED,
			primaryKeyFile, medium.resolve("revoked.asc"), false);

		assertEquals("the key " + KeyRows.grouped(release) + " is not in " + empty + " any more",
			assertThrows(IOException.class,
				() -> SubkeyRevoking.revoke(task, passphrase, (request, given) -> {
					throw new AssertionError("nothing is revoked here");
				})).getMessage());
		assertArrayEquals(new char[passphrase.length], passphrase);
	}
}
