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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.openpgp.signing.OpenPgpSecretKeyCopies;
import io.github.astrapi69.mystic.crypt.openpgp.signing.SubkeyRevocationReason;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.GnuPgImporting.Consent;

/**
 * Handing a file to gpg, with files gpg wrote and homes gpg reads: what the user is asked, what
 * arrives, and what is said when nothing does
 */
class GnuPgImportingTest
{

	private static final String USER_ID = "Release Test <release@example.org>";

	private static final String NO_KEY = "The file holds no key. A revocation certificate is not "
		+ "imported here: it ends the key for good.\ngpg said: ";

	@TempDir
	static Path homes;

	/** The home the files come from, with the secret part of every key */
	private static ThrowawayGnuPgHome source;

	private static String release;

	private static String signing;

	private static Path medium;

	@TempDir
	Path directory;

	/** The home the files go into, empty at first */
	private ThrowawayGnuPgHome target;

	/** What the user was asked, in the order it was asked */
	private final List<ImportProposal> asked = new ArrayList<>();

	@BeforeAll
	static void writeTheFilesWithGpg() throws IOException
	{
		source = ThrowawayGnuPgHome.create(homes.resolve("source"));
		release = source.generate(USER_ID, "ed25519", "sign,cert", "0");
		source.addSubkey(release, "ed25519", "sign", "1y");
		signing = subkeyOf(source, release);
		medium = source.writeMedium(release, homes.resolve("medium"));
	}

	@AfterAll
	static void stopTheAgentOfTheSource() throws IOException
	{
		source.close();
	}

	@BeforeEach
	void makeTheTarget() throws IOException
	{
		target = ThrowawayGnuPgHome.create(directory.resolve("target"));
	}

	@AfterEach
	void stopTheAgentOfTheTarget() throws IOException
	{
		target.close();
	}

	private static String subkeyOf(final ThrowawayGnuPgHome home, final String primaryKey)
		throws IOException
	{
		List<String> fingerprints = home.listKeys().stream()
			.map(ThrowawayGnuPgHome.ListedKey::fingerprint).toList();
		return fingerprints.get(fingerprints.indexOf(primaryKey) + 1);
	}

	private static Path onTheMedium(final String copy)
	{
		return medium.resolve(release.substring(release.length() - 16) + "-" + copy + ".asc");
	}

	private Path written(final String name, final byte[] content) throws IOException
	{
		return Files.write(directory.resolve(name), content);
	}

	private Consent answering(final boolean answer)
	{
		return proposal -> {
			asked.add(proposal);
			return answer;
		};
	}

	private KeyReport importing(final Path file, final boolean answer) throws IOException
	{
		return GnuPgImporting.importFile(new ImportTask(target.directory(), file),
			new GnuPgProgram(), answering(answer));
	}

	private List<String> secretPartsOfTheTarget() throws IOException
	{
		return target.listKeys().stream().filter(ThrowawayGnuPgHome.ListedKey::secretHere)
			.map(ThrowawayGnuPgHome.ListedKey::fingerprint).toList();
	}

	private static String primaryLine(final String difference)
	{
		return "primary key " + KeyRows.grouped(release) + " [SC]: " + difference;
	}

	private static String subkeyLine(final String difference)
	{
		return "subkey " + KeyRows.grouped(signing) + " [S]: " + difference;
	}

	private void assertTheTargetIsUntouched() throws IOException
	{
		try (Stream<Path> entries = Files.list(target.directory()))
		{
			assertEquals(List.of(), entries.toList(), "gpg wrote nothing into the home");
		}
	}

	private static void assertNothingImported(final String details, final KeyReport report)
	{
		assertEquals(new KeyReport(false, "Nothing was imported", details), report);
	}

	private static GnuPgImportPanelModel modelOf(final String home, final String file)
	{
		GnuPgImportPanelModel model = new GnuPgImportPanelModel();
		model.setGnuPgHomePath(home);
		model.setKeyFile(file);
		return model;
	}

	@Test
	@DisplayName("a filled window is the task it shows, blanks around a name are not part of it")
	void taskFor_isWhatTheWindowShows()
	{
		assertEquals(new ImportTask(target.directory(), onTheMedium("secret")), GnuPgImporting
			.taskFor(modelOf(" " + target.directory() + " ", " " + onTheMedium("secret") + " ")));
	}

