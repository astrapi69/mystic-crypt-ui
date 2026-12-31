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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;

/**
 * Signing a file with a key gpg made: with the hardened process of the application where the
 * signature is the point, and with a stand-in where an answer cannot be had from the real one on
 * every machine
 */
class FileSigningTest
{

	/** What the signing process says when its memory could not be locked */
	private static final String NOT_LOCKED = "the memory could not be locked (errno 12), so the "
		+ "passphrase may be swapped out to disk";

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String primary;

	private static String subkey;

	@TempDir
	Path directory;

	private Path file;

	@BeforeAll
	static void writeTheHomeWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		primary = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(primary, "ed25519", "sign", "1y");
		subkey = home.listKeys().stream().filter(key -> !key.primary()).findFirst().orElseThrow()
			.fingerprint();
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@BeforeEach
	void writeTheFile() throws IOException
	{
		file = Files.writeString(directory.resolve("notes.txt"), "what is signed\n");
	}

	private Path signature()
	{
		return directory.resolve("notes.txt.asc");
	}

	private OpenPgpSigningRequest requestWith(final String fingerprint)
	{
		return FileSigning.requestFor(file.toString(), home.directory().toString(),
			keyWith(fingerprint));
	}

	private static SigningKey keyWith(final String fingerprint)
	{
		return new SigningKey(fingerprint, false, "ed25519", null, "");
	}

	@Test
	@DisplayName("the hardened process signs with the subkey, and gpg accepts the signature")
	void sign_writesASignatureGpgAccepts() throws IOException
	{
		char[] passphrase = home.passphrase();

		SigningReport report = FileSigning.sign(requestWith(subkey), passphrase,
			ApplicationSigner.load());

		assertTrue(report.signed(), report.toString());
		assertEquals("Signed, and the signature is valid: " + signature(), report.message());
		assertTrue(report.details().startsWith("Signed by the subkey " + KeyRows.grouped(subkey)
			+ " of " + KeyRows.grouped(primary) + "\nCreated "), report.details());
		home.verify(signature(), file);
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten once it was used");
	}

	@Test
	@DisplayName("a wrong passphrase signs nothing, and the reason is shown without the command "
		+ "line's prefix")
	void sign_saysWhyAWrongPassphraseSignsNothing() throws IOException
	{
		SigningReport report = FileSigning.sign(requestWith(subkey), "wrong".toCharArray(),
			ApplicationSigner.load());

		assertFalse(report.signed(), report.toString());
		assertEquals("Not signed", report.message());
		assertTrue(report.details().contains("passphrase"), report.details());
		assertFalse(report.details().contains("error:"), report.details());
		assertFalse(Files.exists(signature()), "no signature is left behind");
	}

	@Test
	@DisplayName("a wrong passphrase leaves the signature that was there as it was")
	void sign_leavesAnEarlierSignatureWhenItSignsNothing() throws IOException
	{
		home.detachSign(subkey, file, signature());
		String earlier = Files.readString(signature());

		SigningReport report = FileSigning.sign(requestWith(subkey), "wrong".toCharArray(),
			ApplicationSigner.load());

		assertFalse(report.signed(), report.toString());
		assertEquals(earlier, Files.readString(signature()));
	}

	@Test
	@DisplayName("a signature by the primary key says so, and an unlocked memory is noted")
	void sign_namesThePrimaryKeyAndWhatWasNotProtected() throws IOException
	{
		SigningReport report = FileSigning.sign(requestWith(primary), home.passphrase(),
			(request, passphrase) -> {
				home.detachSign(primary, request.file(), request.signature());
				return new OpenPgpSigningAnswer(Outcome.SIGNED, "signed", List.of(NOT_LOCKED));
			});

		assertTrue(report.signed(), report.toString());
		assertTrue(
			report.details().startsWith("Signed by the primary key " + KeyRows.grouped(primary)),
			report.details());
		assertTrue(report.details().endsWith("\nNote: the memory could not be locked (errno 12), "
			+ "so the passphrase may be swapped out to disk"), report.details());
	}

	@Test
	@DisplayName("a signature that does not match the file is not reported as signed")
	void sign_reportsASignatureThatDoesNotMatchTheFile() throws IOException
	{
		Path other = Files.writeString(directory.resolve("other.txt"), "something else\n");

		SigningReport report = FileSigning.sign(requestWith(subkey), home.passphrase(),
			(request, passphrase) -> {
				home.detachSign(subkey, other, request.signature());
				return new OpenPgpSigningAnswer(Outcome.SIGNED, "signed", List.of());
			});

		assertFalse(report.signed(), report.toString());
		assertEquals("The signature is not valid, do not use it", report.message());
		assertTrue(report.details().startsWith(
			signature() + " was written, but it does not match the file: "), report.details());
	}

