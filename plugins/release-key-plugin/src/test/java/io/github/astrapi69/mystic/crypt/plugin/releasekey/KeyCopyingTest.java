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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPCertificate;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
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
import io.github.astrapi69.mystic.crypt.plugin.releasekey.KeyCopying.KeyCopier;

/**
 * What the window that copies keys proposes, what it refuses before anybody is asked for a
 * passphrase, and what it says once the copy is written. The keys are records, and a made-up copier
 * writes made-up bytes: what is measured here is what happens around the copying
 */
class KeyCopyingTest
{

	private static final SecretKeyInFile PRIMARY = primary("A", true);

	private static final SecretKeyInFile OFFLINE = primary("A", false);

	private static final SecretKeyInFile OLD = subkey("B", "S");

	private static final SecretKeyInFile ENCRYPTS = subkey("C", "E");

	private static final SecretKeyInFile NEW = subkey("D", "S");

	private static final SecretKeyInFile OF_ANOTHER_KEY = primary("F", true);

	private static final String COPIED = "what the copier wrote";

	@TempDir
	Path directory;

	private Path secretKeyFile;

	private Path firstMedium;

	private Path secondMedium;

	private Path userHome;

	private final CopyPassphrases passphrases = new CopyPassphrases(madeUp(), madeUp());

	private static SecretKeyInFile primary(final String digit, final boolean secretHere)
	{
		return new SecretKeyInFile(digit.repeat(40), digit.repeat(40), "SC", null, secretHere);
	}

	private static SecretKeyInFile subkey(final String digit, final String usage)
	{
		return new SecretKeyInFile(digit.repeat(40), "A".repeat(40), usage, null, true);
	}

	private static char[] madeUp()
	{
		return ("throwaway-" + UUID.randomUUID()).toCharArray();
	}

	@BeforeEach
	void makeTheFolders() throws IOException
	{
		secretKeyFile = Files.writeString(directory.resolve("keys.asc"), "keys");
		firstMedium = Files.createDirectory(directory.resolve("first"));
		secondMedium = Files.createDirectory(directory.resolve("second"));
		userHome = Files.createDirectory(directory.resolve("home"));
	}

	private static Set<String> fingerprintsOf(final SecretKeyInFile... keys)
	{
		return new LinkedHashSet<>(Stream.of(keys).map(SecretKeyInFile::fingerprint).toList());
	}

	@Test
	@DisplayName("the offline media start with every key the file has the secret part of")
	void offline_startsWithEveryKeyThatIsThere()
	{
		assertEquals(fingerprintsOf(PRIMARY, OLD, ENCRYPTS, NEW), KeyCopying
			.proposedKeys(CopyPurpose.OFFLINE_MEDIA, List.of(PRIMARY, OLD, ENCRYPTS, NEW)));
		assertEquals(fingerprintsOf(NEW),
			KeyCopying.proposedKeys(CopyPurpose.OFFLINE_MEDIA, List.of(OFFLINE, NEW)));
	}

	@Test
	@DisplayName("a build server starts with the newest subkey that signs, and with none when "
		+ "there is no such subkey")
	void buildServer_startsWithTheNewestSigningSubkey()
	{
		assertEquals(fingerprintsOf(NEW), KeyCopying.proposedKeys(CopyPurpose.BUILD_SERVER,
			List.of(PRIMARY, OLD, NEW, ENCRYPTS)));
		assertEquals(Set.of(),
			KeyCopying.proposedKeys(CopyPurpose.BUILD_SERVER, List.of(PRIMARY, ENCRYPTS)));
	}

	@Test
	@DisplayName("this computer starts with every subkey the file has the secret part of, and never "
		+ "with the primary key")
	void thisComputer_startsWithTheSubkeys()
	{
		assertEquals(fingerprintsOf(OLD, ENCRYPTS, NEW), KeyCopying
			.proposedKeys(CopyPurpose.THIS_COMPUTER, List.of(PRIMARY, OLD, ENCRYPTS, NEW)));
		assertEquals(Set.of(),
			KeyCopying.proposedKeys(CopyPurpose.THIS_COMPUTER, List.of(PRIMARY)));
	}

	@Test
	@DisplayName("the copies for a build server and for this computer have a place the steps name")
	void proposedFile_isTheOneOfTheSteps()
	{
		assertEquals(userHome.resolve("release-key-step9").resolve("daily-subkeys.asc").toString(),
			KeyCopying.proposedFile(CopyPurpose.THIS_COMPUTER, userHome));
		assertEquals("", KeyCopying.proposedFile(CopyPurpose.OFFLINE_MEDIA, userHome));
		assertEquals(userHome.resolve("release-key-ci").resolve("ci-subkey.asc").toString(),
			KeyCopying.proposedFile(CopyPurpose.BUILD_SERVER, userHome));
	}