	@Test
	@DisplayName("no file and a folder in its place are refused, with a message that says so")
	void taskFor_refusesWhatIsNoFile()
	{
		String home = target.directory().toString();

		assertEquals("choose the file gpg is to take", assertThrows(IllegalArgumentException.class,
			() -> GnuPgImporting.taskFor(modelOf(home, " "))).getMessage());
		assertEquals(directory + " is not a file", assertThrows(IllegalArgumentException.class,
			() -> GnuPgImporting.taskFor(modelOf(home, directory.toString()))).getMessage());
	}

	@Test
	@DisplayName("a file with every secret part arrives in an empty home, after the user was asked "
		+ "about each key and the primary key was pointed out")
	void everySecretPart_arrivesInAnEmptyHome() throws IOException
	{
		Path file = onTheMedium("secret");
		byte[] before = Files.readAllBytes(file);

		KeyReport report = importing(file, true);

		assertEquals(new KeyReport(true, "gpg took the file into " + target.directory(),
			primaryLine("new, with its secret part") + "\n"
				+ subkeyLine("new, with its secret part")),
			report);
		assertEquals(List.of(release, signing), secretPartsOfTheTarget());
		ImportProposal proposal = asked.getFirst();
		assertEquals(1, asked.size());
		assertEquals(new ImportTask(target.directory(), file), proposal.task());
		assertEquals(List.of(USER_ID), proposal.held().stream().map(KeyRingState::userId).toList());
		assertEquals(
			List.of(primaryLine("new, with its secret part"),
				subkeyLine("new, with its secret part")),
			proposal.changes().stream().map(KeyChanges::lineOf).toList());
		assertTrue(proposal.changes().stream().anyMatch(KeyChange::bringsAPrimaryKey));
		assertArrayEquals(before, Files.readAllBytes(file), "the file stays as it is");
	}

	@Test
	@DisplayName("the secret part of a subkey joins the public key, and the primary key stays "
		+ "offline")
	void aSubkeyAlone_leavesThePrimaryKeyOffline() throws IOException
	{
		target.importKeys(source.exportPublicKey(release));
		Path file = written("ci-subkey.gpg", source.exportSecretSubkeys(release));

		KeyReport report = importing(file, true);

		assertEquals(new KeyReport(true, "gpg took the file into " + target.directory(),
			subkeyLine("with its secret part")), report);
		assertEquals(List.of(signing), secretPartsOfTheTarget());
		assertEquals(List.of(primaryLine("there already"), subkeyLine("with its secret part")),
			asked.getFirst().changes().stream().map(KeyChanges::lineOf).toList());
	}

	@Test
	@DisplayName("an import the user does not want leaves the home as it is")
	void withoutConsent_theHomeStaysAsItIs() throws IOException
	{
		KeyReport report = importing(onTheMedium("secret"), false);

		assertNothingImported("the import was cancelled", report);
		assertEquals(1, asked.size());
		assertTheTargetIsUntouched();
	}

	@Test
	@DisplayName("a file whose keys the home has changes nothing, and the report says so")
	void importingAgain_changesNoKey() throws IOException
	{
		importing(onTheMedium("secret"), true);

		KeyReport report = importing(onTheMedium("secret"), true);

		assertTrue(report.done());
		assertEquals(
			"No key changed: the home had each of them, with the same secret part, expiry and "
				+ "revocation. gpg does not replace a secret part it has, so its passphrase is the "
				+ "one it was.",
			report.details());
		assertEquals(List.of(primaryLine("there already"), subkeyLine("there already")),
			asked.getLast().changes().stream().map(KeyChanges::lineOf).toList());
	}

	@Test
	@DisplayName("a copy with another passphrase does not replace the secret parts the home has, as "
		+ "the report says")
	void aCopyWithAnotherPassphrase_replacesNoSecretPart() throws Exception
	{
		importing(onTheMedium("secret"), true);
		Map<String, String> before = secretKeyFilesOfTheTarget();
		Path copy = directory.resolve("copy.asc");
		OpenPgpSecretKeyCopies.copy(onTheMedium("secret"), List.of(release, signing), copy,
			source.passphrase(), target.passphrase());

		KeyReport report = importing(copy, true);

		assertTrue(report.done());
		assertTrue(report.details().startsWith("No key changed"), report.details());
		assertEquals(2, before.size());
		assertEquals(before, secretKeyFilesOfTheTarget());
	}