	static Stream<Arguments> answersWithoutASignature()
	{
		return Stream.of(
			Arguments.of("not hardened", Outcome.NOT_HARDENED, "an agent is loaded", List.of(),
				"The signing process is not protected as it has to be, so it was not given the "
					+ "passphrase: an agent is loaded"),
			Arguments.of("refused", Outcome.REFUSED, "error: the key expired", List.of(),
				"the key expired"),
			Arguments.of("failed", Outcome.FAILED, "one\nerror: two\u001b[31m", List.of(),
				"one\ntwo?[31m"),
			Arguments.of("refused, memory not locked", Outcome.REFUSED, "the key expired",
				List.of(NOT_LOCKED),
				"the key expired\nNote: the memory could not be locked (errno 12), so the "
					+ "passphrase may be swapped out to disk"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("answersWithoutASignature")
	void sign_saysWhyNothingWasSigned(final String description, final Outcome outcome,
		final String detail, final List<String> notes, final String expected) throws IOException
	{
		SigningReport report = FileSigning.sign(requestWith(subkey), home.passphrase(),
			(request, passphrase) -> new OpenPgpSigningAnswer(outcome, detail, notes));

		assertEquals(new SigningReport(false, "Not signed", expected), report);
	}

	@Test
	@DisplayName("a signature that could not be checked is not reported as missing: it was written")
	void sign_saysThatASignatureCouldNotBeChecked() throws IOException
	{
		String unknown = "0".repeat(40);

		SigningReport report = FileSigning.sign(requestWith(unknown), home.passphrase(),
			(request, passphrase) -> {
				home.detachSign(subkey, request.file(), request.signature());
				return new OpenPgpSigningAnswer(Outcome.SIGNED, "signed", List.of());
			});

		assertEquals(new SigningReport(false, "The signature could not be checked, do not use it",
			signature() + " was written, but it could not be checked: the certificate of " + unknown
				+ " is no longer in " + home.directory()),
			report);
	}

	@Test
	@DisplayName("a check that fails unexpectedly, here on a key box cut off meanwhile, does not say "
		+ "that nothing was signed")
	void sign_saysThatASignatureCouldNotBeCheckedWhateverWentWrong() throws IOException
	{
		Path keyBox = home.directory().resolve("pubring.kbx");
		byte[] complete = Files.readAllBytes(keyBox);
		SigningReport report;
		try
		{
			report = FileSigning.sign(requestWith(subkey), home.passphrase(),
				(request, passphrase) -> {
					home.detachSign(subkey, request.file(), request.signature());
					Files.write(keyBox, Arrays.copyOf(complete, 2));
					return new OpenPgpSigningAnswer(Outcome.SIGNED, "signed", List.of());
				});
		}
		finally
		{
			Files.write(keyBox, complete);
		}

		assertEquals("The signature could not be checked, do not use it", report.message(),
			report.toString());
		assertTrue(report.details().startsWith(
			signature() + " was written, but it could not be checked: "), report.details());
	}

	static Stream<Arguments> incompleteRequests()
	{
		SigningKey key = keyWith("0".repeat(40));
		return Stream.of(Arguments.of("no file", "", key, "choose the file to sign"),
			Arguments.of("a file of blanks", "  ", key, "choose the file to sign"),
			Arguments.of("no such file", "no-such-file", key, "is not a file"),
			Arguments.of("a directory", ".", key, "is not a file"),
			Arguments.of("no key", "notes.txt", null, "choose the key that signs"));
	}

	@ParameterizedTest(name = "{0}: {3}")
	@MethodSource("incompleteRequests")
	void requestFor_refusesWhatIsNotComplete(final String description, final String name,
		final SigningKey key, final String expected)
	{
		String typed = name.isBlank() ? name : directory.resolve(name).toString();

		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> FileSigning.requestFor(typed, home.directory().toString(), key));

		assertTrue(refusal.getMessage().endsWith(expected), refusal.getMessage());
	}

	@Test
	@DisplayName("the signature goes beside the file, whatever blanks were typed around its name")
	void requestFor_putsTheSignatureBesideTheFile()
	{
		OpenPgpSigningRequest request = FileSigning.requestFor(" " + file + " ",
			home.directory().toString(), keyWith(subkey));

		assertEquals(new OpenPgpSigningRequest(file, home.directory(), subkey, signature()),
			request);
	}

	@Test
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "no file name ends in a blank there")
	@DisplayName("a file whose name ends in a blank is signed, and not the one without the blank")
	void requestFor_signsTheFileWhoseNameEndsInABlank() throws IOException
	{
		Path endsInABlank = Files.writeString(directory.resolve("notes.txt "), "another file\n");

		OpenPgpSigningRequest request = FileSigning.requestFor(endsInABlank.toString(),
			home.directory().toString(), keyWith(subkey));

		assertEquals(endsInABlank, request.file());
		assertEquals(directory.resolve("notes.txt .asc"), request.signature());
		assertEquals(request.signature().toString(),
			FileSigning.signatureNameOf(endsInABlank.toString()),
			"the window shows where the signature goes");
	}

	@Test
	@DisplayName("a failure without a message is named by its type")
	void reasonOf_namesTheTypeOfAFailureWithoutAMessage()
	{
		assertEquals("IllegalStateException", FileSigning.reasonOf(new IllegalStateException()));
		assertEquals("disk full?", FileSigning.reasonOf(new IOException("disk full\u0007")));
	}
}