	@Test
	@DisplayName("the name of a copy says what is in it, and the view of the offline media knows it")
	void proposedName_saysWhatIsInIt() throws IOException
	{
		assertEquals("release-key-secret.asc", KeyCopying.proposedName(List.of(PRIMARY, NEW)));
		assertEquals("release-key-primary-secret.asc", KeyCopying.proposedName(List.of(PRIMARY)));
		assertEquals("release-key-signing-secret.asc", KeyCopying.proposedName(List.of(NEW)));
		for (List<SecretKeyInFile> keys : List.of(List.of(PRIMARY, NEW), List.of(PRIMARY),
			List.of(NEW)))
		{
			assertTrue(KeyCopying.proposedName(keys).matches("release-key(-[a-z]+)*-secret\\.asc"));
		}
	}

	private KeyCopyPanelModel filled()
	{
		KeyCopyPanelModel model = new KeyCopyPanelModel();
		model.setSecretKeyFile(secretKeyFile.toString());
		model.setReadFile(secretKeyFile.toString());
		model.setKeys(new SecretKeysInFile(List.of(PRIMARY, OLD, NEW, OF_ANOTHER_KEY), ""));
		model.setChosen(fingerprintsOf(PRIMARY, NEW));
		model.setFirstCopy(firstMedium.resolve("copy.asc").toString());
		model.setSecondCopy(secondMedium.resolve("copy.asc").toString());
		return model;
	}

	@Test
	@DisplayName("a filled window is the task it shows, with the keys in the order of the file")
	void aFilledWindow_isTheTask()
	{
		assertEquals(
			new KeyCopyTask(CopyPurpose.OFFLINE_MEDIA, secretKeyFile, null, List.of(PRIMARY, NEW),
				List.of(firstMedium.resolve("copy.asc"), secondMedium.resolve("copy.asc"))),
			KeyCopying.taskFor(filled(), userHome));
	}

	/** Some public key; which one makes no difference to what happens around the copying */
	private static OpenPGPCertificate somePublicKey() throws PGPException
	{
		return new BcOpenPGPApi().generateKey().signOnlyKey().build().toCertificate();
	}

	@Test
	@DisplayName("what the GnuPG home says of the ticked keys is part of the task, and what it says of "
		+ "another key is not")
	void whatTheHomeSays_isPartOfTheTask() throws PGPException
	{
		OpenPGPCertificate ofTheKey = somePublicKey();
		KeyCopyPanelModel model = filled();
		model.setKeys(new SecretKeysInFile(model.getKeys().keys(),
			Map.of(PRIMARY.fingerprint(), ofTheKey, "E".repeat(40), somePublicKey()), ""));

		assertSame(ofTheKey, KeyCopying.taskFor(model, userHome).publicKey());

		model.setChosen(fingerprintsOf(OF_ANOTHER_KEY));
		assertNull(KeyCopying.taskFor(model, userHome).publicKey());
	}

	@Test
	@DisplayName("a second medium that is not at hand is left out")
	void withoutTheSecondMedium_oneCopyIsWritten()
	{
		KeyCopyPanelModel model = filled();
		model.setSecondCopy(" ");

		assertEquals(List.of(firstMedium.resolve("copy.asc")),
			KeyCopying.taskFor(model, userHome).copies());
	}

	@ParameterizedTest(name = "{0}: {1}")
	@CsvSource({ "BUILD_SERVER, release-key-ci/ci-subkey.asc",
			"THIS_COMPUTER, release-key-step9/daily-subkeys.asc" })
	@DisplayName("a build server and this computer get one file, and the folder of the steps need not "
		+ "be there")
	void notOffline_getsOneFile(final CopyPurpose purpose, final String copy)
	{
		KeyCopyPanelModel model = filled();
		model.setPurpose(purpose);
		model.setChosen(fingerprintsOf(NEW));
		model.setFirstCopy(KeyCopying.proposedFile(purpose, userHome));

		KeyCopyTask task = KeyCopying.taskFor(model, userHome);

		assertEquals(List.of(userHome.resolve(copy)), task.copies());
		assertEquals(List.of(NEW), task.keys());
		assertFalse(Files.exists(userHome.resolve(copy).getParent()), "nothing is made yet");
	}