	/** What gpg's agent keeps of each secret key, by the name of its file */
	private Map<String, String> secretKeyFilesOfTheTarget() throws IOException
	{
		Map<String, String> content = new TreeMap<>();
		try (Stream<Path> files = Files.list(target.directory().resolve("private-keys-v1.d")))
		{
			for (Path file : files.toList())
			{
				content.put(file.getFileName().toString(),
					HexFormat.of().formatHex(Files.readAllBytes(file)));
			}
		}
		return content;
	}

	@Test
	@DisplayName("an older copy of a public key does not bring its older expiry back")
	void anOlderCopy_keepsTheNewerExpiry() throws IOException
	{
		String another = source.generate("Extended Test <extended@example.org>", "ed25519",
			"sign,cert", "1y");
		Path older = written("older.gpg", source.exportPublicKey(another));
		source.setExpiry(another, "3y");
		target.importKeys(source.exportPublicKey(another));
		Instant newer = target.listKeys().getFirst().expires();

		KeyReport report = importing(older, true);

		assertTrue(asked.getFirst().changes().getFirst().expiryChanged(),
			"the file names another day than the home");
		assertTrue(report.details().startsWith("No key changed"), report.details());
		assertEquals(newer, target.listKeys().getFirst().expires());
	}

	@Test
	@DisplayName("a public key with a revocation revokes the subkey in the home")
	void aRevokedSubkey_isRevokedInTheHome() throws IOException
	{
		String another = source.generate("Another Test <another@example.org>", "ed25519",
			"sign,cert", "0");
		source.addSubkey(another, "ed25519", "sign", "1y");
		String replaced = subkeyOf(source, another);
		target.importKeys(source.exportPublicKey(another));
		source.revokeSubkey(another, replaced);

		KeyReport report = importing(
			written("release-key-revoked-public.gpg", source.exportPublicKey(another)), true);

		assertEquals("subkey " + KeyRows.grouped(replaced) + " [S]: revoked", report.details());
		assertEquals("r", target.validityOf(replaced));
		assertFalse("r".equals(target.validityOf(another)), "the primary key is not revoked");
		assertFalse(asked.getFirst().changes().stream().anyMatch(KeyChange::endsAPrimaryKey));
	}

	@Test
	@DisplayName("a second revocation, because somebody else may have the subkey after all, is said "
		+ "before gpg takes it and afterwards")
	void aWiderRevocation_isNoFileThatChangesNothing() throws Exception
	{
		String another = source.generate("Wider Test <wider@example.org>", "ed25519", "sign,cert",
			"0");
		source.addSubkey(another, "ed25519", "sign", "1y");
		String subkey = subkeyOf(source, another);
		source.revokeSubkey(another, subkey);
		target.importKeys(source.exportPublicKey(another));
		// gpg takes a second revocation only when it is dated later than the first, by the second
		Thread.sleep(Duration.ofSeconds(1));
		source.revokeSubkey(another, subkey, SubkeyRevocationReason.COMPROMISED);

		KeyReport report = importing(
			written("release-key-revoked-again.gpg", source.exportPublicKey(another)), true);

		String said = "subkey " + KeyRows.grouped(subkey)
			+ " [S]: nothing it signed counts any more";
		assertEquals(said, KeyChanges.lineOf(asked.getFirst().changes().getLast()));
		assertEquals(said, report.details());
	}

	@Test
	@DisplayName("a public key whose primary key is revoked is pointed out before gpg takes it")
	void aRevokedPrimaryKey_isPointedOut() throws IOException
	{
		target.importKeys(source.exportPublicKey(release));
		byte[] revoked;
		try (ThrowawayGnuPgHome revoking = ThrowawayGnuPgHome.create(directory.resolve("revoking")))
		{
			revoking.importKeys(source.exportPublicKey(release));
			revoking.importKeys(certificateWithoutTheColon());
			revoked = revoking.exportPublicKey(release);
		}

		KeyReport report = importing(written("revoked.gpg", revoked), false);

		assertNothingImported("the import was cancelled", report);
		assertTrue(asked.getFirst().changes().stream().anyMatch(KeyChange::endsAPrimaryKey));
		assertFalse("r".equals(target.validityOf(release)), "the home was not touched");
	}