	@Test
	@DisplayName("this computer may get several subkeys, among them one that does not sign")
	void thisComputer_getsSeveralSubkeys()
	{
		KeyCopyPanelModel model = filled();
		model.setKeys(new SecretKeysInFile(List.of(PRIMARY, OLD, ENCRYPTS, NEW), ""));
		model.setPurpose(CopyPurpose.THIS_COMPUTER);
		model.setChosen(fingerprintsOf(NEW, ENCRYPTS));

		assertEquals(List.of(ENCRYPTS, NEW), KeyCopying.taskFor(model, userHome).keys());
	}

	static Stream<Arguments> whatIsRefused()
	{
		return Stream.of(
			refused("no file with keys", "choose the file with the secret keys",
				model -> model.setSecretKeyFile(" ")),
			refused("a file with keys that was not read",
				"read the file first: the list shows the keys of another one",
				model -> model.setReadFile("another.asc")),
			refused("no key ticked", "tick at least one key to copy",
				model -> model.setChosen(Set.of())),
			refused("keys of two primary keys",
				"tick keys of one primary key only: a copy holds no others",
				model -> model.setChosen(fingerprintsOf(PRIMARY, OF_ANOTHER_KEY))),
			refused("the primary key for a build server",
				"a build server gets one subkey that signs, nothing else and never the primary key",
				model -> {
					model.setPurpose(CopyPurpose.BUILD_SERVER);
					model.setChosen(fingerprintsOf(PRIMARY));
				}),
			refused("two subkeys for a build server",
				"a build server gets one subkey that signs, nothing else and never the primary key",
				model -> {
					model.setPurpose(CopyPurpose.BUILD_SERVER);
					model.setChosen(fingerprintsOf(OLD, NEW));
				}),
			refused("the primary key for this computer",
				"a copy for this computer is without the primary key, which stays on the offline "
					+ "media: tick subkeys only",
				model -> {
					model.setPurpose(CopyPurpose.THIS_COMPUTER);
					model.setChosen(fingerprintsOf(PRIMARY, NEW));
				}),
			refused("no new file", "choose the new file for the copy",
				model -> model.setFirstCopy("")),
			refused("the same file twice", "name two different files, on two media",
				model -> model.setSecondCopy(Path.of(model.getFirstCopy()).getParent().resolve(".")
					.resolve("copy.asc").toString())));
	}

	private static Arguments refused(final String name, final String message,
		final Consumer<KeyCopyPanelModel> change)
	{
		return Arguments.of(name, message, change);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatIsRefused")
	@DisplayName("what is missing or cannot be is refused with the reason")
	void whatCannotBe_isRefused(final String name, final String message,
		final Consumer<KeyCopyPanelModel> change)
	{
		KeyCopyPanelModel model = filled();
		change.accept(model);

		assertEquals(message,
			assertThrows(IllegalArgumentException.class, () -> KeyCopying.taskFor(model, userHome))
				.getMessage());
	}

	@Test
	@DisplayName("files that are there and folders that are not are refused on both media")
	void unusableFiles_areRefused() throws IOException
	{
		Path there = Files.writeString(firstMedium.resolve("there.asc"), "a key");
		Path noFolder = directory.resolve("nowhere").resolve("copy.asc");
		String isThere = there
			+ " is there already, and a key is never overwritten: choose another name";
		String noSuchFolder = "there is no folder " + noFolder.getParent();

		assertRefused(isThere, model -> model.setFirstCopy(there.toString()));
		assertRefused(isThere, model -> model.setSecondCopy(there.toString()));
		assertRefused(noSuchFolder, model -> model.setFirstCopy(noFolder.toString()));
		assertRefused(noSuchFolder, model -> model.setSecondCopy(noFolder.toString()));
		assertRefused(directory + " is not a file",
			model -> model.setSecretKeyFile(directory.toString()));
		assertRefused(noSuchFolder, model -> {
			model.setPurpose(CopyPurpose.BUILD_SERVER);
			model.setChosen(fingerprintsOf(NEW));
			model.setFirstCopy(noFolder.toString());
		});
	}

	private void assertRefused(final String message, final Consumer<KeyCopyPanelModel> change)
	{
		whatCannotBe_isRefused("", message, change);
	}

	/** Writes made-up bytes where the request says, as long as its folder is there */
	private KeyCopier writing(final String detail, final List<String> notes)
	{
		return (request, opening, ofTheCopy) -> {
			assertEquals(secretKeyFile, request.secretKeyFile());
			assertNull(request.certificateFile(), "the home knows nothing of the keys");
			assertEquals(List.of(NEW.fingerprint()), request.fingerprints());
			assertArrayEquals(passphrases.opening(), opening);
			assertArrayEquals(passphrases.ofTheCopy(), ofTheCopy);
			Files.writeString(request.copyFile(), COPIED);
			return new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, detail, notes);
		};
	}

	/** A trial without gpg, in which the probe is signed or not */
	private CopyTrial trial(final Outcome probe)
	{
		char[] ofTheCopy = passphrases.ofTheCopy().clone();
		String nowhere = directory.resolve("no-program").toString();
		return new CopyTrial((copy, fingerprint, passphrase) -> {
			assertArrayEquals(ofTheCopy, passphrase, "tried with the passphrase of the copy");
			return new OpenPgpKeyMaintenanceAnswer(probe, "no secret key", List.of());
		}, new GnuPgProgram(nowhere, nowhere));
	}

	private KeyCopyTask task(final CopyPurpose purpose, final Path... copies)
	{
		return new KeyCopyTask(purpose, secretKeyFile, null, List.of(NEW), List.of(copies));
	}

	private void assertPassphrasesAreOverwritten()
	{
		assertArrayEquals(new char[passphrases.opening().length], passphrases.opening());
		assertArrayEquals(new char[passphrases.ofTheCopy().length], passphrases.ofTheCopy());
	}

	@Test
	@DisplayName("the copy is on both media, byte for byte and readable for its owner alone, and "
		+ "was tried")
	void copying_writesBothMedia() throws IOException
	{
		Path first = firstMedium.resolve("copy.asc");
		Path second = secondMedium.resolve("copy.asc");

		KeyReport report = KeyCopying.copy(task(CopyPurpose.OFFLINE_MEDIA, first, second),
			passphrases, writing("1 key copied", List.of("others can read the key file")),
			trial(Outcome.DONE));

		assertEquals(new KeyReport(true, "Copied into " + first + ", " + second,
			"1 key copied\nThe same copy is in " + second + "\n"
				+ KeyRows.grouped(NEW.fingerprint())
				+ " signed a probe with the passphrase of the copy\n"
				+ "gpg is not on this computer, so whether it takes the copy was not tried\n"
				+ "Note: others can read the key file"),
			report);
		assertEquals(COPIED, Files.readString(second));
		assertEquals(PosixFilePermissions.fromString("rw-------"),
			Files.getPosixFilePermissions(second));
		assertPassphrasesAreOverwritten();
	}

	@Test
	@DisplayName("what the GnuPG home says of the keys is handed over in a file that is gone afterwards, "
		+ "and Details say that the copy says it too")
	void whatTheHomeSays_goesIntoTheCopy() throws IOException, PGPException
	{
		OpenPGPCertificate publicKey = somePublicKey();
		AtomicReference<Path> handedOver = new AtomicReference<>();
		KeyCopyTask task = new KeyCopyTask(CopyPurpose.BUILD_SERVER, secretKeyFile, publicKey,
			List.of(NEW), List.of(firstMedium.resolve("copy.asc")));

		KeyReport report = KeyCopying.copy(task, passphrases, (request, opening, ofTheCopy) -> {
			handedOver.set(request.certificateFile());
			assertArrayEquals(publicKey.getEncoded(),
				Files.readAllBytes(request.certificateFile()));
			Files.writeString(request.copyFile(), COPIED);
			return new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, "1 key copied", List.of());
		}, trial(Outcome.DONE));