	/** gpg puts a colon before the armor, so that nobody revokes a key by accident */
	private static byte[] certificateWithoutTheColon() throws IOException
	{
		return Files.readString(onTheMedium("revoke"), StandardCharsets.UTF_8)
			.replace(":-----BEGIN", "-----BEGIN").getBytes(StandardCharsets.UTF_8);
	}

	@ParameterizedTest(name = "with the colon that gpg puts before it: {0}")
	@ValueSource(booleans = { true, false })
	@DisplayName("a revocation certificate is not imported, and nobody is asked: it would end the "
		+ "key")
	void aRevocationCertificate_isRefused(final boolean withTheColon) throws IOException
	{
		target.importKeys(source.exportPublicKey(release));
		Path file = withTheColon
			? onTheMedium("revoke")
			: written("release-key-revoke.asc", certificateWithoutTheColon());

		KeyReport report = importing(file, true);

		assertFalse(report.done());
		assertEquals("Nothing was imported", report.message());
		assertTrue(report.details().startsWith(NO_KEY), report.details());
		assertEquals(List.of(), asked);
		assertFalse("r".equals(target.validityOf(release)), "the key is not revoked");
	}

	@Test
	@DisplayName("a file that holds something else is refused with the words of gpg")
	void somethingElse_isRefused() throws IOException
	{
		KeyReport report = importing(
			written("notes.txt", "no key".getBytes(StandardCharsets.UTF_8)), true);

		assertFalse(report.done());
		assertTrue(
			report.details().startsWith(NO_KEY) && report.details().length() > NO_KEY.length(),
			report.details());
		assertEquals(List.of(), asked);
		assertTheTargetIsUntouched();
	}

	@Test
	@DisplayName("a home that is not there is said before anybody is asked, and none is made")
	void aMissingHome_isNotMade()
	{
		Path missing = directory.resolve("missing");

		assertThrows(IOException.class,
			() -> GnuPgImporting.importFile(new ImportTask(missing, onTheMedium("secret")),
				new GnuPgProgram(), answering(true)));

		assertEquals(List.of(), asked);
		assertTrue(Files.notExists(missing));
	}

	@Test
	@DisplayName("without gpg on the computer nothing is imported, and nobody is asked")
	void withoutGpg_nothingIsImported() throws IOException
	{
		String nowhere = directory.resolve("no-program").toString();

		KeyReport report = GnuPgImporting.importFile(
			new ImportTask(target.directory(), onTheMedium("secret")),
			new GnuPgProgram(nowhere, nowhere), answering(true));

		assertNothingImported("gpg is not on this computer", report);
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("when gpg does not take the file into the home the user named, its words are shown")
	void aRefusalOfTheHome_isShown() throws IOException
	{
		Path program = Files.writeString(directory.resolve("gpg"), """
			#!/bin/sh
			case "$2" in
				*release-key-trial-*) exec gpg "$@" ;;
			esac
			echo 'no space left on the device'
			exit 2
			""");
		Files.setPosixFilePermissions(program, PosixFilePermissions.fromString("rwx------"));

		KeyReport report = GnuPgImporting.importFile(
			new ImportTask(target.directory(), onTheMedium("secret")),
			new GnuPgProgram(program.toString(), "gpgconf"), answering(true));

		assertEquals(new KeyReport(false, "gpg did not take the whole file",
			"No key changed.\ngpg said: no space left on the device"), report);
		assertEquals(1, asked.size());
	}

	@Test
	@DisplayName("the home for the trial is gone once the user has the answer")
	void theTrialHome_isGone() throws IOException
	{
		Path given = directory.resolve("homes.txt");
		Path program = Files.writeString(directory.resolve("gpg"),
			"#!/bin/sh\nprintf '%s\\n' \"$2\" >> '" + given + "'\nexec gpg \"$@\"\n");
		Files.setPosixFilePermissions(program, PosixFilePermissions.fromString("rwx------"));

		GnuPgImporting.importFile(new ImportTask(target.directory(), onTheMedium("secret")),
			new GnuPgProgram(program.toString(), "gpgconf"), answering(true));

		List<Path> used = Files.readAllLines(given).stream().map(Path::of).toList();
		assertEquals(2, used.size());
		assertEquals(target.directory(), used.getLast());
		assertTrue(Files.notExists(used.getFirst()), "the home with the copied keys is gone");
	}
}