		assertTrue(report.done(), report.details());
		assertEquals(
			List.of("1 key copied",
				"The copy also says what your GnuPG home says of the keys, a later expiry for one"),
			report.details().lines().limit(2).toList());
		assertFalse(Files.exists(handedOver.get().getParent()), "the file and its folder are gone");
		assertPassphrasesAreOverwritten();
	}

	@Test
	@DisplayName("a single copy for the offline media comes with the hint that one is not enough")
	void oneMedium_isSaidToBeOne() throws IOException
	{
		KeyReport report = KeyCopying.copy(
			task(CopyPurpose.OFFLINE_MEDIA, firstMedium.resolve("copy.asc")), passphrases,
			writing("1 key copied", List.of()), trial(Outcome.DONE));

		assertTrue(report.done());
		assertTrue(
			report.details().contains(
				"This is one copy: keep a second one on another medium, in another place"),
			report.details());
	}

	@Test
	@DisplayName("the folder for a build server is made for its owner alone, and the hint for the "
		+ "offline media is not given")
	void buildServer_makesItsFolder() throws IOException
	{
		Path folder = userHome.resolve("release-key-ci");

		KeyReport report = KeyCopying.copy(
			task(CopyPurpose.BUILD_SERVER, folder.resolve("ci-subkey.asc")), passphrases,
			writing("1 key copied", List.of()), trial(Outcome.DONE));

		assertTrue(report.done(), report.details());
		assertFalse(report.details().contains("This is one copy"), report.details());
		assertEquals(PosixFilePermissions.fromString("rwx------"),
			Files.getPosixFilePermissions(folder));
	}

	@ParameterizedTest(name = "{0}, what is said last: {1}")
	@CsvSource({ "DONE, 'gpg does not know the copy yet: import the file, then delete it'",
			"REFUSED, 'gpg is not on this computer, so whether it takes the copy was not tried'" })
	@DisplayName("a copy for this computer that passed its trial comes with the next step, one that "
		+ "did not comes without it")
	void thisComputer_saysWhatIsNext(final Outcome probe, final String last) throws IOException
	{
		Path folder = userHome.resolve("release-key-step9");

		KeyReport report = KeyCopying.copy(
			task(CopyPurpose.THIS_COMPUTER, folder.resolve("daily-subkeys.asc")), passphrases,
			writing("1 key copied", List.of()), trial(probe));

		assertEquals(probe == Outcome.DONE, report.done(), report.details());
		assertEquals(last, report.details().lines().toList().getLast());
		assertFalse(report.details().contains("This is one copy"), report.details());
		assertEquals(PosixFilePermissions.fromString("rwx------"),
			Files.getPosixFilePermissions(folder));
	}

	@Test
	@DisplayName("a second file that appeared meanwhile is not overwritten, and the window says "
		+ "that only the first copy is there")
	void aSecondFileThatIsThere_staysAsItIs() throws IOException
	{
		Path second = Files.writeString(secondMedium.resolve("copy.asc"), "somebody else's");

		KeyReport report = KeyCopying.copy(
			task(CopyPurpose.OFFLINE_MEDIA, firstMedium.resolve("copy.asc"), second), passphrases,
			writing("1 key copied", List.of()), trial(Outcome.DONE));

		assertFalse(report.done());
		assertEquals("Only the first copy was written", report.message());
		assertTrue(report.details().contains(second + " was not written: "), report.details());
		assertEquals("somebody else's", Files.readString(second));
	}

	@Test
	@DisplayName("a copy that does not pass its trial is not reported as one")
	void aFailedTrial_isSaid() throws IOException
	{
		KeyReport report = KeyCopying.copy(
			task(CopyPurpose.OFFLINE_MEDIA, firstMedium.resolve("copy.asc")), passphrases,
			writing("1 key copied", List.of()), trial(Outcome.REFUSED));

		assertFalse(report.done());
		assertEquals("The copy was written, but it did not pass its trial, do not rely on it",
			report.message());
		assertTrue(report.details().contains("did not sign a probe: no secret key"),
			report.details());
		assertPassphrasesAreOverwritten();
	}

	@Test
	@DisplayName("a refusal of the copying is reported with its reason, nothing is tried and the "
		+ "passphrases are overwritten")
	void aRefusedCopy_isReported() throws IOException
	{
		KeyReport report = KeyCopying.copy(
			task(CopyPurpose.OFFLINE_MEDIA, firstMedium.resolve("copy.asc"),
				secondMedium.resolve("copy.asc")),
			passphrases,
			(request, opening, ofTheCopy) -> new OpenPgpKeyMaintenanceAnswer(Outcome.REFUSED,
				"the passphrase does not open the key", List.of()),
			new CopyTrial((copy, fingerprint, passphrase) -> {
				throw new AssertionError("nothing is tried here");
			}, new GnuPgProgram()));

		assertEquals(
			new KeyReport(false, "No key was copied", "the passphrase does not open the key"),
			report);
		assertFalse(Files.exists(secondMedium.resolve("copy.asc")));
		assertPassphrasesAreOverwritten();
	}

	@Test
	@DisplayName("the passphrases are overwritten when the copying fails as well")
	void aFailure_overwritesThePassphrases()
	{
		assertThrows(IOException.class,
			() -> KeyCopying.copy(task(CopyPurpose.OFFLINE_MEDIA, firstMedium.resolve("copy.asc")),
				passphrases, (request, opening, ofTheCopy) -> {
					throw new IOException("the process could not be started");
				}, trial(Outcome.DONE)));

		assertPassphrasesAreOverwritten();
	}
}
